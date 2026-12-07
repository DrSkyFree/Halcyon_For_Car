package com.ella.music

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ella.music.data.BottomBarStyle
import com.ella.music.ui.navigation.Screen
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 侧边栏里独立搜索项的插入位置。
 *
 * 合并搜索时搜索本来就是页签之一，不需要额外插入，返回 -1；
 * 未合并且页签里已含搜索时同样返回 -1。否则独立搜索项插在「设置」之前，
 * 保证「设置」始终排在搜索之下；没有设置条目时排在最后（返回页签数量）。
 */
internal fun railSearchInsertIndex(tabRoutes: List<String>, mergeSearch: Boolean): Int {
    if (mergeSearch) return -1
    if (tabRoutes.any { it.isSearchRoute() }) return -1
    val settingsIndex = tabRoutes.indexOfFirst { it.substringBefore('?') == Screen.Settings.baseRoute }
    return if (settingsIndex >= 0) settingsIndex else tabRoutes.size
}

/** Adapted from KnSQL's App.kt SectionRail and ui/Adaptive.kt wide-screen layout. */
internal fun useNavigationRail(
    style: BottomBarStyle,
    windowWidthDp: Float,
    windowHeightDp: Float,
    tablet: Boolean
): Boolean {
    if (windowWidthDp <= 0f || windowHeightDp <= 0f) return false
    // Landscape navigation follows the window, regardless of the portrait dock preference.
    if (windowWidthDp > windowHeightDp) return true
    return style == BottomBarStyle.Normal && windowWidthDp >= 600f &&
        (tablet || windowWidthDp >= 840f || windowHeightDp / windowWidthDp < 1.2f)
}

@Composable
internal fun MainNavigationRail(
    tabs: List<BottomDockTab>,
    currentTabRoute: String?,
    currentRoute: String?,
    mergeSearch: Boolean,
    onNavigate: (String) -> Unit,
    onNavigateSearch: () -> Unit,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier
) {
    val surface = MiuixTheme.colorScheme.surface
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val blurSupported = remember { isRuntimeShaderSupported() }
    val railBackground = when {
        backdrop != null && blurSupported -> Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { RectangleShape },
            effects = { blur(24.dp.toPx()) },
            onDrawSurface = { drawRect(surface.copy(alpha = if (dark) 0.46f else 0.62f)) }
        )
        backdrop != null -> Modifier.background(surface.copy(alpha = 0.86f))
        else -> Modifier.background(surface)
    }
    // 车机版 D-08：侧边栏固定为默认宽度，不再提供展开 / 收起开关。
    // MIUIX 的 NavigationRail 只在传入 state 时才渲染展开按钮，不传 state 即没有该按钮，
    // 同时条目走不可展开的固定布局，宽度取默认 minWidth。
    NavigationRail(
        expanded = false,
        modifier = modifier.then(railBackground),
        defaultWindowInsetsPadding = true,
        color = Color.Transparent
    ) {
        // 未合并搜索时，搜索是一个独立条目。要求「设置」始终排在搜索之下，
        // 因此独立搜索项插在「设置」条目之前；没有设置条目时才排在最后。
        val searchInsertIndex = railSearchInsertIndex(tabs.map { it.route }, mergeSearch)
        tabs.forEachIndexed { index, tab ->
            if (index == searchInsertIndex) {
                NavigationRailItem(
                    selected = currentRoute.isSearchRoute(),
                    onClick = { if (!currentRoute.isSearchRoute()) onNavigateSearch() },
                    icon = MiuixIcons.Basic.Search,
                    label = stringResource(R.string.common_search)
                )
            }
            val selected = if (tab.route.isSearchRoute()) currentRoute.isSearchRoute()
                else !currentRoute.isSearchRoute() && currentTabRoute == tab.route
            NavigationRailItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        if (tab.route.isSearchRoute()) onNavigateSearch() else onNavigate(tab.route)
                    }
                },
                icon = tab.icon,
                label = tab.label
            )
        }
        if (searchInsertIndex >= tabs.size) {
            NavigationRailItem(
                selected = currentRoute.isSearchRoute(),
                onClick = { if (!currentRoute.isSearchRoute()) onNavigateSearch() },
                icon = MiuixIcons.Basic.Search,
                label = stringResource(R.string.common_search)
            )
        }
    }
}
