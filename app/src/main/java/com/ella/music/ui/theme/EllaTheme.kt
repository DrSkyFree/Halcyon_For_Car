package com.ella.music.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import com.ella.music.data.SettingsManager
import com.ella.music.ui.display.DisplayCompatibility
import com.ella.music.ui.display.DisplaySettings
import com.ella.music.ui.display.LocalResolutionSpec
import com.ella.music.ui.display.ResolutionAdaptPreset
import com.ella.music.ui.display.collectSafeInsets
import com.ella.music.ui.display.computeResolutionAdapt
import com.ella.music.ui.settings.SYSTEM_FONT_PATH
import com.ella.music.ui.components.loadAndroidTypeface
import com.ella.music.ui.components.ScriptFontPaths
import com.ella.music.ui.player.ensureBundledInterPath
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.defaultTextStyles

const val THEME_FOLLOW_SYSTEM = 0
const val THEME_LIGHT = 1
const val THEME_DARK = 2

@Composable
fun EllaTheme(
    themeMode: Int = THEME_FOLLOW_SYSTEM,
    appFontPath: String? = null,
    appFontWeight: Int? = null,
    systemDarkOverride: Boolean? = null,
    displaySettings: DisplaySettings = DisplaySettings(),
    content: @Composable () -> Unit
) {
    val systemDark = systemDarkOverride ?: isSystemInDarkTheme()
    val colorSchemeMode = when (themeMode) {
        THEME_LIGHT -> ColorSchemeMode.Light
        THEME_DARK -> ColorSchemeMode.Dark
        else -> if (systemDark) ColorSchemeMode.Dark else ColorSchemeMode.Light
    }
    // 车机版裁剪：不再做动态取色（系统壁纸 / 歌曲封面取色），
    // 主题只跟随日夜间模式，主界面与左侧导航栏因此始终一致。
    val controller = remember(colorSchemeMode) {
        ThemeController(colorSchemeMode = colorSchemeMode)
    }
    val context = LocalContext.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val appFontScalePercent by settingsManager.appFontScalePercent.collectAsState(
        initial = SettingsManager.DEFAULT_APP_FONT_SCALE_PERCENT
    )
    val appDisplayScalePercent by settingsManager.appDisplayScalePercent.collectAsState(
        initial = SettingsManager.DEFAULT_APP_DISPLAY_SCALE_PERCENT
    )
    val resolutionAdaptEnabled by settingsManager.resolutionAdaptEnabled.collectAsState(
        initial = SettingsManager.DEFAULT_RESOLUTION_ADAPT_ENABLED
    )
    val resolutionAdaptPresetOrdinal by settingsManager.resolutionAdaptPreset.collectAsState(
        initial = SettingsManager.DEFAULT_RESOLUTION_ADAPT_PRESET
    )
    val baseDensity = LocalDensity.current
    val hostView = LocalView.current
    val displayMetrics = context.resources.displayMetrics
    // 兼容性收敛：界面缩放与分辨率适配叠乘后总量有界，边距参与基准推导，
    // 形态在用户未显式选择预设时决定基准画布。
    val contentPixels = remember(
        displaySettings,
        displayMetrics.widthPixels,
        displayMetrics.heightPixels
    ) {
        DisplayCompatibility.usablePixels(
            settings = displaySettings,
            screenWidthPx = displayMetrics.widthPixels,
            screenHeightPx = displayMetrics.heightPixels
        )
    }
    val effectivePreset = remember(resolutionAdaptPresetOrdinal, displaySettings.deviceProfile) {
        DisplayCompatibility.resolvePreset(
            userPreset = ResolutionAdaptPreset.fromOrdinal(resolutionAdaptPresetOrdinal),
            profile = displaySettings.deviceProfile
        )
    }
    val displayZoom = appDisplayScalePercent / 100f
    // 分辨率智能适配：按窗口物理像素（已扣用户边距）重算基准密度。
    // 界面缩放在这里作为 zoomFactor 一次性参与，叠乘总量由模块收敛，不再二次相乘。
    val adaptResult = remember(
        baseDensity.density,
        baseDensity.fontScale,
        displayZoom,
        resolutionAdaptEnabled,
        effectivePreset,
        contentPixels,
        hostView
    ) {
        computeResolutionAdapt(
            physicalWidthPx = contentPixels.widthPx,
            physicalHeightPx = contentPixels.heightPx,
            systemDensity = baseDensity.density,
            systemFontScale = baseDensity.fontScale,
            zoomFactor = displayZoom,
            adaptEnabled = resolutionAdaptEnabled,
            safeInsets = collectSafeInsets(hostView),
            preset = effectivePreset
        )
    }
    val adjustedDensity = remember(
        adaptResult,
        baseDensity.fontScale,
        appFontScalePercent,
        resolutionAdaptEnabled
    ) {
        Density(
            // 最终密度已在模块内完成「适配 × 界面缩放」的有界叠乘，这里不再二次相乘。
            density = adaptResult.newDensity,
            // 系统字号钳制只在开启智能适配时生效：关闭时保持与旧版完全一致的字号行为。
            // 字号与界面缩放不再无上限叠乘，超出部分按总文本倍率回落。
            fontScale = DisplayCompatibility.resolveFontScale(
                systemFontScale = if (resolutionAdaptEnabled) {
                    adaptResult.clampedFontScale
                } else {
                    baseDensity.fontScale
                },
                fontPercent = appFontScalePercent,
                effectiveZoom = adaptResult.effectiveZoom
            )
        )
    }
    // 模块给出的画布尺寸已按最终密度换算，这里原样下发；
    // 物理尺寸回填整屏像素，设置页「当前屏幕」显示的是这块屏的真实分辨率，
    // 而不是扣掉用户边距后的内容画布。
    val resolutionSpec = remember(adaptResult, displayMetrics) {
        adaptResult.spec.copy(
            physicalWidthPx = displayMetrics.widthPixels,
            physicalHeightPx = displayMetrics.heightPixels
        )
    }
    val appIconStyle by settingsManager.appIconStyle.collectAsState(initial = SettingsManager.APP_ICON_STYLE_DEFAULT)
    val recentsIconFollowsSystemTheme by settingsManager.recentsIconFollowsSystemTheme.collectAsState(
        initial = SettingsManager.DEFAULT_RECENTS_ICON_FOLLOWS_SYSTEM_THEME
    )
    androidx.compose.runtime.LaunchedEffect(context, appIconStyle, recentsIconFollowsSystemTheme) {
        com.ella.music.data.AppIconManager.updateTaskIcon(context, appIconStyle, recentsIconFollowsSystemTheme)
    }
    val legacyFont by settingsManager.lyricFontPath.collectAsState(initial = "")
    val westernFont by settingsManager.globalWesternFontPath.collectAsState(initial = "")
    val cjkFont by settingsManager.globalCjkFontPath.collectAsState(initial = "")
    val storedFontWeight by settingsManager.lyricFontWeight.collectAsState(initial = 700)
    val effectiveFontPath = appFontPath ?: remember(context, legacyFont, westernFont, cjkFont) {
        ScriptFontPaths(
            westernFont.ifBlank { legacyFont.ifBlank { ensureBundledInterPath(context) } },
            cjkFont.ifBlank { SYSTEM_FONT_PATH }
        ).encode()
    }
    val effectiveFontWeight = appFontWeight ?: storedFontWeight
    val customAppFontFamily = remember(effectiveFontPath, effectiveFontWeight) {
        effectiveFontPath.toCustomAppFontFamily(effectiveFontWeight)
    }
    val textStyles = remember(customAppFontFamily) {
        val defaults = defaultTextStyles()
        // 车机版 D-07：不再内置 MiSans Bold（8 MB 字体文件），未指定字体时直接用系统字体。
        val effectiveFontFamily = customAppFontFamily
        if (effectiveFontFamily == null) {
            return@remember defaults
        } else {
            defaults.copy(
                main = defaults.main.copy(fontFamily = effectiveFontFamily),
                paragraph = defaults.paragraph.copy(fontFamily = effectiveFontFamily),
                body1 = defaults.body1.copy(fontFamily = effectiveFontFamily),
                body2 = defaults.body2.copy(fontFamily = effectiveFontFamily),
                button = defaults.button.copy(fontFamily = effectiveFontFamily),
                footnote1 = defaults.footnote1.copy(fontFamily = effectiveFontFamily),
                footnote2 = defaults.footnote2.copy(fontFamily = effectiveFontFamily),
                headline1 = defaults.headline1.copy(fontFamily = effectiveFontFamily),
                headline2 = defaults.headline2.copy(fontFamily = effectiveFontFamily),
                subtitle = defaults.subtitle.copy(fontFamily = effectiveFontFamily),
                title1 = defaults.title1.copy(fontFamily = effectiveFontFamily),
                title2 = defaults.title2.copy(fontFamily = effectiveFontFamily),
                title3 = defaults.title3.copy(fontFamily = effectiveFontFamily),
                title4 = defaults.title4.copy(fontFamily = effectiveFontFamily)
            )
        }
    }

    MiuixTheme(
        controller = controller,
        textStyles = textStyles
    ) {
        CompositionLocalProvider(
            LocalDensity provides adjustedDensity,
            LocalResolutionSpec provides resolutionSpec
        ) {
            content()
        }
    }
}

private fun String.toCustomAppFontFamily(weight: Int): FontFamily? {
    if (isBlank()) return null
    if (this == SYSTEM_FONT_PATH) {
        return runCatching {
            FontFamily(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, weight.coerceIn(100, 900), false))
        }.getOrNull()
    }
    return runCatching {
        FontFamily(loadAndroidTypeface(this, weight.coerceIn(100, 900), italic = false, boldFallback = false))
    }.getOrNull()
}
