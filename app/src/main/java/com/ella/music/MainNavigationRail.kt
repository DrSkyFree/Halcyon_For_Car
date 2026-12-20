package com.ella.music

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.data.BottomBarStyle
import com.ella.music.ui.navigation.Screen
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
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

/**
 * 是否使用左侧导航栏。
 *
 * 本应用只面向横屏车机：窗口宽度大于高度就用左侧导航栏，不再看底栏样式，
 * 也不再为竖屏/窄窗口保留底部导航分支。
 * 保留 [style] 与 [tablet] 形参是为了不牵动调用点，它们在横屏判定里已无意义。
 */
@Suppress("UNUSED_PARAMETER")
internal fun useNavigationRail(
    style: BottomBarStyle,
    windowWidthDp: Float,
    windowHeightDp: Float,
    tablet: Boolean
): Boolean {
    if (windowWidthDp <= 0f || windowHeightDp <= 0f) return false
    return windowWidthDp > windowHeightDp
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
    // 侧栏条目自绘：去掉 MIUIX 默认的方形 / 椭圆选中遮罩，改为图标与文字着色 + 图标光晕。
    Column(
        modifier = modifier.then(railBackground).fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 未合并搜索时，搜索是一个独立条目。要求「设置」始终排在搜索之下，
        // 因此独立搜索项插在「设置」条目之前；没有设置条目时才排在最后。
        val searchInsertIndex = railSearchInsertIndex(tabs.map { it.route }, mergeSearch)
        tabs.forEachIndexed { index, tab ->
            if (index == searchInsertIndex) {
                RailItem(
                    selected = currentRoute.isSearchRoute(),
                    onClick = { if (!currentRoute.isSearchRoute()) onNavigateSearch() },
                    icon = MiuixIcons.Basic.Search,
                    label = stringResource(R.string.common_search),
                    accent = RailAccent.Search,
                    dark = dark
                )
            }
            val selected = if (tab.route.isSearchRoute()) currentRoute.isSearchRoute()
                else !currentRoute.isSearchRoute() && currentTabRoute == tab.route
            RailItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        if (tab.route.isSearchRoute()) onNavigateSearch() else onNavigate(tab.route)
                    }
                },
                icon = tab.icon,
                label = tab.label,
                accent = railAccentFor(tab.route),
                dark = dark
            )
        }
        if (searchInsertIndex >= tabs.size) {
            RailItem(
                selected = currentRoute.isSearchRoute(),
                onClick = { if (!currentRoute.isSearchRoute()) onNavigateSearch() },
                icon = MiuixIcons.Basic.Search,
                label = stringResource(R.string.common_search),
                accent = RailAccent.Search,
                dark = dark
            )
        }
    }
}

/**
 * 侧边栏页签的专属强调色。
 *
 * 车机侧栏长期驻留，纯灰图标过于单调；每个页签给一个可辨认但不过分刺眼的色相，
 * 日间用偏深的饱和色，夜间换成更亮的同色相，保证两种模式下都清晰可辨。
 */
internal enum class RailAccent {
    Home, Library, Playlists, Search, Settings, Folder, Artist, Album, Other
}

/** 按路由给页签分配强调色。 */
internal fun railAccentFor(route: String): RailAccent {
    val base = route.substringBefore('?')
    return when {
        base == Screen.Home.route -> RailAccent.Home
        base == Screen.Library.route -> RailAccent.Library
        base.startsWith(Screen.Playlists.baseRoute) -> RailAccent.Playlists
        base.startsWith(Screen.LibrarySearch.baseRoute) -> RailAccent.Search
        base.startsWith(Screen.Settings.baseRoute) -> RailAccent.Settings
        base.startsWith(Screen.Folder.baseRoute) -> RailAccent.Folder
        base.startsWith(Screen.Artist.baseRoute) -> RailAccent.Artist
        base.startsWith(Screen.Album.baseRoute) -> RailAccent.Album
        else -> RailAccent.Other
    }
}

/** 日间 / 夜间各自的强调色：鲜明但不刺眼。 */
private fun railAccentColor(accent: RailAccent, dark: Boolean): Color = when (accent) {
    RailAccent.Home -> if (dark) Color(0xFF7FB3FF) else Color(0xFF2F6BE0)
    RailAccent.Library -> if (dark) Color(0xFF5FD7C4) else Color(0xFF0E8C7C)
    RailAccent.Playlists -> if (dark) Color(0xFFC4A6FF) else Color(0xFF7A4FD6)
    RailAccent.Search -> if (dark) Color(0xFFFFB877) else Color(0xFFD97706)
    RailAccent.Settings -> if (dark) Color(0xFFFF9AA6) else Color(0xFFD2445A)
    RailAccent.Folder -> if (dark) Color(0xFFFFD166) else Color(0xFFB8860B)
    RailAccent.Artist -> if (dark) Color(0xFFFFA6D5) else Color(0xFFD13C8B)
    RailAccent.Album -> if (dark) Color(0xFF8FD8FF) else Color(0xFF1C7FB8)
    RailAccent.Other -> if (dark) Color(0xFFC6CBD6) else Color(0xFF5A6272)
}

/**
 * 自绘侧边栏条目。
 *
 * 相比 MIUIX 的 NavigationRailItem：
 * - 不画方形 / 椭圆选中遮罩，改成图标与文字整体着色；
 * - 选中时图标带一层同色光晕，视觉焦点明确；
 * - 未选中时图标与文字走中性灰，彩色只在选中时出现，避免整屏花哨。
 */
@Composable
private fun RailItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    accent: RailAccent,
    dark: Boolean
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val accentColor = railAccentColor(accent, dark)
    val neutralColor = if (dark) Color(0xFF9AA1AE) else Color(0xFF6B7280)
    val iconColor by animateColorAsState(
        targetValue = if (selected) accentColor else neutralColor,
        animationSpec = tween(220),
        label = "RailItemIconColor"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) accentColor else neutralColor,
        animationSpec = tween(220),
        label = "RailItemLabelColor"
    )
    val glow by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(260),
        label = "RailItemGlow"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(160),
        label = "RailItemScale"
    )
    Box(
        modifier = Modifier
            .width(76.dp)
            .padding(vertical = 6.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    // 选中时在图标背后铺一层同色柔光，形成「发光」而非硬遮罩。
                    .drawBehind {
                        if (glow > 0.01f) {
                            val r = size.minDimension * 0.78f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.34f * glow),
                                        accentColor.copy(alpha = 0f),
                                    ),
                                    center = center,
                                    radius = r
                                ),
                            )
                        }
                    },
                    contentAlignment = Alignment.Center,
            ) {
                top.yukonga.miuix.kmp.basic.Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconColor,
                    modifier = Modifier
                        .size(25.dp)
                        .then(
                            Modifier.graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                        )
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            top.yukonga.miuix.kmp.basic.Text(
                text = label,
                fontSize = 12.sp,
                color = labelColor,
                maxLines = 1,
            )
        }
    }
}
