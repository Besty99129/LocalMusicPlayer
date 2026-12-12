package com.example.music.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.music.BuildConfig
import com.example.music.app.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

private val Context.updateDataStore by preferencesDataStore(name = "update")

/** "检查更新"的状态（设置页显示用） */
sealed interface CheckState {
    data object Idle : CheckState
    data object Checking : CheckState
    data object UpToDate : CheckState
    data class Available(val release: ReleaseInfo) : CheckState
    data object Failed : CheckState
}

/** 安装包下载状态（更新弹窗显示用） */
sealed interface DownloadState {
    data object None : DownloadState
    /** progress 为 0~1；拿不到文件大小时为 null */
    data class Running(val progress: Float?, val note: String = "") : DownloadState
    data class Done(val file: File) : DownloadState
    data object Failed : DownloadState
}

/**
 * 应用内更新：从 GitHub Releases 检查新版本、下载安装包、调起系统安装。
 * 安装包保存在应用缓存目录，不需要存储权限。
 *
 * 两个和"国内网络"直接相关的设计：
 * 1. 检查更新走多源（官方 API → 加速镜像），见 [GitHubReleaseSource]。
 * 2. 下载走多镜像 + 断点续传，见 [downloadApk]：上一个镜像失败就换下一个，
 *    成功的镜像记下来下次优先用。
 */
@Singleton
class AppUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val source: GitHubReleaseSource,
    private val remote: RemoteConfigStore,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val store = context.updateDataStore

    private val _checkState = MutableStateFlow<CheckState>(CheckState.Idle)
    val checkState: StateFlow<CheckState> = _checkState.asStateFlow()

    /** 需要弹窗提示的新版本；为 null 时不显示更新弹窗 */
    private val _prompt = MutableStateFlow<ReleaseInfo?>(null)
    val prompt: StateFlow<ReleaseInfo?> = _prompt.asStateFlow()

    private val _download = MutableStateFlow<DownloadState>(DownloadState.None)
    val download: StateFlow<DownloadState> = _download.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    val repo: String = BuildConfig.GITHUB_REPO
    val isConfigured: Boolean get() = repo.isNotBlank()
    val repoPageUrl: String get() = "https://github.com/$repo"

    /** 打开 App 时调用：正式通道 12 小时一次，预览通道 30 分钟一次；跳过的版本不再提示 */
    fun autoCheck() {
        if (!isConfigured) return
        scope.launch {
            remote.refreshIfStale()
            val conf = remote.get()
            val intervalMs = if (conf.isPreview) {
                PREVIEW_CHECK_INTERVAL_MS
            } else {
                conf.checkIntervalMinutes.coerceIn(30, 7 * 24 * 60).toLong() * 60_000L
            }
            val last = store.data.first()[KEY_LAST_CHECK] ?: 0L
            if (System.currentTimeMillis() - last < intervalMs) return@launch
            check(manual = false)
        }
    }

    /** 设置页手动检查：有新版本一定弹窗（即使之前跳过了） */
    fun checkNow() {
        if (!isConfigured) return
        scope.launch { check(manual = true) }
    }

    private suspend fun check(manual: Boolean) {
        if (checkJob?.isActive == true) return
        checkJob = scope.launch {
            _checkState.value = CheckState.Checking
            try {
                val conf = remote.get()
                val latest = source.latest(repo, includePrerelease = conf.isPreview)
                store.edit { it[KEY_LAST_CHECK] = System.currentTimeMillis() }
                val hasNewer = if (conf.isPreview) {
                    // 预览通道：tag 变了就是新包（同一个版本号会反复出包，不比较版本号）
                    latest.tag != store.data.first()[KEY_INSTALLED_TAG]
                } else {
                    Versions.isNewer(latest.version, BuildConfig.VERSION_NAME)
                }
                if (hasNewer) {
                    _checkState.value = CheckState.Available(latest)
                    val skipped = store.data.first()[KEY_SKIPPED]
                    val skipKey = if (conf.isPreview) latest.tag else latest.version
                    if (manual || skipped != skipKey) _prompt.value = latest
                } else {
                    _checkState.value = CheckState.UpToDate
                }
            } catch (_: NoReleaseException) {
                _checkState.value = CheckState.UpToDate
            } catch (_: Exception) {
                _checkState.value = CheckState.Failed
            }
        }
        checkJob?.join()
    }

    /** 重新打开更新弹窗（设置页点击"有新版本"时） */
    fun showPrompt(release: ReleaseInfo) {
        _prompt.value = release
    }

    fun dismissPrompt() {
        if (_download.value is DownloadState.Running) cancelDownload()
        // 预览通道：关掉弹窗就当"这个包我看过了"，在新包出现前不再打扰
        _prompt.value?.let { release ->
            scope.launch {
                if (remote.get().isPreview) {
                    store.edit { it[KEY_INSTALLED_TAG] = release.tag }
                }
            }
        }
        _prompt.value = null
    }

    fun skip(release: ReleaseInfo) {
        scope.launch {
            val conf = remote.get()
            store.edit { it[KEY_SKIPPED] = if (conf.isPreview) release.tag else release.version }
        }
        dismissPrompt()
    }

    fun startDownload(release: ReleaseInfo) {
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            _download.value = DownloadState.Running(0f)
            try {
                val file = downloadApk(release)
                _download.value = DownloadState.Done(file)
                install(file)
            } catch (_: Exception) {
                if (isActive) _download.value = DownloadState.Failed
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        _download.value = DownloadState.None
    }

    /** 调起系统安装界面；还没允许"安装未知应用"时先跳到对应设置页 */
    fun install(file: File) {
        if (!canInstallPackages()) {
            openInstallPermissionSettings()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    private fun openInstallPermissionSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            openUrl(repoPageUrl + "/releases/latest")
        }
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /**
     * 兜底：用浏览器打开镜像下载地址（不走 App 内下载）。
     * 比打开 GitHub 发布页实用——发布页在国内同样可能打不开。
     */
    fun openMirrorDownload(release: ReleaseInfo) {
        scope.launch {
            val url = runCatching {
                val conf = remote.get()
                val preferred = store.data.first()[KEY_MIRROR]
                NetMirrors.candidates(release.apkUrl, conf.mirrors, preferred).firstOrNull()?.url
            }.getOrNull() ?: release.apkUrl
            openUrl(url)
        }
    }

    /**
     * 多镜像下载：依次尝试候选地址，任何一步失败就换下一个；支持 .part 断点续传，
     * 下完校验大小和 SHA-256（有的话）。
     */
    private suspend fun downloadApk(release: ReleaseInfo): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }
        val target = File(dir, "LocalMusicPlayer-${release.version}.apk")
        val temp = File(dir, target.name + ".part")
        // 只清理旧版本留下的文件，当前版本的 .part 留着续传
        dir.listFiles()?.forEach { file ->
            if (!file.name.startsWith(target.name)) file.delete()
        }

        val conf = remote.get()
        val preferred = store.data.first()[KEY_MIRROR]
        val candidates = NetMirrors.candidates(release.apkUrl, conf.mirrors, preferred)

        var lastError: Exception? = null
        for (candidate in candidates) {
            if (!isActive) throw IOException("Cancelled")
            val note = mirrorName(candidate.url)
            _download.value = DownloadState.Running(0f, note)
            try {
                fetch(candidate.url, temp, release)
                if (!isActive) throw IOException("Cancelled")
                if (temp.exists()) {
                    if (!temp.renameTo(target)) {
                        temp.copyTo(target, overwrite = true)
                        temp.delete()
                    }
                }
                if (!target.exists() || target.length() <= 0L) throw IOException("Empty file")
                // 记住这个镜像可用，下次直接用它
                store.edit { it[KEY_MIRROR] = candidate.template }
                return@withContext target
            } catch (e: Exception) {
                if (!isActive) throw IOException("Cancelled")
                lastError = e
            }
        }
        throw lastError ?: IOException("All mirrors failed")
    }

    /** 从单个地址下载到 temp；支持续传 */
    private fun fetch(url: String, temp: File, release: ReleaseInfo) {
        val already = if (temp.exists()) temp.length() else 0L
        if (already > 0 && release.apkSize > 0 && already >= release.apkSize) return

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LocalMusicPlayer")
            if (already > 0) setRequestProperty("Range", "bytes=$already-")
        }
        try {
            val code = conn.responseCode
            val resuming = code == HttpURLConnection.HTTP_PARTIAL && already > 0
            if (code !in 200..299) throw IOException("HTTP $code")
            if (!resuming) temp.delete()
            temp.parentFile?.mkdirs()

            val startAt = if (resuming) already else 0L
            val contentLen = conn.contentLengthLong
            val total = when {
                release.apkSize > 0 -> release.apkSize
                contentLen > 0 -> startAt + contentLen
                else -> -1L
            }
            var read = startAt
            var lastEmit = 0L
            conn.inputStream.use { input ->
                java.io.FileOutputStream(temp, resuming).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        if (read - lastEmit > 128 * 1024) {
                            lastEmit = read
                            val p = if (total > 0) (read.toFloat() / total).coerceIn(0f, 1f) else null
                            _download.value = DownloadState.Running(p, mirrorName(url))
                        }
                    }
                }
            }
            if (total > 0 && read != total) throw IOException("Incomplete: $read/$total")
            val digest = release.apkSha256
            if (digest.isNotBlank()) {
                val actual = sha256(temp)
                if (!actual.equals(digest, ignoreCase = true)) {
                    temp.delete()
                    throw IOException("SHA-256 mismatch")
                }
            }
            _download.value = DownloadState.Running(1f, mirrorName(url))
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                md.update(buffer, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    /** 状态文案里显示用：镜像域名 */
    private fun mirrorName(url: String): String = runCatching {
        URL(url).host ?: ""
    }.getOrDefault("")

    /** 装完之后调用：记下装的是哪个 tag（预览通道用来判断有没有新包） */
    fun markInstalled(releaseTag: String) {
        scope.launch { store.edit { it[KEY_INSTALLED_TAG] = releaseTag } }
    }

    private companion object {
        const val UPDATE_DIR = "updates"
        const val PREVIEW_CHECK_INTERVAL_MS = 60 * 60 * 1000L
        const val CONNECT_TIMEOUT_MS = 8_000
        const val READ_TIMEOUT_MS = 30_000
        val KEY_LAST_CHECK = longPreferencesKey("last_check")
        val KEY_SKIPPED = stringPreferencesKey("skipped_version")
        val KEY_MIRROR = stringPreferencesKey("best_mirror")
        val KEY_INSTALLED_TAG = stringPreferencesKey("installed_tag")
    }
}
