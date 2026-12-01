package lab.proof

import lab.fixed.Indexer
import lab.fixed.Stats
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import kotlin.concurrent.thread

class FixedIndexerTest {
    companion object {
        private lateinit var referenceResult: Stats
        private lateinit var data: List<Pair<String, Int>>

        private val getData: () -> List<Pair<String, Int>> = {
            val result = mutableListOf<Pair<String, Int>>()

            repeat(30_000) { ind ->
                result.add("file${ind}.${if (ind % 3 == 0) "txt" else if (ind % 3 == 1) "png" else "md"}" to ind)
            }

            result
        }

        @JvmStatic
        @BeforeAll
        fun calculateReferenceResult() {
            data = getData()

            val indexer = Indexer()
            data.forEach { (path, lines) ->
                indexer.record(path, lines)
            }
            referenceResult = indexer.snapshot()
        }


    }


    @Test
    fun `fixed indexer test with 100 threads`() {
        val actual = solveProblemByThreads(100)

        assertEquals(referenceResult.filesByExtension, actual.filesByExtension)
        assertEquals(referenceResult.totalLines, actual.totalLines)
    }

    @Test
    fun `fixed indexer test with 101 threads`() {
        val actual = solveProblemByThreads(101)

        assertEquals(referenceResult.filesByExtension, actual.filesByExtension)
        assertEquals(referenceResult.totalLines, actual.totalLines)
    }

    private fun solveProblemByThreads(threads: Int): Stats {
        val chunk = data.size / threads
        val threadList = mutableListOf<Thread>()
        val indexer = Indexer()

        for (i in 1..threads) {
            val start = (i - 1) * chunk
            val end = if (i == threads) data.size else i * chunk
            threadList.add(
                thread {
                    (start until end).forEach { ind ->
                        indexer.record(data[ind].first, data[ind].second)
                    }
                })
        }

        threadList.forEach { it.join() }
        return indexer.snapshot()
    }
}