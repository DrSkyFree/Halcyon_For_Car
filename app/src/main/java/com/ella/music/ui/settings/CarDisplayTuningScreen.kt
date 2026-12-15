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
 * - 封面尺寸 0.60 - 1.30
 * - 四边边距 0 - 30%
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

        SmallTitle(text = stringResource(R.string.car_display_cover_group))

        val scales = scaleItems()

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_cover_scale) {
        EllaSpinnerPreference(
            items = scales.map { DropdownItem(text = it.label) },
            selectedIndex = nearestIndex(scales.map { it.percent }, (settings.coverScale * 100).toInt()),
            title = stringResource(R.string.car_display_cover_scale),
            summary = stringResource(R.string.car_display_cover_scale_summary),
            onSelectedIndexChange = { index ->
                scope.launch { store.setCoverScale(scales[index].value) }
            }
        )
        } // search-anchor:end

        SmallTitle(text = stringResource(R.string.car_display_margin_group))

        val margins = marginItems()

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_top) {
        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginTopPercent,
            title = stringResource(R.string.car_display_margin_top),
            summary = stringResource(R.string.car_display_margin_top_summary),
            onSelectedIndexChange = { index -> scope.launch { store.setMarginTop(index) } }
        )
        } // search-anchor:end

        // search-anchor:start
        SettingsSearchAnchor(R.string.car_display_margin_bottom) {
        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginBottomPercent,
            title = stringResource(R.string.car_display_margin_bottom),
            summary = stringResource(R.string.car_display_margin_bottom_summary),
            onSelectedIndexChange = { index -> scope.launch { store.setMarginBottom(index) } }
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
    }
}

/**
 * 「使用设备」单选分组，写在外观设置页内。
 */
@Composable
internal fun CarDeviceProfilePreference(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { DisplaySettingsStore(context) }
    val settings by store.settings.collectAsState(initial = DisplaySettings())

    val profiles = listOf(
        DeviceProfile.CAR_PORTRAIT to R.string.car_device_portrait,
        DeviceProfile.CAR_LANDSCAPE to R.string.car_device_landscape
    )

    // search-anchor:start
    SettingsSearchAnchor(R.string.car_device_title) {
    EllaSpinnerPreference(
        modifier = modifier,
        items = profiles.map { (profile, labelRes) ->
            DropdownItem(
                text = stringResource(labelRes),
                onClick = {
                    scope.launch {
                        store.setDeviceProfile(profile)
                        // 换形态等于换了一套基准尺寸参数：字体大小回到 100%，
                        // 否则 130% 的旧值叠在新形态上会直接把界面撑出屏。
                        SettingsManager.getInstance(context).setAppFontScalePercent(
                            SettingsManager.DEFAULT_APP_FONT_SCALE_PERCENT
                        )
                    }
                }
            )
        },
        selectedIndex = profiles.indexOfFirst { it.first == settings.deviceProfile }.coerceAtLeast(0),
        title = stringResource(R.string.car_device_title),
        summary = stringResource(R.string.car_device_summary),
        onSelectedIndexChange = { index ->
            scope.launch {
                store.setDeviceProfile(profiles[index].first)
                SettingsManager.getInstance(context).setAppFontScalePercent(
                    SettingsManager.DEFAULT_APP_FONT_SCALE_PERCENT
                )
            }
        }
    )
    } // search-anchor:end
}

/** 缩放档位数据。 */
private data class CarScaleItem(val value: Float, val percent: Int, val label: String)

/**
 * 生成封面缩放档位选项，覆盖设置项允许的完整区间。
 */
private fun scaleItems(): List<CarScaleItem> = buildList {
    var percent = (DisplaySettingsStore.MIN_COVER_SCALE * 100).toInt()
    val maxPercent = (DisplaySettingsStore.MAX_COVER_SCALE * 100).toInt()
    while (percent <= maxPercent) {
        val value = percent / 100f
        add(CarScaleItem(value, percent, "$percent%"))
        percent += 5
    }
}

/** 生成边距档位选项（0-30 的整数百分比）。 */
private fun marginItems(): List<DropdownItem> =
    (0..DisplaySettingsStore.MAX_MARGIN_PERCENT).map { percent -> DropdownItem(text = "$percent%") }

/**
 * 找到与当前值最接近的档位索引。
 *
 * 用户可能在旧版本里保存过任意浮点值，这里做一次就近映射，
 * 保证下拉框始终有选中项。
 */
private fun nearestIndex(percents: List<Int>, target: Int): Int {
    if (percents.isEmpty()) return 0
    var best = 0
    var bestDelta = Int.MAX_VALUE
    percents.forEachIndexed { index, percent ->
        val delta = kotlin.math.abs(percent - target)
        if (delta < bestDelta) {
            bestDelta = delta
            best = index
        }
    }
    return best
}
