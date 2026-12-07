package com.example.music.core.util

/**
 * 从文件名推测艺人和歌名。
 *
 * 用户手上的无损 FLAC 很多没有写标签（例如「徐佳莹 - 到此为止.flac」），
 * 系统媒体库只能把整个文件名当歌名、艺人记为未知。这里按常见命名规则拆开。
 */
data class ParsedFileName(val artist: String?, val title: String)

object FileNameMetadata {

    /** 文件名末尾常见的音质说明，如“(臻品母带)”“ (2)”“母带” */
    private val trailingQualifiers = listOf(
        Regex("""(?i)\s*[（(]\s*(?:母带|臻品母带|无损|hi-?res|hq|高音质|高解析|24bit|24-?96|flac|2)\s*[)）]\s*$"""),
        Regex("""(?i)\s+(?:母带|臻品母带|无损|hi-?res|hq|高音质|高解析)\s*$"""),
    )

    /** "01. 歌名" / "01、歌名" 这样的序号 */
    private val trackPrefix = Regex("""^\s*\d{1,3}\s*[.、]\s*""")

    /** 两侧都是空格的连字符（半角、全角、en dash、em dash） */
    private val spacedSeparator = Regex("""\s+[-－–—]\s+""")

    fun cleanBase(fileName: String): String {
        var base = fileName.substringBeforeLast('.').trim()
        // 可能有多层后缀，例如 “我怀念的 - 孙燕姿 (臻品母带)(2)”
        while (true) {
            val before = base
            trailingQualifiers.forEach { base = base.replace(it, "").trim() }
            if (base == before) break
        }
        return base.replace(trackPrefix, "").trim()
    }

    /**
     * @param knownArtists 媒体库里已知的艺人名，用来判断“歌名-歌手”还是“歌手-歌名”。
     */
    fun parse(fileName: String, knownArtists: Set<String> = emptySet()): ParsedFileName {
        val base = cleanBase(fileName)
        if (base.isEmpty()) return ParsedFileName(null, fileName)

        val known = knownArtists.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        fun isKnown(value: String) = value.trim().lowercase() in known

        // 优先按“ - ”拆分：这种写法通常是“歌手 - 歌名”
        spacedSeparator.find(base)?.let { match ->
            val left = base.substring(0, match.range.first).trim()
            val right = base.substring(match.range.last + 1).trim()
            if (left.isNotEmpty() && right.isNotEmpty()) {
                return when {
                    left.all(Char::isDigit) -> ParsedFileName(null, right)
                    right.all(Char::isDigit) -> ParsedFileName(null, left)
                    isKnown(left) && !isKnown(right) -> ParsedFileName(left, right)
                    isKnown(right) && !isKnown(left) -> ParsedFileName(right, left)
                    // 没有标签可参考时，带空格的中文文件名基本都是“歌手 - 歌名”
                    else -> ParsedFileName(left, right)
                }
            }
        }

        // 再按没有空格的连字符拆分。下载站常见“歌名-歌手”，也常见“歌手-歌名”。
        val dash = base.indexOfAny(charArrayOf('-', '－', '–', '—'))
        if (dash > 0 && dash < base.lastIndex) {
            val left = base.substring(0, dash).trim()
            val right = base.substring(dash + 1).trim()
            if (left.isNotEmpty() && right.isNotEmpty()) {
                return when {
                    left.all(Char::isDigit) -> ParsedFileName(null, right)
                    right.all(Char::isDigit) -> ParsedFileName(null, left)
                    isKnown(right) && !isKnown(left) -> ParsedFileName(right, left)
                    isKnown(left) && !isKnown(right) -> ParsedFileName(left, right)
                    // 用户曲库里的“传奇-李健”“爱情买卖-慕容晓晓”都是“歌名-歌手”
                    else -> ParsedFileName(right, left)
                }
            }
        }

        return ParsedFileName(null, base)
    }
}
