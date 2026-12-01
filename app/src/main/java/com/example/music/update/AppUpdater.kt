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
    data class Running(val progress: Float?) : DownloadState
    data class Done(val file: File) : DownloadState
    data object Failed : DownloadState
}

/**
 * 应用内更新：从 GitHub Releases 检查新版本、下载安装包、调起系统安装。
 * 安装包保存在应用缓存目录，不需要存储权限。
 */
@Singleton
class AppUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val source: GitHubReleaseSource,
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

    /** 打开 App 时调用：每 [AUTO_CHECK_INTERVAL_MS] 最多查一次，跳过的版本不再提示 */
    fun autoCheck() {
        if (!isConfigured) return
        scope.launch {
            val prefs = store.data.first()
            val last = prefs[KEY_LAST_CHECK] ?: 0L
            if (System.currentTimeMillis() - last < AUTO_CHECK_INTERVAL_MS) return@launch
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
                val latest = source.latest(repo)
                store.edit { it[KEY_LAST_CHECK] = System.currentTimeMillis() }
                if (Versions.isNewer(latest.version, BuildConfig.VERSION_NAME)) {
                    _checkState.value = CheckState.Available(latest)
                    val skipped = store.data.first()[KEY_SKIPPED]
                    if (manual || skipped != latest.version) _prompt.value = latest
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
        _prompt.value = null
    }

    fun skip(release: ReleaseInfo) {
        scope.launch { store.edit { it[KEY_SKIPPED] = release.version } }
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

    private suspend fun downloadApk(release: ReleaseInfo): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }
        // 只保留这一个安装包，旧的删掉
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "LocalMusicPlayer-${release.version}.apk")
        val temp = File(dir, target.name + ".part")

        val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LocalMusicPlayer")
        }
        try {
            if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize.takeIf { it > 0 }
            var read = 0L
            var lastEmit = 0L
            conn.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (isActive) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        if (read - lastEmit > 256 * 1024 || read == total) {
                            lastEmit = read
                            _download.value = DownloadState.Running(total?.let { (read.toFloat() / it).coerceIn(0f, 1f) })
                        }
                    }
                }
            }
            if (!isActive) throw IOException("Cancelled")
            if (total != null && read != total) throw IOException("Incomplete download")
            if (!temp.renameTo(target)) throw IOException("Rename failed")
            target
        } finally {
            conn.disconnect()
            temp.delete()
        }
    }

    private companion object {
        const val UPDATE_DIR = "updates"
        const val AUTO_CHECK_INTERVAL_MS = 12 * 60 * 60 * 1000L
        val KEY_LAST_CHECK = longPreferencesKey("last_check")
        val KEY_SKIPPED = stringPreferencesKey("skipped_version")
    }
}
