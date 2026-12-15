package com.example.music.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/** 仓库还没有发布过任何版本 */
class NoReleaseException : IOException("No release published yet")

/**
 * 读取 GitHub 仓库的最新发布（公开仓库无需登录）。
 *
 * 国内直接访问 api.github.com 经常超时或被限流，所以这里按模板依次尝试：
 * 官方 API → 加速镜像 → 全部失败才算失败。
 */
@Singleton
class GitHubReleaseSource @Inject constructor(
    private val remote: RemoteConfigStore,
) {

    /**
     * 取最新发布。
     * - 正式通道（[includePrerelease] = false）：先试 latest 接口（GitHub 保证它只返回正式版），
     *   失败再列发布列表，挑版本号最大的稳定版。
     * - 预览通道（[includePrerelease] = true）：latest 接口拿不到预览版，直接列发布列表，取最新发布的一条。
     */
    suspend fun latest(repo: String, includePrerelease: Boolean = false): ReleaseInfo =
        withContext(Dispatchers.IO) {
            val conf = remote.get()
            var lastError: Exception? = null

            // 1. 正式通道先试 latest 接口（包含预览版的通道不能用它，它永远只返回正式版）
            if (!includePrerelease) {
                val templates = conf.apiTemplates.ifEmpty { NetMirrors.API_TEMPLATES }
                for (tpl in templates) {
                    val url = NetMirrors.expandRepo(tpl, repo)
                    try {
                        val info = parse(fetchJson(url), repo)
                        if (info != null && !info.prerelease) return@withContext info
                    } catch (e: Exception) {
                        lastError = e
                    }
                }
            }

            // 2. 列发布列表自己挑（预览通道只走这一步）
            val listTemplates = if (conf.apiTemplates.isEmpty()) {
                NetMirrors.API_LIST_TEMPLATES
            } else {
                conf.apiTemplates.map { it.replace("/releases/latest", "/releases?per_page=15") }
            }
            for (tpl in listTemplates) {
                val url = NetMirrors.expandRepo(tpl, repo)
                try {
                    val releases = parseList(fetchArray(url), repo)
                    val picked = ReleasePicker.pick(releases, includePrerelease)
                    if (picked != null) return@withContext picked
                } catch (e: Exception) {
                    lastError = e
                }
            }

            throw lastError ?: NoReleaseException()
        }

    /** 解析发布列表；没有 APK 附件或是草稿的条目跳过 */
    private fun parseList(list: JSONArray, repo: String): List<ReleaseInfo> =
        (0 until list.length()).mapNotNull { i -> list.optJSONObject(i)?.let { parse(it, repo) } }

    private fun fetchJson(url: String): JSONObject {
        val text = httpGet(url)
        if (text.isBlank()) throw IOException("Empty body")
        val json = JSONObject(text)
        // 仓库没发过版本时 API 返回 404，上面已处理；这里兜一下 message 字段
        if (json.has("message") && !json.has("tag_name")) {
            throw NoReleaseException()
        }
        return json
    }

    private fun fetchArray(url: String): JSONArray {
        val text = httpGet(url)
        if (text.isBlank()) throw IOException("Empty body")
        return JSONArray(text)
    }

    private fun httpGet(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "LocalMusicPlayer")
        }
        try {
            when (val code = conn.responseCode) {
                HttpURLConnection.HTTP_NOT_FOUND -> throw NoReleaseException()
                !in 200..299 -> throw IOException("HTTP $code")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** 解析一个 release；草稿、没有 APK 附件返回 null（跳过这一条，而不是整体失败） */
    private fun parse(json: JSONObject, repo: String): ReleaseInfo? {
        if (json.optBoolean("draft")) return null
        val tag = json.optString("tag_name")
        if (tag.isBlank()) return null
        val assets = json.optJSONArray("assets")
        var apkUrl = ""
        var apkSize = 0L
        var apkSha256 = ""
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    apkSize = asset.optLong("size")
                    // 新版 API 才有 digest，形如 "sha256:abcd..."；没有就是空串
                    apkSha256 = asset.optString("digest").removePrefix("sha256:")
                    break
                }
            }
        }
        if (apkUrl.isEmpty()) return null
        return ReleaseInfo(
            version = Versions.fromRelease(json.optString("name"), tag),
            tag = tag,
            title = json.optString("name").ifBlank { tag },
            notes = json.optString("body").trim(),
            apkUrl = apkUrl,
            apkSize = apkSize,
            pageUrl = json.optString("html_url").ifBlank { "https://github.com/$repo/releases" },
            apkSha256 = apkSha256,
            prerelease = json.optBoolean("prerelease"),
        )
    }

    private companion object {
        const val TIMEOUT_MS = 12_000
    }
}

/**
 * 从 GitHub 发布列表里挑目标版本。列表是 `/releases` 返回的顺序，按创建时间从新到旧。
 * - 正式通道：取版本号最大的稳定版（不用列表顺序，避免列表里混进旧版本或预览版）。
 * - 预览通道：取最新发布的一条。不比较版本号——预览包的版本名是 `0.4.6-preview.123`、
 *   标签是 `preview-123`，同一版本号会反复出包，只有列表顺序能分辨哪个更新。
 */
internal object ReleasePicker {
    fun pick(releases: List<ReleaseInfo>, includePrerelease: Boolean): ReleaseInfo? =
        if (includePrerelease) {
            releases.firstOrNull()
        } else {
            releases.filter { !it.prerelease }.maxWithOrNull { a, b -> Versions.compare(a.version, b.version) }
        }
}
