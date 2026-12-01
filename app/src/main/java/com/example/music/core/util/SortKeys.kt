package com.example.music.core.util

import android.icu.text.Collator
import android.icu.text.Transliterator
import android.os.Build
import java.util.Locale

/**
 * 生成排序键：中文转拼音，英文转小写。
 * 不以字母开头的（数字、符号等）加 "~" 前缀，排在 Z 之后，对应 A–Z 索引里的 "#"。
 */
object SortKeys {

    private val transliterator: Transliterator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { Transliterator.getInstance("Han-Latin; Latin-ASCII; Lower") }.getOrNull()
        } else {
            null
        }
    }

    fun of(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return "~"
        val latin = toLatin(trimmed).lowercase(Locale.ROOT)
        val key = latin.filter { it in 'a'..'z' || it in '0'..'9' || it == ' ' }.trim()
        return if (key.firstOrNull()?.let { it in 'a'..'z' } == true) key else "~$key"
    }

    /** 根据排序键得到 A–Z 分组字母，非字母归入 "#"。 */
    fun section(sortKey: String): String {
        val c = sortKey.firstOrNull()
        return if (c != null && c in 'a'..'z') c.uppercaseChar().toString() else "#"
    }

    private fun toLatin(text: String): String {
        val t = transliterator
        if (t != null) return synchronized(t) { t.transliterate(text) }
        return LegacyPinyin.firstLetters(text)
    }

    /**
     * Android 9 及以下没有 Han-Latin 转换器，用 GB2312 拼音区间边界字估算首字母。
     * 只能得到首字母，组内顺序按原文，够用于分组和索引。
     */
    private object LegacyPinyin {
        private const val BOUNDARIES = "阿八嚓哒妸发旮哈讥咔垃痳拏噢妑七呥扨它穵夕丫帀"
        private const val LETTERS = "abcdefghjklmnopqrstwxyz"
        private val collator: Collator = Collator.getInstance(Locale.CHINA)

        fun firstLetters(text: String): String {
            val first = text.first()
            val letter = if (first.code in 0x4E00..0x9FFF) letterOf(first) else null
            return if (letter != null) "$letter$text" else text
        }

        private fun letterOf(c: Char): Char? {
            val s = c.toString()
            if (collator.compare(s, BOUNDARIES[0].toString()) < 0) return null
            for (i in BOUNDARIES.indices.reversed()) {
                if (collator.compare(s, BOUNDARIES[i].toString()) >= 0) return LETTERS[i]
            }
            return null
        }
    }
}
