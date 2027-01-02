package com.ella.music.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.ui.components.EllaSpinnerPreference
import top.yukonga.miuix.kmp.basic.BasicComponent
import com.ella.music.ui.display.CarSystemUi
import com.ella.music.ui.display.DisplaySettings
import com.ella.music.ui.display.DisplaySettingsStore
import com.ella.music.ui.display.DeviceProfile
import com.ella.music.ui.display.DisplayCompatibility
import com.ella.music.ui.display.currentResolutionSpec
import com.ella.music.ui.settings.SettingsSearchAnchor
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * 车机「屏幕缩放与边距调整」二级页。
 *
 * 键名与取值范围与 abts_car 保持一致，便于两套实现互面对照：
 * - 界面缩放 80% - 160%
 * - 四边边距 0 - 30%
 * - 强制全屏（真全屏：隐藏系统栏并覆盖车机 Dock，边距全部置灰）
 *
 * 界面缩放自「主题与界面」移入本页：它与封面、边距一样属于「屏幕缩放」，
 * 和「分辨率适配」「使用设备」叠乘后的总量由 [com.ella.music.ui.display.DisplayCompatibility] 收敛，
 * 超限时摘要里回显实际生效值。
 *
 * 字号缩放不在本页：字体大小与字体设置已收敛到「屏幕显示与字体」。
 */
@Composable
internal fun CarDisplayTuningScreen(
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { DisplaySettingsStore(context) }
    val settings by store.settings.collectAsState(initial = DisplaySettings())
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val appDisplayScalePercent by settingsManager.appDisplayScalePercent.collectAsState(
        initial = SettingsManager.DEFAULT_APP_DISPLAY_SCALE_PERCENT
    )
    // 实际生效的界面缩放：与分辨率适配叠乘后总量会被收敛，这里把真实值回显给用户。
    val resolutionSpec = currentResolutionSpec()
    val effectiveZoomPercent = (resolutionSpec.effectiveZoom * 100f).toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        SmallTitle(text = stringResource(R.string.car_display_tuning_title))

        SmallTitle(text = stringResource(R.string.car_display_zoom_group))

        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_app_display_scale) {
        SettingsIntSliderPreference(
            title = stringResource(R.string.settings_app_display_scale),
            summary = stringResource(R.string.settings_app_display_scale_summary),
            value = appDisplayScalePercent,
            valueRange = SettingsManager.APP_DISPLAY_SCALE_MIN_PERCENT..
                SettingsManager.APP_DISPLAY_SCALE_MAX_PERCENT,
            valueText = "$appDisplayScalePercent%",
            steps = SettingsManager.APP_DISPLAY_SCALE_MAX_PERCENT -
                SettingsManager.APP_DISPLAY_SCALE_MIN_PERCENT - 1,
            showKeyPoints = false,
            onValueChange = {
                scope.launch { settingsManager.setAppDisplayScalePercent(it) }
            }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_zoom_effective_title) {
        BasicComponent(
            title = stringResource(R.string.car_display_zoom_effective_title),
            summary = stringResource(
                R.string.car_display_zoom_effective_summary,
                appDisplayScalePercent,
                effectiveZoomPercent
            )
        )
        } // search-anchor:end

        SmallTitle(text = stringResource(R.string.car_display_margin_group))

        // 档位是固定值：每次重组都新建一份会让四个下拉框整表重建。
        val margins = CAR_DISPLAY_MARGIN_ITEMS
        // 边距可调性：强制全屏即为真全屏，四边边距全部置灰；
        // 非全屏时四边都可调（首次安装已按系统栏检测自动预设上下边距）。
        val marginsLocked = settings.fullscreen
        val topMarginEnabled = !marginsLocked
        val bottomMarginEnabled = !marginsLocked
        // 系统栏检测：给出状态栏 / Dock 实测高度与推荐边距百分比。
        // 推荐值与边距实际生效共用 DisplayFrame 下发的同一屏高基准（未缩放密度），
        // 否则设置页自身缩放过密度后算出的推荐值会比实际生效值偏小，按推荐设置仍可能贴到 Dock。
        val providedHeightPx = com.ella.music.ui.display.LocalDisplayMarginHeightPx.current
        val screenHeightPx = if (providedHeightPx > 0) providedHeightPx
        else remember(context) { context.resources.displayMetrics.heightPixels }
        val detectedBars = remember(context, settings.fullscreen) {
            CarSystemUi.detectSystemBars(context)
        }
        val recommendedTop = remember(detectedBars, screenHeightPx) {
            DisplayCompatibility.recommendedMarginPercent(detectedBars.statusBarPx, screenHeightPx)
        }
        val recommendedBottom = remember(detectedBars, screenHeightPx) {
            DisplayCompatibility.recommendedMarginPercent(detectedBars.dockPx, screenHeightPx)
        }
        val probeSummary = when {
            detectedBars.statusBarPx > 0 && detectedBars.dockPx > 0 -> stringResource(
                R.string.car_display_probe_summary_both,
                detectedBars.statusBarPx, recommendedTop,
                detectedBars.dockPx, recommendedBottom
            )
            detectedBars.statusBarPx > 0 -> stringResource(
                R.string.car_display_probe_summary_top_only,
                detectedBars.statusBarPx, recommendedTop
            )
            detectedBars.dockPx > 0 -> stringResource(
                R.string.car_display_probe_summary_bottom_only,
                detectedBars.dockPx, recommendedBottom
            )
            else -> stringResource(R.string.car_display_probe_summary_none)
        }

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_probe_title) {
        BasicComponent(
            title = stringResource(R.string.car_display_probe_title),
            summary = probeSummary
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_top) {
        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginTopPercent.coerceIn(0, margins.lastIndex),
            title = stringResource(R.string.car_display_margin_top),
            summary = stringResource(R.string.car_display_margin_top_summary),
            enabled = topMarginEnabled,
            onSelectedIndexChange = { index ->
                scope.launch { store.setMarginTop(index) }
            }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_bottom) {
        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginBottomPercent.coerceIn(0, margins.lastIndex),
            title = stringResource(R.string.car_display_margin_bottom),
            summary = stringResource(R.string.car_display_margin_bottom_summary),
            enabled = bottomMarginEnabled,
            onSelectedIndexChange = { index ->
                scope.launch { store.setMarginBottom(index) }
            }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_left) {
        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginLeftPercent.coerceIn(0, margins.lastIndex),
            title = stringResource(R.string.car_display_margin_left),
            summary = stringResource(R.string.car_display_margin_left_summary),
            enabled = !marginsLocked,
            onSelectedIndexChange = { index -> scope.launch { store.setMarginLeft(index) } }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_right) {
        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginRightPercent.coerceIn(0, margins.lastIndex),
            title = stringResource(R.string.car_display_margin_right),
            summary = stringResource(R.string.car_display_margin_right_summary),
            enabled = !marginsLocked,
            onSelectedIndexChange = { index -> scope.launch { store.setMarginRight(index) } }
        )
        } // search-anchor:end

        SmallTitle(text = stringResource(R.string.car_display_fullscreen_group))

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_fullscreen) {
        SwitchPreference(
            title = stringResource(R.string.car_display_fullscreen),
            summary = stringResource(R.string.car_display_fullscreen_summary),
            checked = settings.fullscreen,
            onCheckedChange = { value ->
                scope.launch { store.setFullscreen(value) }
            }
        )
        } // search-anchor:end
    }
}


/** 边距档位选项（0-30 的整数百分比）：常量，只建一次。 */
private val CAR_DISPLAY_MARGIN_ITEMS: List<DropdownItem> =
    (0..DisplaySettingsStore.MAX_MARGIN_PERCENT).map { percent -> DropdownItem(text = "$percent%") }

