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

    /** 正式通道：取 latest（不含 prerelease） */
    suspend fun latest(repo: String, includePrerelease: Boolean = false): ReleaseInfo =
        withContext(Dispatchers.IO) {
            val conf = remote.get()
            val templates = conf.apiTemplates.ifEmpty { NetMirrors.API_TEMPLATES }
            var lastError: Exception? = null

            // 1. 先试 latest 接口
            for (tpl in templates) {
                val url = NetMirrors.expandRepo(tpl, repo)
                try {
                    val json = fetchJson(url)
                    val info = parse(json, repo)
                    if (info != null) return@withContext info
                } catch (e: NoReleaseException) {
                    lastError = e
                } catch (e: Exception) {
                    lastError = e
                }
            }

            // 2. latest 拿不到（例如只有 prerelease），退一步列发布列表自己挑
            val listTemplates = if (conf.apiTemplates.isEmpty()) {
                NetMirrors.API_LIST_TEMPLATES
            } else {
                conf.apiTemplates.map { it.replace("/releases/latest", "/releases?per_page=15") }
            }
            for (tpl in listTemplates) {
                val url = NetMirrors.expandRepo(tpl, repo)
                try {
                    val list = fetchArray(url)
                    val picked = pick(list, includePrerelease, repo)
                    if (picked != null) return@withContext picked
                } catch (e: Exception) {
                    lastError = e
                }
            }

            throw lastError ?: NoReleaseException()
        }

    /** 从发布列表里挑：正式通道取最新的非 prerelease，预览通道取最新的一条 */
    private fun pick(list: JSONArray, includePrerelease: Boolean, repo: String): ReleaseInfo? {
        var best: ReleaseInfo? = null
        for (i in 0 until list.length()) {
            val json = list.optJSONObject(i) ?: continue
            if (json.optBoolean("draft")) continue
            val isPre = json.optBoolean("prerelease")
            if (isPre && !includePrerelease) continue
            val info = parse(json, repo) ?: continue
            if (best == null || Versions.isNewer(info.version, best.version)) best = info
        }
        return best
    }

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

    /** 解析一个 release；没有 APK 附件返回 null（跳过这一条，而不是整体失败） */
    private fun parse(json: JSONObject, repo: String): ReleaseInfo? {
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
            version = Versions.normalize(tag),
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
