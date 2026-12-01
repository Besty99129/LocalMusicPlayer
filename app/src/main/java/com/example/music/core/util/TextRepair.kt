package com.example.music.core.util

import java.nio.charset.Charset

/**
 * 修复常见的中文标签乱码。
 * 很多老 MP3 的 ID3 标签是 GBK 编码，被系统按 Latin-1 解析后会变成 "ÖÜ½ÜÂ×" 这样的字符。
 */
object TextRepair {

    private const val UNKNOWN = "<unknown>"
    private val GBK: Charset = Charset.forName("GBK")

    /** 返回修复后的文本；为空或为系统占位符 "<unknown>" 时返回 null。 */
    fun repair(raw: String?): String? {
        val s = raw?.trim()
        if (s.isNullOrEmpty() || s == UNKNOWN) return null
        if (!looksLikeMojibake(s)) return s
        return runCatching {
            val fixed = String(s.toByteArray(Charsets.ISO_8859_1), GBK)
            if (fixed.contains('\uFFFD') || fixed.none(::isCjk)) s else fixed
        }.getOrDefault(s)
    }

    private fun looksLikeMojibake(s: String): Boolean =
        s.all { it.code <= 0xFF } && s.count { it.code in 0x80..0xFF } >= 2

    private fun isCjk(c: Char): Boolean = c.code in 0x4E00..0x9FFF
}
