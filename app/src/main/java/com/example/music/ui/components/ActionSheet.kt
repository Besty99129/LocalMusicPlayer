package com.example.music.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.DestructiveRed
import kotlinx.coroutines.launch

/** 在操作表里点击某项：先播放收起动画，再执行操作 */
fun interface DismissThen {
    operator fun invoke(after: () -> Unit)
}

/**
 * iOS 风格的底部操作表（长按菜单、选择歌单等）。
 * 内容里用 [DismissThen] 先收起再执行，避免面板突然消失。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(
    onDismiss: () -> Unit,
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.(dismissThen: DismissThen) -> Unit,
) {
    val colors = AppTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val dismissThen = DismissThen { after ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            after()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card,
        contentColor = colors.label,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.tertiaryLabel) },
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (header != null) {
                header()
                SheetDivider()
            }
            content(dismissThen)
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** 操作表里的一项：文字在左，图标在右（与 iOS 上下文菜单一致） */
@Composable
fun ActionSheetItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
    showDivider: Boolean = true,
) {
    val colors = AppTheme.colors
    val tint = if (destructive) DestructiveRed else colors.label
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .pressHighlight(onClick = onClick)
            .padding(horizontal = 20.dp)
            .bottomDivider(showDivider, startIndent = 0.dp),
    ) {
        Text(label, style = AppTheme.typography.body, color = tint, modifier = Modifier.weight(1f))
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** 操作表顶部的标题 */
@Composable
fun SheetTitle(text: String) {
    Text(
        text = text,
        style = AppTheme.typography.headline,
        color = AppTheme.colors.label,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp),
    )
}

/** 操作表里分组之间的粗分割 */
@Composable
fun SheetDivider() {
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .bottomDivider(true, startIndent = 0.dp),
    )
}
