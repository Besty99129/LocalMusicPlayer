package com.example.music.ui.update

import androidx.lifecycle.ViewModel
import com.example.music.update.AppUpdater
import com.example.music.update.CheckState
import com.example.music.update.DownloadState
import com.example.music.update.ReleaseInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import javax.inject.Inject

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updater: AppUpdater,
) : ViewModel() {

    val checkState: StateFlow<CheckState> = updater.checkState
    val prompt: StateFlow<ReleaseInfo?> = updater.prompt
    val download: StateFlow<DownloadState> = updater.download
    val isConfigured: Boolean get() = updater.isConfigured
    val repoPageUrl: String get() = updater.repoPageUrl

    fun autoCheck() = updater.autoCheck()
    fun checkNow() = updater.checkNow()
    fun showPrompt(release: ReleaseInfo) = updater.showPrompt(release)
    fun dismiss() = updater.dismissPrompt()
    fun skip(release: ReleaseInfo) = updater.skip(release)
    fun download(release: ReleaseInfo) = updater.startDownload(release)
    fun install(file: File) = updater.install(file)
    fun openUrl(url: String) = updater.openUrl(url)

    /** 下载失败时用浏览器打开镜像链接 */
    fun openMirrorDownload(release: ReleaseInfo) = updater.openMirrorDownload(release)
    fun canInstall(): Boolean = updater.canInstallPackages()
}
