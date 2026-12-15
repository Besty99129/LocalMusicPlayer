package com.example.music.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.music.R
import com.example.music.ui.components.bounceClick
import com.example.music.ui.theme.AppTheme

/** iOS 风格搜索框：灰色圆角底 + 放大镜；有内容时显示清除按钮，获得焦点时右侧出现"取消"。 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.fill),
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.secondaryLabel,
                modifier = Modifier
                    .padding(start = 8.dp, end = 6.dp)
                    .size(20.dp),
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = AppTheme.typography.body.copy(color = colors.label),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    onSearch()
                    focusManager.clearFocus()
                }),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(stringResource(R.string.search_hint), style = AppTheme.typography.body, color = colors.secondaryLabel)
                        }
                        inner()
                    }
                },
            )
            if (value.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Cancel,
                    contentDescription = null,
                    tint = colors.tertiaryLabel,
                    modifier = Modifier
                        .bounceClick(haptic = false) { onValueChange("") }
                        .padding(horizontal = 8.dp)
                        .size(18.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = focused,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut(),
        ) {
            Text(
                text = stringResource(R.string.cancel),
                style = AppTheme.typography.body,
                color = colors.accent,
                modifier = Modifier
                    .bounceClick(pressedScale = 0.94f, haptic = false) {
                        onValueChange("")
                        focusManager.clearFocus()
                    }
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            )
        }
    }
}
