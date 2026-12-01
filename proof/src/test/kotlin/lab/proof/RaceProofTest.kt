package lab.proof

import lab.given.Indexer
import org.jetbrains.lincheck.Lincheck
import org.jetbrains.lincheck.LincheckAssertionError
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.concurrent.thread

@Tag("race-proof")
class RaceProofTest {
    private var trace: String? = null

    @Test
    fun checkTarget() {
        val target = requireNotNull(System.getProperty("kfd.target"))
        require(target in setOf("given", "fixed")) { "Unknown target: $target" }

        val failures = (1..100).count {
            defectReproduced(target)
        }

        println(trace)
        trace?.let {
            File("proof-test/reports").mkdirs()
            File("proof-test/reports/race-trace-$target.txt").writeText(it)
        }
        println("RACE-PROOF: $failures/100 runs failed on $target/")
        assertEquals(0, failures, "Counterexample found")
    }

    private fun defectReproduced(target: String): Boolean {
        val amountLines: Long = 1
        val extension = target.substringAfterLast('.')
        val repeat = 2
        val expectedLines = repeat * amountLines
        try{
            Lincheck.runConcurrentTest {
                val indexer = Indexer()

                val arrayThread = Array(2) { // Запуск потоков
                    thread {
                        indexer.record(target, amountLines.toInt())
                    }
                }
                repeat(repeat) { arrayThread[it].join() } // Ожидание завершения

                val snapshot = indexer.snapshot()

                if (snapshot.totalLines != repeat * amountLines) {
                    throw IncorrectStatsException(
                        "The statistics did not match: expect (${expectedLines}) totalLines " +
                                "actual (${snapshot.totalLines}) totalLines"
                    )
                }
                if (snapshot.filesByExtension != mapOf(extension to 2)) {
                    throw IncorrectStatsException(
                        "The statistics did not match: expect (${repeat}) extensions " +
                                "actual (${snapshot.filesByExtension[extension]}) extensions"
                    )
                }
            }
        } catch (e: LincheckAssertionError){
            if (trace == null) trace = e.stackTraceToString()
            return true
        }
        return false
    }
}

private class IncorrectStatsException(message: String) : IllegalStateException(message)