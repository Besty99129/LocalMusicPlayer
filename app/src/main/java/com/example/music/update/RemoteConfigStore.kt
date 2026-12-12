package com.example.music.update

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.music.BuildConfig
import com.example.music.app.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

private val Context.remoteConfigDataStore by preferencesDataStore(name = "remote_config")

/**
 * 远程配置。一份 JSON 放在仓库里（update.json），App 启动和检查更新时拉一次并缓存到本地。
 *
 * 作用：把"改一个常量就得发版"的东西挪到线上——镜像列表、各种阈值、功能开关、
 * 以及 [rules] 规则包（正则列表），改 JSON 提交即对所有已装用户生效。
 *
 * 设计原则：任何字段缺失、JSON 解析失败、网络失败，都退回默认值，绝不因为配置问题崩溃或卡住。
 */
@Serializable
data class RemoteConf(
    /** 更新通道：stable（正式版）/ preview（预览版，push main 即出包） */
    val channel: String = "stable",
    /** 下载镜像模板，{{url}} 为原始地址；空 = 用 [NetMirrors.DEFAULT] */
    val mirrors: List<String> = emptyList(),
    /** 检查更新（GitHub API）地址模板，{{repo}} 为 owner/repo；空 = 用 [NetMirrors.API_TEMPLATES] */
    val apiTemplates: List<String> = emptyList(),
    /** 自动检查更新的间隔（分钟） */
    val checkIntervalMinutes: Int = 720,
    /** 功能开关 */
    val flags: Map<String, Boolean> = emptyMap(),
    /** 数值参数：阈值、延时之类 */
    val numbers: Map<String, Int> = emptyMap(),
    /** 文本参数 */
    val strings: Map<String, String> = emptyMap(),
    /** 规则包：名字 → 正则列表。用于解析类逻辑的热修复（文件名清洗、歌词容错等） */
    val rules: Map<String, List<String>> = emptyMap(),
    /** App 内提示语，键值可以覆盖写死的文案 */
    val notices: Map<String, String> = emptyMap(),
) {
    fun flag(name: String, default: Boolean = false): Boolean = flags[name] ?: default

    fun number(name: String, default: Int): Int = numbers[name] ?: default

    fun text(name: String, default: String = ""): String = strings[name] ?: default

    fun notice(name: String, default: String = ""): String = notices[name] ?: default

    /** 取一组正则；单条写错只丢那一条，不影响其它 */
    fun regexes(name: String): List<Regex> =
        rules[name].orEmpty().mapNotNull { runCatching { Regex(it) }.getOrNull() }

    /** 当前方案是预览通道就返回 true */
    val isPreview: Boolean get() = channel.equals("preview", ignoreCase = true)
}

@Singleton
class RemoteConfigStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val store = context.remoteConfigDataStore
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Volatile
    private var cached: RemoteConf? = null

    @Volatile
    private var lastRefreshAt: Long = 0L

    /** 当前生效的配置快照（同步读，给 Flow / 界面逻辑用，不阻塞） */
    @Volatile
    private var snapshot: RemoteConf = RemoteConf()

    fun peek(): RemoteConf = snapshot

    /** 两次拉取之间的最小间隔，避免每次启动都打网络 */
    private val minRefreshIntervalMs: Long = 30 * 60 * 1000L

    /** 读配置：内存 → 磁盘 → 默认值 */
    suspend fun get(): RemoteConf {
        cached?.let { return it }
        val prefs = store.data.first()
        val raw = prefs[KEY_JSON]
        val conf = raw?.let {
            runCatching { json.decodeFromString(RemoteConf.serializer(), it) }.getOrNull()
        } ?: RemoteConf()
        lastRefreshAt = prefs[KEY_AT] ?: 0L
        cached = conf
        snapshot = conf
        return conf
    }

    /** App 启动时调一次：需要的话在后台刷新，不阻塞界面 */
    fun refreshIfStale() {
        scope.launch {
            val now = System.currentTimeMillis()
            get()
            if (now - lastRefreshAt < minRefreshIntervalMs) return@launch
            refresh()
        }
    }

    /** 强制拉一次线上配置；成功返回 true */
    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        val body = fetch() ?: return@withContext false
        val parsed = runCatching {
            json.decodeFromString(RemoteConf.serializer(), body)
        }.getOrNull() ?: return@withContext false
        cached = parsed
        snapshot = parsed
        lastRefreshAt = System.currentTimeMillis()
        store.edit {
            it[KEY_JSON] = body
            it[KEY_AT] = lastRefreshAt
        }
        true
    }

    /** 依次尝试所有配置文件地址，第一个成功返回的用 */
    private fun fetch(): String? {
        for (url in manifestUrls()) {
            val text = runCatching { httpGet(url) }.getOrNull()
            if (!text.isNullOrBlank() && text.trimStart().startsWith("{")) return text
        }
        return null
    }

    private fun httpGet(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LocalMusicPlayer")
            setRequestProperty("Accept", "application/json")
            // jsDelivr / 代理会缓存，禁用本地缓存才能拿到新内容
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * 配置文件地址，按可用性排序：
     * 1. 打包时写死的 UPDATE_MANIFEST_URL（推荐指向自己的对象存储，最稳）
     * 2. jsDelivr 拉 raw（国内可达，比直连 raw 稳）
     * 3. 加速镜像拉 raw
     * 4. 直连 raw
     */
    private fun manifestUrls(): List<String> {
        val explicit = BuildConfig.UPDATE_MANIFEST_URL
        if (explicit.isNotBlank()) {
            // 自己的对象存储已经是最稳的地址，不用再套 GitHub 镜像
            return listOf(explicit)
        }
        val repo = BuildConfig.GITHUB_REPO
        if (repo.isBlank()) return emptyList()
        val stamp = System.currentTimeMillis() / 600_000L // 10 分钟一个值，绕过 CDN 缓存又不至于每次都变
        val raw = "https://raw.githubusercontent.com/$repo/main/update.json"
        return listOf(
            "https://cdn.jsdelivr.net/gh/$repo@main/update.json?t=$stamp",
            "https://gh-proxy.com/$raw",
            raw,
        )
    }

    private companion object {
        val KEY_JSON = stringPreferencesKey("conf_json")
        val KEY_AT = longPreferencesKey("conf_at")
    }
}
