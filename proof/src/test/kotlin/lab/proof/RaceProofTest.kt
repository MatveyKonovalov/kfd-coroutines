package lab.proof

import lab.fixed.Indexer as FixedIndexer
import lab.given.Indexer as GivenIndexer
import org.jetbrains.lincheck.Lincheck
import org.jetbrains.lincheck.LincheckAssertionError
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.concurrent.thread

private const val CHECK_MARKER = "The statistics did not match"

private interface Index {
    fun record(path: String, lines: Long)
    fun snapshot(): Pair<Long, Map<String, Int>>
}

private fun newIndex(target: String): Index = when (target) {
    "given" -> GivenIndexer().let { ix ->
        object : Index {
            override fun record(path: String, lines: Long) = ix.record(path, lines.toInt())
            override fun snapshot() = ix.snapshot().let { it.totalLines to it.filesByExtension }
        }
    }
    "fixed" -> FixedIndexer().let { ix ->
        object : Index {
            override fun record(path: String, lines: Long) = ix.record(path, lines.toInt())
            override fun snapshot() = ix.snapshot().let { it.totalLines to it.filesByExtension }
        }
    }
    else -> error("Unknown target: $target")
}

@Tag("race-proof")
class RaceProofTest {
    private var trace: String? = null

    @Test
    fun checkTarget() {
        val target = requireNotNull(System.getProperty("kfd.target"))
        require(target in setOf("given", "fixed")) { "Unknown target: $target" }

        val failures = (1..100).count { runScenario(target) }

        trace?.let {
            File("proof/build/").mkdirs()
            File("proof/build/race-trace-$target.txt").writeText(it)
        }
        println("RACE-PROOF: $failures/100 runs failed on $target/")
        assertEquals(0, failures, "Counterexample found")
    }

    private fun runScenario(target: String): Boolean {
        try {
            Lincheck.runConcurrentTest {
                val index = newIndex(target)
                listOf("A.kt" to 1L, "B.kt" to 1L)
                    .map { (path, lines) -> thread { index.record(path, lines) } }
                    .forEach { it.join() }
                val (total, byExtension) = index.snapshot()
                checkSnapshot(total, byExtension)
            }
            return false
        } catch (e: LincheckAssertionError) {
            val trace = e.stackTraceToString()
            if (!trace.contains(CHECK_MARKER)) throw e
            if (this.trace == null) this.trace = trace
            return true
        }
    }

    private fun checkSnapshot(totalLines: Long, byExtension: Map<String, Int>) {
        val expectedTotal = 2L
        val expectedByExtension = mapOf("kt" to 2)
        if (totalLines != expectedTotal || byExtension != expectedByExtension) {
            throw IncorrectStatsException(
                "$CHECK_MARKER: expect ($expectedTotal) totalLines and $expectedByExtension; " +
                        "actual ($totalLines) totalLines and $byExtension"
            )
        }
    }
}

private class IncorrectStatsException(message: String) : IllegalStateException(message)