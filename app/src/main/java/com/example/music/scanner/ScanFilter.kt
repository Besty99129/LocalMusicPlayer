package com.example.music.scanner

/** 扫描过滤规则 */
data class ScanFilter(
    /** 时长小于该值（毫秒）的音频不收录 */
    val minDurationMs: Long,
)
