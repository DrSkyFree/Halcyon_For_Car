package com.ella.music.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Filter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.ella.music.ui.components.EllaGlassListPopup

/**
 * 车机版只保留「红心」这一档筛选：点一下按红心过滤，再点一下取消。
 * 原来的评级分档（未评级 / 全部星级 / 1-5 星）已随评级功能整体移除。
 */
@Composable
internal fun FavoriteFilterToggle(
    active: Boolean,
    onToggle: () -> Unit,
    tint: Color = MiuixTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onToggle()
        },
        modifier = modifier
    ) {
        Icon(
            painter = androidx.compose.ui.res.painterResource(
                if (active) com.ella.music.R.drawable.ic_notification_favorite_filled
                else com.ella.music.R.drawable.ic_notification_favorite
            ),
            contentDescription = stringResource(R.string.rating_filter_hearted_songs),
            tint = if (active) MiuixTheme.colorScheme.primary else tint,
            modifier = Modifier.size(24.dp)
        )
    }
}
