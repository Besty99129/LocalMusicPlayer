package com.example.music.ui.update

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.BuildConfig
import com.example.music.R
import com.example.music.ui.components.bounceClick
import com.example.music.ui.theme.AppTheme
import com.example.music.update.DownloadState
import com.example.music.update.ReleaseInfo

/**
 * 新版本提示弹窗：说明 → 下载进度 → 安装。
 * 放在 AppScaffold 里，任何页面都能弹出。
 */
@Composable
fun UpdateDialogHost(viewModel: UpdateViewModel) {
    val release by viewModel.prompt.collectAsStateWithLifecycle()
    val download by viewModel.download.collectAsStateWithLifecycle()
    release?.let { UpdateDialog(it, download, viewModel) }
}

@Composable
private fun UpdateDialog(release: ReleaseInfo, download: DownloadState, viewModel: UpdateViewModel) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val downloading = download is DownloadState.Running

    AlertDialog(
        onDismissRequest = { if (!downloading) viewModel.dismiss() },
        properties = DialogProperties(dismissOnClickOutside = !downloading),
        containerColor = colors.card,
        title = {
            Text(stringResource(R.string.update_title, release.version), style = AppTheme.typography.headline, color = colors.label)
        },
        text = {
            Column {
                Text(
                    text = stringResource(
                        R.string.update_current,
                        BuildConfig.VERSION_NAME,
                        Formatter.formatFileSize(context, release.apkSize),
                    ),
                    style = AppTheme.typography.footnote,
                    color = colors.secondaryLabel,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = release.notes.ifBlank { stringResource(R.string.update_no_notes) },
                    style = AppTheme.typography.subhead,
                    color = colors.label,
                    modifier = Modifier
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                )
                when (download) {
                    is DownloadState.Running -> {
                        Spacer(Modifier.height(14.dp))
                        val progress = download.progress
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                color = colors.accent,
                                trackColor = colors.fill,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp)),
                            )
                        } else {
                            LinearProgressIndicator(
                                color = colors.accent,
                                trackColor = colors.fill,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                    is DownloadState.Done -> if (!viewModel.canInstall()) {
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.update_install_hint), style = AppTheme.typography.footnote, color = colors.secondaryLabel)
                    }
                    DownloadState.Failed -> {
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.update_download_failed), style = AppTheme.typography.footnote, color = colors.secondaryLabel)
                        Text(
                            text = stringResource(R.string.update_open_browser),
                            style = AppTheme.typography.footnote,
                            color = colors.accent,
                            modifier = Modifier
                                .bounceClick(haptic = false) { viewModel.openMirrorDownload(release) }
                                .padding(top = 6.dp),
                        )
                    }
                    DownloadState.None -> {
                        Text(
                            text = stringResource(R.string.update_skip),
                            style = AppTheme.typography.footnote,
                            color = colors.secondaryLabel,
                            modifier = Modifier
                                .bounceClick(haptic = false) { viewModel.skip(release) }
                                .padding(top = 14.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (download) {
                is DownloadState.Running -> TextButton(onClick = {}, enabled = false) {
                    val progress = download.progress
                    Text(
                        text = if (progress != null) stringResource(R.string.update_downloading, (progress * 100).toInt())
                        else stringResource(R.string.update_downloading_unknown),
                        style = AppTheme.typography.headline,
                        color = colors.tertiaryLabel,
                    )
                }
                is DownloadState.Done -> TextButton(onClick = { viewModel.install(download.file) }) {
                    Text(stringResource(R.string.update_install), style = AppTheme.typography.headline, color = colors.accent)
                }
                DownloadState.Failed -> TextButton(onClick = { viewModel.download(release) }) {
                    Text(stringResource(R.string.update_retry), style = AppTheme.typography.headline, color = colors.accent)
                }
                DownloadState.None -> TextButton(onClick = { viewModel.download(release) }) {
                    Text(stringResource(R.string.update_now), style = AppTheme.typography.headline, color = colors.accent)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismiss) {
                Text(
                    text = stringResource(if (downloading) R.string.cancel else R.string.update_later),
                    style = AppTheme.typography.body,
                    color = colors.accent,
                )
            }
        },
    )
}

