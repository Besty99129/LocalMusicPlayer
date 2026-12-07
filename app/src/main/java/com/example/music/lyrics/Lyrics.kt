package com.example.music.lyrics

/** 一行歌词。timeMs 为 null 表示这是没有时间轴的纯文本歌词。 */
data class LyricLine(val timeMs: Long?, val text: String)

data class Lyrics(
    val lines: List<LyricLine>,
    /** 是否有时间轴。没有时间轴时只显示文字，不自动滚动。 */
    val synced: Boolean,
) {
    /** 当前时间对应的歌词行；没有时间轴或还没到第一句时返回 -1。 */
    fun indexAt(positionMs: Long): Int {
        if (!synced || lines.isEmpty()) return -1
        var low = 0
        var high = lines.size - 1
        var found = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val time = lines[mid].timeMs ?: return -1
            if (time <= positionMs) {
                found = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }

    /** 当前行的时间，用来把同一时间点的原文和翻译一起高亮。 */
    fun currentTimestamp(positionMs: Long): Long? =
        lines.getOrNull(indexAt(positionMs))?.timeMs
}

/**
 * LRC 解析。
 * 支持 [mm:ss]、[mm:ss.xx]、[mm:ss:xx]、[h:mm:ss.xx]，一行多个时间标签，以及 [offset:]。
 */
object LrcParser {

    private val timeTag = Regex("""\[(?:(\d{1,2}):)?(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val metadataTag = Regex("""^\[[a-zA-Z]+:.*]$""")
    private val enhancedTag = Regex("""<\d{1,2}:\d{1,2}(?:[.:]\d{1,3})?>""")

    fun parse(raw: String): Lyrics? {
        if (raw.isBlank()) return null
        val text = raw.replace("\r\n", "\n").replace('\r', '\n')
        val offsetMs = offsetTag.find(text)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L

        val timed = ArrayList<LyricLine>()
        var sawTimedLine = false

        text.lineSequence().forEach { rawLine ->
            val matches = timeTag.findAll(rawLine).toList()
            if (matches.isEmpty()) return@forEach
            sawTimedLine = true
            val content = rawLine.replace(timeTag, "").replace(enhancedTag, "").trim()
            if (content.isEmpty()) return@forEach
            matches.forEach { match ->
                val hours = match.groupValues[1].toLongOrNull() ?: 0L
                val minutes = match.groupValues[2].toLongOrNull() ?: 0L
                val seconds = match.groupValues[3].toLongOrNull() ?: 0L
                val fraction = match.groupValues[4]
                val millis = when (fraction.length) {
                    0 -> 0L
                    1 -> fraction.toLong() * 100
                    2 -> fraction.toLong() * 10
                    else -> fraction.take(3).toLong()
                }
                val time = ((hours * 60 + minutes) * 60 + seconds) * 1000 + millis - offsetMs
                timed += LyricLine(time.coerceAtLeast(0L), content)
            }
        }

        if (sawTimedLine) {
            if (timed.isEmpty()) return null
            timed.sortBy { it.timeMs }
            return Lyrics(lines = timed, synced = true)
        }

        // 没有时间标签：当成纯文本歌词，保留换行，过滤元数据行
        val plain = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !metadataTag.matches(it) }
            .map { LyricLine(null, it) }
            .toList()
        return if (plain.isEmpty()) null else Lyrics(lines = plain, synced = false)
    }
}
