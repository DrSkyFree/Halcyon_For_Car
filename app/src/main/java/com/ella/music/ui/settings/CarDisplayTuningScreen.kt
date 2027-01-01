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
 * - 全屏（可分别覆盖状态栏 / Dock 占位）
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
        // 未开启强制全屏时，上下各自动避让 7%（状态栏 / Dock 是固定层）。
        // 这 7% 是下限而不是叠加值，所以可选项也从 7% 起：
        // 否则用户选中 0% 却看到 7%，会以为设置没生效而反复调整。
        val autoAvoid = if (settings.fullscreen) {
            0
        } else {
            DisplayCompatibility.CAR_AUTO_AVOID_PERCENT
        }
        val effectiveTop = DisplayCompatibility.effectiveMarginPercent(settings.marginTopPercent, autoAvoid)
        val effectiveBottom = DisplayCompatibility.effectiveMarginPercent(settings.marginBottomPercent, autoAvoid)
        // 上下两项在非全屏时只提供 7% 起的档位；左右两项不受自动避让影响。
        val verticalMargins = if (autoAvoid > 0) {
            margins.drop(autoAvoid)
        } else {
            margins
        }
        val verticalOffset = if (autoAvoid > 0) autoAvoid else 0

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_top) {
        EllaSpinnerPreference(
            items = verticalMargins,
            selectedIndex = (effectiveTop - verticalOffset).coerceIn(0, verticalMargins.lastIndex),
            title = stringResource(R.string.car_display_margin_top),
            summary = stringResource(R.string.car_display_margin_top_summary),
            onSelectedIndexChange = { index ->
                scope.launch { store.setMarginTop(index + verticalOffset) }
            }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_bottom) {
        EllaSpinnerPreference(
            items = verticalMargins,
            selectedIndex = (effectiveBottom - verticalOffset).coerceIn(0, verticalMargins.lastIndex),
            title = stringResource(R.string.car_display_margin_bottom),
            summary = stringResource(R.string.car_display_margin_bottom_summary),
            onSelectedIndexChange = { index ->
                scope.launch { store.setMarginBottom(index + verticalOffset) }
            }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_left) {
        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginLeftPercent,
            title = stringResource(R.string.car_display_margin_left),
            summary = stringResource(R.string.car_display_margin_left_summary),
            onSelectedIndexChange = { index -> scope.launch { store.setMarginLeft(index) } }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_right) {
        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginRightPercent,
            title = stringResource(R.string.car_display_margin_right),
            summary = stringResource(R.string.car_display_margin_right_summary),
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
            onCheckedChange = { value -> scope.launch { store.setFullscreen(value) } }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_override_status_bar) {
        SwitchPreference(
            title = stringResource(R.string.car_display_override_status_bar),
            summary = stringResource(R.string.car_display_override_status_bar_summary),
            checked = settings.overrideStatusBar,
            onCheckedChange = { value -> scope.launch { store.setOverrideStatusBar(value) } }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_override_nav_bar) {
        SwitchPreference(
            title = stringResource(R.string.car_display_override_nav_bar),
            summary = stringResource(R.string.car_display_override_nav_bar_summary),
            checked = settings.overrideNavigationBar,
            onCheckedChange = { value -> scope.launch { store.setOverrideNavigationBar(value) } }
        )
        } // search-anchor:end
    }
}


/** 边距档位选项（0-30 的整数百分比）：常量，只建一次。 */
private val CAR_DISPLAY_MARGIN_ITEMS: List<DropdownItem> =
    (0..DisplaySettingsStore.MAX_MARGIN_PERCENT).map { percent -> DropdownItem(text = "$percent%") }

