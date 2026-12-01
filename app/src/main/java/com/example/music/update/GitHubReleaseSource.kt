package com.example.music.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/** 仓库还没有发布过任何版本 */
class NoReleaseException : IOException("No release published yet")

/** 读取 GitHub 仓库的最新发布（公开仓库无需登录）。 */
@Singleton
class GitHubReleaseSource @Inject constructor() {

    suspend fun latest(repo: String): ReleaseInfo = withContext(Dispatchers.IO) {
        val conn = (URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "LocalMusicPlayer")
        }
        try {
            when (val code = conn.responseCode) {
                HttpURLConnection.HTTP_NOT_FOUND -> throw NoReleaseException()
                !in 200..299 -> throw IOException("HTTP $code")
            }
            parse(JSONObject(conn.inputStream.bufferedReader().use { it.readText() }))
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(json: JSONObject): ReleaseInfo {
        val tag = json.getString("tag_name")
        val assets = json.optJSONArray("assets")
        var apkUrl = ""
        var apkSize = 0L
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    apkSize = asset.optLong("size")
                    break
                }
            }
        }
        if (apkUrl.isEmpty()) throw IOException("Release $tag has no APK")
        return ReleaseInfo(
            version = Versions.normalize(tag),
            title = json.optString("name").ifBlank { tag },
            notes = json.optString("body").trim(),
            apkUrl = apkUrl,
            apkSize = apkSize,
            pageUrl = json.optString("html_url"),
        )
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
    }
}
