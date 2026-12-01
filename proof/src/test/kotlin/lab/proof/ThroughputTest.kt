package lab.proof

import lab.fixed.Indexer
import lab.fixed.Stats
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.concurrent.thread
import kotlin.system.measureTimeMillis


private fun makePairFromSnapshot(indexer: Indexer): Pair<Long, Map<String, Int>> {
    val snapshot = indexer.snapshot()
    return toCommonStats(snapshot.totalLines, snapshot.filesByExtension)
}

private fun makePairFromSnapshot(indexer: lab.given.Indexer): Pair<Long, Map<String, Int>> {
    val snapshot = indexer.snapshot()
    return toCommonStats(snapshot.totalLines, snapshot.filesByExtension)
}

private fun toCommonStats(totalLines: Long, filesByExtension: Map<String, Int>) = totalLines to filesByExtension


class ThroughputTest {
    private val data = makeInput()

    @Test
    fun `check identity`() {
        val indexerReference = Indexer()
        val indexerThreads = Indexer()

        val referenceResult = getReferenceStats(data, indexerReference::record, indexerReference::snapshot)
        val threadResult = getThreadsStats(data, indexerThreads::record) {
            makePairFromSnapshot(indexerThreads)
        }

        assertEquals(referenceResult.totalLines, threadResult.first)
        assertEquals(referenceResult.filesByExtension, threadResult.second)
    }

    fun makeReport() {
        val warmRepeat = 3
        val mainRepeat = 5
        println(
            "\n\nTerms: processor model Intel Core i5-12500H | available processors ${
                Runtime.getRuntime().availableProcessors()
            } | OS ${System.getProperty("os.name")} | JDK ${System.getProperty("java.version")}."
        )
        println("Input: $FILES elements, SEED=$SEED; generation outside of measurement.")
        println("Warm up: $warmRepeat launch; after $mainRepeat measurement")

        // Прогрев старого индексатора
        repeat(warmRepeat) {
            val g = lab.given.Indexer()
            getThreadsStats(data, g::record) {
                makePairFromSnapshot(g)
            }

            val f = Indexer()
            getThreadsStats(data, f::record) {
                makePairFromSnapshot(f)
            }
        }


        val durationsFixed = mutableListOf<Long>()
        val durationsGiven = mutableListOf<Long>()

        repeat(mainRepeat) { // Замер времени у старого индексатора
            val g = lab.given.Indexer()
            durationsGiven.add(measureTimeMillis {
                getThreadsStats(data, g::record) {
                    makePairFromSnapshot(g)
                }
            })

            val f = Indexer()
            durationsFixed.add(measureTimeMillis {
                getThreadsStats(data, f::record) {
                    makePairFromSnapshot(f)
                }
            })

        }

        val medianGiven = calculateMedian(durationsGiven.sorted())
        val medianFixed = calculateMedian(durationsFixed.sorted())

        println("\ngiven/, $THREADS threads: ${durationsGiven.joinToString(" ")}; median $medianGiven")
        println("fixed/, $THREADS threads: ${durationsFixed.joinToString(" ")}; median $medianFixed")
        println(
            "\nTime change: ($medianFixed - $medianGiven) / $medianGiven x 100% =" +
                    " ${String.format("%.1f", (medianFixed - medianGiven) / medianGiven.toDouble() * 100)}%."
        )


        println(
            "In this series, the ${if (medianFixed <= medianGiven) "fixed/" else "given/"} is faster; " +
                    "the spread necessitates careful interpretation."
        )

        val fixedOneThread = mutableListOf<Long>()
        repeat(mainRepeat) {
            val indexer = Indexer()
            fixedOneThread.add(measureTimeMillis {
                getReferenceStats(data, indexer::record, indexer::snapshot)
            })
        }
        val medianFixedOneThread = calculateMedian(fixedOneThread.sorted())
        println("fixed/, 1 thread: ${fixedOneThread.joinToString(" ")}; median $medianFixedOneThread")
        println("Scaling fixed/: t_1 / t_8 = ${String.format("%.1f", medianFixedOneThread / medianFixed.toDouble())}")
    }

    private inline fun chunkRun(chunk: List<Pair<String, Int>>, record: (String, Int) -> Unit) {
        chunk.forEach { (path, lines) ->
            record(path, lines)
        }
    }

    private inline fun getReferenceStats(
        data: List<List<Pair<String, Int>>>, record: (String, Int) -> Unit, snapshot: () -> Stats
    ): Stats {
        data.forEach { chunk ->
            chunkRun(chunk, record)
        }
        return snapshot()
    }

    private inline fun getThreadsStats(
        data: List<List<Pair<String, Int>>>,
        crossinline record: (String, Int) -> Unit,
        snapshot: () -> Pair<Long, Map<String, Int>>
    ): Pair<Long, Map<String, Int>> {
        val threadList = mutableListOf<Thread>()

        repeat(THREADS) { threadInd ->
            threadList.add(thread {
                chunkRun(data[threadInd], record)
            })
        }

        threadList.forEach(Thread::join)

        return snapshot()
    }


    private fun calculateMedian(mas: List<Long>): Long {
        val mid = mas.size / 2

        return if (mas.size % 2 == 0) {
            (mas[mid - 1] + mas[mid]) / 2
        } else mas[mid]
    }
}

fun main() {
    ThroughputTest().makeReport()
}