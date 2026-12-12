package com.example.music.ui.settings

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.BuildConfig
import com.example.music.R
import com.example.music.core.prefs.AccentColor
import com.example.music.core.prefs.SettingsRepository
import com.example.music.core.prefs.ThemeMode
import com.example.music.ui.components.GroupedSection
import com.example.music.ui.components.Chevron
import com.example.music.ui.components.NavIconButton
import com.example.music.ui.update.UpdateViewModel
import com.example.music.update.CheckState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.ListRow
import com.example.music.ui.components.bottomDivider
import com.example.music.ui.components.bounceClick
import com.example.music.ui.components.pressHighlight
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.color
import com.example.music.ui.theme.swatch

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val minDuration by viewModel.minDurationSec.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val updateCheck by updateViewModel.checkState.collectAsStateWithLifecycle()
    val scanFolders by viewModel.scanFolders.collectAsStateWithLifecycle()
    val indexedCount by viewModel.indexedCount.collectAsStateWithLifecycle()

    // 选择要额外扫描的文件夹：系统媒体库不管的目录，由 App 自己遍历后交给系统收录。
    // 存的是 SAF 树 URI —— Android 11+ 下拿不到目录的 File 列举权限，只能靠这个授权遍历。
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        viewModel.addScanFolder(uri.toString())
    }

    // 从系统设置页回来时刷新电池优化状态
    var batteryUnrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        batteryUnrestricted = isIgnoringBatteryOptimizations(context)
    }

    LargeTitleScreen(
        title = stringResource(R.string.settings),
        onBack = onBack,
        backLabel = stringResource(R.string.library_title),
        background = colors.groupedBackground,
    ) {
        item(key = "appearance") {
            GroupedSection(header = stringResource(R.string.settings_section_appearance)) {
                ListRow(
                    title = stringResource(R.string.settings_accent),
                    onClick = null,
                    showDivider = false,
                    trailing = {
                        Text(
                            stringResource(appearance.accent.swatch.labelRes),
                            style = AppTheme.typography.body,
                            color = colors.secondaryLabel,
                        )
                    },
                )
                AccentPicker(
                    selected = appearance.accent,
                    onSelect = viewModel::setAccent,
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        .bottomDivider(true, startIndent = 0.dp)
                        .padding(bottom = 14.dp),
                )
                ListRow(title = stringResource(R.string.settings_theme_mode), onClick = null, showDivider = false)
                SegmentedControl(
                    options = ThemeMode.entries,
                    selected = appearance.themeMode,
                    label = { mode ->
                        stringResource(
                            when (mode) {
                                ThemeMode.SYSTEM -> R.string.theme_system
                                ThemeMode.LIGHT -> R.string.theme_light
                                ThemeMode.DARK -> R.string.theme_dark
                            },
                        )
                    },
                    onSelect = viewModel::setThemeMode,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                )
            }
        }

        item(key = "library") {
            GroupedSection(
                header = stringResource(R.string.settings_section_library),
                footer = stringResource(R.string.settings_rescan_footer),
            ) {
                ListRow(
                    title = stringResource(R.string.rescan),
                    titleColor = colors.accent,
                    onClick = if (scanStatus.isScanning) null else viewModel::rescan,
                    showDivider = false,
                    trailing = {
                        if (scanStatus.isScanning) {
                            CircularProgressIndicator(
                                color = colors.secondaryLabel,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                stringResource(R.string.settings_song_total, songCount),
                                style = AppTheme.typography.body,
                                color = colors.secondaryLabel,
                            )
                        }
                    },
                )
            }
        }

        item(key = "scan_folders") {
            GroupedSection(
                header = stringResource(R.string.settings_section_scan_folders),
                footer = stringResource(R.string.settings_scan_folders_footer),
            ) {
                scanFolders.forEach { entry ->
                    val (name, relative) = scanFolderLabel(entry)
                    ListRow(
                        title = name,
                        subtitle = relative,
                        onClick = null,
                        showDivider = true,
                        trailing = {
                            NavIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.settings_remove_folder),
                                onClick = { viewModel.removeScanFolder(entry) },
                            )
                        },
                    )
                }
                indexedCount?.let { count ->
                    ListRow(
                        title = stringResource(R.string.settings_indexed_result, count),
                        onClick = null,
                        showDivider = true,
                    )
                }
                ListRow(
                    title = stringResource(R.string.settings_add_scan_folder),
                    titleColor = colors.accent,
                    onClick = { pickFolder.launch(null) },
                    showDivider = false,
                    leading = {
                        Icon(
                            Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                )
            }
        }

        item(key = "scan") {
            GroupedSection(
                header = stringResource(R.string.settings_section_scan),
                footer = stringResource(R.string.settings_min_duration_footer),
            ) {
                ListRow(title = stringResource(R.string.settings_min_duration), onClick = null, showDivider = false)
                SegmentedControl(
                    options = SettingsRepository.MIN_DURATION_OPTIONS,
                    selected = minDuration,
                    label = { sec ->
                        if (sec == 0) stringResource(R.string.settings_no_limit) else stringResource(R.string.settings_seconds, sec)
                    },
                    onSelect = viewModel::setMinDurationSec,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                )
            }
        }

        item(key = "background") {
            GroupedSection(
                header = stringResource(R.string.settings_section_background),
                footer = stringResource(R.string.settings_battery_footer),
            ) {
                ListRow(
                    title = stringResource(R.string.settings_battery),
                    onClick = if (batteryUnrestricted) null else ({ openBatterySettings(context) }),
                    showDivider = false,
                    trailing = {
                        Text(
                            text = stringResource(
                                if (batteryUnrestricted) R.string.settings_battery_ignored else R.string.settings_battery_restricted,
                            ),
                            style = AppTheme.typography.body,
                            color = if (batteryUnrestricted) colors.secondaryLabel else colors.accent,
                        )
                    },
                )
            }
        }

        item(key = "about") {
            GroupedSection(header = stringResource(R.string.settings_section_about)) {
                ListRow(
                    title = stringResource(R.string.settings_version),
                    onClick = null,
                    trailing = {
                        Text(BuildConfig.VERSION_NAME, style = AppTheme.typography.body, color = colors.secondaryLabel)
                    },
                )
                val check = updateCheck
                ListRow(
                    title = stringResource(R.string.settings_check_update),
                    titleColor = colors.accent,
                    onClick = when {
                        !updateViewModel.isConfigured || check == CheckState.Checking -> null
                        check is CheckState.Available -> ({ updateViewModel.showPrompt(check.release) })
                        else -> updateViewModel::checkNow
                    },
                    showDivider = updateViewModel.isConfigured,
                    trailing = {
                        when {
                            !updateViewModel.isConfigured -> SettingValue(stringResource(R.string.update_not_configured))
                            check == CheckState.Checking -> CircularProgressIndicator(
                                color = colors.secondaryLabel,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            check == CheckState.UpToDate -> SettingValue(stringResource(R.string.update_up_to_date))
                            check is CheckState.Available -> SettingValue(
                                stringResource(R.string.update_available_short, check.release.version),
                                highlight = true,
                            )
                            check == CheckState.Failed -> SettingValue(stringResource(R.string.update_check_failed))
                            else -> Unit
                        }
                    },
                )
                if (updateViewModel.isConfigured) {
                    ListRow(
                        title = stringResource(R.string.settings_project_page),
                        onClick = { updateViewModel.openUrl(updateViewModel.repoPageUrl) },
                        showDivider = false,
                        trailing = { Chevron() },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingValue(text: String, highlight: Boolean = false) {
    Text(
        text = text,
        style = AppTheme.typography.body,
        color = if (highlight) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
    )
}

/** 主题色选择：一排色块，选中的带外圈和对勾 */
@Composable
private fun AccentPicker(
    selected: AccentColor,
    onSelect: (AccentColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = AppTheme.colors.isDark
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        AccentColor.entries.forEach { accent ->
            val color = accent.color(dark)
            val isSelected = accent == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .bounceClick(pressedScale = 0.85f) { onSelect(accent) }
                    .then(if (isSelected) Modifier.border(2.dp, color, CircleShape) else Modifier)
                    .padding(if (isSelected) 4.dp else 2.dp)
                    .clip(CircleShape)
                    .background(color),
            ) {
                if (isSelected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** iOS 风格的分段选择器 */
@Composable
private fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(colors.fill)
            .padding(2.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Text(
                text = label(option),
                style = if (isSelected) AppTheme.typography.footnote.copy(fontWeight = AppTheme.typography.headline.fontWeight) else AppTheme.typography.footnote,
                color = colors.label,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isSelected) colors.card else colors.fill.copy(alpha = 0f))
                    .pressHighlight { onSelect(option) }
                    .padding(vertical = 7.dp),
            )
        }
    }
}

/**
 * 把存下来的 SAF 树 URI 转成「文件夹名 + 内部存储里的相对路径」用于显示。
 * content://com.android.externalstorage.documents/tree/primary%3AMyMusic
 *   → primary:MyMusic → ("MyMusic", "MyMusic")
 */
private fun scanFolderLabel(entry: String): Pair<String, String> {
    val docId = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(entry)) }.getOrNull()
        ?: return entry to ""
    val relative = docId.substringAfter(':', "").trim('/')
    val name = relative.substringAfterLast('/').ifEmpty { docId.substringAfter(':') }
    return name.ifEmpty { docId } to relative
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

@SuppressLint("BatteryLife")
private fun openBatterySettings(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    try {
        context.startActivity(direct)
    } catch (_: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }
}
