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

    /**
     * 从 GitHub 发布的名称和标签里确定版本号。
     * 预览工作流发布的标签是 `preview-123`，名称是 `v0.4.6-preview.123`；
     * 名称能解析出版本号（如 `0.4.6`、`0.4.6-preview.123`）时优先用名称，否则退回标签。
     */
    fun fromRelease(name: String, tag: String): String {
        val fromName = normalize(name)
        return if (VERSION_NAME.matches(fromName)) fromName else normalize(tag)
    }

    private val VERSION_NAME = Regex("""\d+(\.\d+)+(-[0-9A-Za-z]+(\.[0-9A-Za-z]+)*)?""")

    private fun parse(v: String): List<Int> =
        normalize(v).substringBefore('-').split('.').map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}

/** 更新判断规则（纯逻辑，单元测试覆盖） */
object UpdateRules {
    /**
     * 有没有新版本。
     * - 正式通道：按版本号比较，当前是预览版（0.4.6-preview.3）时和 0.4.6 视为同一个版本。
     * - 预览通道：精确比较版本名（同一版本号会反复出预览包，每个包版本名不同）；当前安装的包就是最新的，就不提示。
     */
    fun hasNewer(release: ReleaseInfo, installedVersionName: String, previewChannel: Boolean): Boolean =
        if (previewChannel) {
            release.version != installedVersionName
        } else {
            Versions.isNewer(release.version, installedVersionName)
        }

    /** "跳过 / 关闭弹窗后不再提示"记的是哪个键 */
    fun skipKey(release: ReleaseInfo, previewChannel: Boolean): String =
        if (previewChannel) release.tag else release.version
}
