package lab.fixed

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.LongAdder

data class Stats(val totalLines: Long, val filesByExtension: Map<String, Int>)

class Indexer {
    private val totalLines = LongAdder()
    private val filesByExtension = ConcurrentHashMap<String, Int>()

    fun record(path: String, lines: Int) {
        val extension = path.substringAfterLast('.')
        filesByExtension.merge(extension, 1, Int::plus)

        totalLines.add(lines.toLong())
    }

    fun snapshot(): Stats = Stats(totalLines.sum(), filesByExtension.toMap())
}
