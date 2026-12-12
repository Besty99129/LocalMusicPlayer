package com.example.music.update

/** GitHub 上的一个发布版本 */
data class ReleaseInfo(
    /** 不带 v 的版本号，如 0.3.0；预览版可能是 0.4.6-preview.12 */
    val version: String,
    /** 原始标签，如 v0.4.6 或 v0.4.6-preview.12 */
    val tag: String,
    val title: String,
    /** 更新说明 */
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    /** 发布页地址，下载失败时可以在浏览器里打开 */
    val pageUrl: String,
    /** 发布包 SHA-256（GitHub 新版 API 会给，没有就为空，跳过校验） */
    val apkSha256: String = "",
    /** 是不是预览版（prerelease） */
    val prerelease: Boolean = false,
) {
    /** 在弹窗标题里显示的名字 */
    val displayName: String get() = version.ifBlank { tag }
}

object Versions {
    /** 比较 "0.10.1" 和 "v0.9.3" 这样的版本号：a 更新返回正数 */
    fun compare(a: String, b: String): Int {
        val pa = parse(a)
        val pb = parse(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val diff = pa.getOrElse(i) { 0 } - pb.getOrElse(i) { 0 }
            if (diff != 0) return diff
        }
        return 0
    }

    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    fun normalize(tag: String): String = tag.trim().removePrefix("v").removePrefix("V")

    private fun parse(v: String): List<Int> =
        normalize(v).substringBefore('-').split('.').map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}
