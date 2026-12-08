package com.ella.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.ui.display.CarTouchTargets
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 顶栏里的「多选」入口按钮。
 *
 * 车机版的顶栏动作都是纯图标，驾驶员很难把一个图标和「多选」联系起来，
 * 而长按曲目进入多选更是完全不可见的交互。这里给一个带文字的胶囊按钮，
 * 命中区不小于 [CarTouchTargets.Minimum]（48dp），一眼就能看懂、一次就能点中。
 */
@Composable
internal fun MultiSelectTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            // 带文字的胶囊比玻璃圆宽，不能再套一层圆形玻璃底。
            .withoutGlassCircle()
            .heightIn(min = CarTouchTargets.Minimum)
            .clip(RoundedCornerShape(50.dp))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.library_multi_select),
            fontSize = 15.sp,
            color = MiuixTheme.colorScheme.onSurface
        )
    }
}
