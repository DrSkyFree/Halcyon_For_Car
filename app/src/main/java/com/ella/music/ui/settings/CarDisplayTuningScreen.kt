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
import com.ella.music.ui.components.EllaSpinnerPreference
import com.ella.music.ui.display.DisplaySettings
import com.ella.music.ui.display.DisplaySettingsStore
import com.ella.music.ui.display.DeviceProfile
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * 车机「屏幕缩放与边距调整」二级页。
 *
 * 键名与取值范围与 abts_car 保持一致，便于两套实现互相对照：
 * - 界面缩放 0.70 - 1.40
 * - 字号缩放 0.80 - 2.00
 * - 封面尺寸 0.60 - 1.30
 * - 四边边距 0 - 30%
 */
@Composable
internal fun CarDisplayTuningScreen(
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { DisplaySettingsStore(context) }
    val settings by store.settings.collectAsState(initial = DisplaySettings())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        SmallTitle(text = stringResource(R.string.car_display_tuning_title))

        val scales = scaleItems()

        EllaSpinnerPreference(
            items = scales.map { DropdownItem(text = it.label) },
            selectedIndex = nearestIndex(scales.map { it.percent }, (settings.scale * 100).toInt()),
            title = stringResource(R.string.car_display_scale),
            summary = stringResource(R.string.car_display_scale_summary),
            onSelectedIndexChange = { index ->
                scope.launch { store.setScale(scales[index].value) }
            }
        )

        EllaSpinnerPreference(
            items = scales.map { DropdownItem(text = it.label) },
            selectedIndex = nearestIndex(scales.map { it.percent }, (settings.textScale * 100).toInt()),
            title = stringResource(R.string.car_display_text_scale),
            summary = stringResource(R.string.car_display_text_scale_summary),
            onSelectedIndexChange = { index ->
                scope.launch { store.setTextScale(scales[index].value) }
            }
        )

        EllaSpinnerPreference(
            items = scales.map { DropdownItem(text = it.label) },
            selectedIndex = nearestIndex(scales.map { it.percent }, (settings.coverScale * 100).toInt()),
            title = stringResource(R.string.car_display_cover_scale),
            summary = stringResource(R.string.car_display_cover_scale_summary),
            onSelectedIndexChange = { index ->
                scope.launch { store.setCoverScale(scales[index].value) }
            }
        )

        SmallTitle(text = stringResource(R.string.car_display_margin_group))

        val margins = marginItems()

        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginTopPercent,
            title = stringResource(R.string.car_display_margin_top),
            summary = stringResource(R.string.car_display_margin_top_summary),
            onSelectedIndexChange = { index -> scope.launch { store.setMarginTop(index) } }
        )

        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginBottomPercent,
            title = stringResource(R.string.car_display_margin_bottom),
            summary = stringResource(R.string.car_display_margin_bottom_summary),
            onSelectedIndexChange = { index -> scope.launch { store.setMarginBottom(index) } }
        )

        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginLeftPercent,
            title = stringResource(R.string.car_display_margin_left),
            summary = stringResource(R.string.car_display_margin_left_summary),
            onSelectedIndexChange = { index -> scope.launch { store.setMarginLeft(index) } }
        )

        EllaSpinnerPreference(
            items = margins,
            selectedIndex = settings.marginRightPercent,
            title = stringResource(R.string.car_display_margin_right),
            summary = stringResource(R.string.car_display_margin_right_summary),
            onSelectedIndexChange = { index -> scope.launch { store.setMarginRight(index) } }
        )

        SmallTitle(text = stringResource(R.string.car_display_fullscreen_group))

        SwitchPreference(
            title = stringResource(R.string.car_display_fullscreen),
            summary = stringResource(R.string.car_display_fullscreen_summary),
            checked = settings.fullscreen,
            onCheckedChange = { value -> scope.launch { store.setFullscreen(value) } }
        )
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
        DeviceProfile.PHONE to R.string.car_device_phone,
        DeviceProfile.CAR_PORTRAIT to R.string.car_device_portrait,
        DeviceProfile.CAR_LANDSCAPE to R.string.car_device_landscape
    )

    EllaSpinnerPreference(
        modifier = modifier,
        items = profiles.map { (profile, labelRes) ->
            DropdownItem(
                text = stringResource(labelRes),
                onClick = { scope.launch { store.setDeviceProfile(profile) } }
            )
        },
        selectedIndex = profiles.indexOfFirst { it.first == settings.deviceProfile }.coerceAtLeast(0),
        title = stringResource(R.string.car_device_title),
        summary = stringResource(R.string.car_device_summary),
        onSelectedIndexChange = { index ->
            scope.launch { store.setDeviceProfile(profiles[index].first) }
        }
    )
}

/** 缩放档位数据。 */
private data class CarScaleItem(val value: Float, val percent: Int, val label: String)

/**
 * 生成缩放档位选项，覆盖设置项允许的完整区间。
 */
private fun scaleItems(): List<CarScaleItem> = buildList {
    var percent = (DisplaySettingsStore.MIN_SCALE * 100).toInt()
    val maxPercent = (DisplaySettingsStore.MAX_SCALE * 100).toInt()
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
