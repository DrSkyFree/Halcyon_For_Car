package com.ella.music.ui.display

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 车机 / 手机 / 平板的设备形态枚举。
 *
 * 形态只决定「基准尺寸参数」，用户还可以叠加独立的缩放倍率，
 * 因此形态本身不存储任何用户偏好，只作为参数表的查询键。
 */
enum class DeviceProfile {
    /** 手机或平板：单栏 + 底部导航，保持上游默认观感。 */
    PHONE,

    /** 车机竖屏：大屏手机布局，全宽列表 + 底部大按钮导航。 */
    CAR_PORTRAIT,

    /** 车机横屏：宽屏侧栏布局，左主视觉 38% + 右列表 62%。 */
    CAR_LANDSCAPE;

    companion object {
        /** 持久化键使用的字符串标识，顺序稳定，禁止重排。 */
        fun fromKey(key: String?): DeviceProfile = when (key) {
            CAR_PORTRAIT.key -> CAR_PORTRAIT
            CAR_LANDSCAPE.key -> CAR_LANDSCAPE
            else -> PHONE
        }
    }

    /** 持久化用的稳定字符串标识。 */
    val key: String
        get() = name.lowercase()

    /** 是否属于车机形态（车机形态下隐藏纯手机专属交互）。 */
    val isCar: Boolean
        get() = this != PHONE
}

/**
 * 单一形态下的全部基准尺寸参数（单位 dp）。
 *
 * 取值依据《Halcyon 车机版可行性研究报告》§3.2 形态参数表，
 * 与 Android Automotive 规范（触控 64dp / 间距 24dp / 最小字号 24sp）对齐。
 */
data class DeviceProfileMetrics(
    val topBarHeight: Int,
    val topBarTitle: Int,
    val listPrimaryText: Int,
    val listSecondaryText: Int,
    val labelText: Int,
    val listRowHeight: Int,
    val primaryControl: Int,
    val secondaryControl: Int,
    val iconButton: Int,
    val playerCover: Int,
    val controlSpacing: Int,
    val screenPadding: Int,
    val albumGridColumns: Int
)

/**
 * 形态参数表查询入口。
 *
 * 顶层对象保持无状态，便于在 Composable 中直接引用。
 */
object DeviceProfileTable {

    /** 手机 / 平板基准参数，与上游 Halcyon 现状一致。 */
    val PHONE = DeviceProfileMetrics(
        topBarHeight = 56,
        topBarTitle = 22,
        listPrimaryText = 21,
        listSecondaryText = 17,
        labelText = 16,
        listRowHeight = 74,
        primaryControl = 86,
        secondaryControl = 62,
        iconButton = 56,
        playerCover = 430,
        controlSpacing = 14,
        screenPadding = 16,
        albumGridColumns = 3
    )

    /** 车机竖屏基准参数。 */
    val CAR_PORTRAIT = DeviceProfileMetrics(
        topBarHeight = 72,
        topBarTitle = 28,
        listPrimaryText = 26,
        listSecondaryText = 22,
        labelText = 20,
        listRowHeight = 84,
        primaryControl = 96,
        secondaryControl = 72,
        iconButton = 64,
        playerCover = 480,
        controlSpacing = 24,
        screenPadding = 24,
        albumGridColumns = 4
    )

    /** 车机横屏基准参数。 */
    val CAR_LANDSCAPE = DeviceProfileMetrics(
        topBarHeight = 72,
        topBarTitle = 28,
        listPrimaryText = 26,
        listSecondaryText = 22,
        labelText = 20,
        listRowHeight = 84,
        primaryControl = 104,
        secondaryControl = 72,
        iconButton = 64,
        playerCover = 520,
        controlSpacing = 24,
        screenPadding = 24,
        albumGridColumns = 5
    )

    /** 查询指定形态的基准参数。 */
    fun of(profile: DeviceProfile): DeviceProfileMetrics = when (profile) {
        DeviceProfile.PHONE -> PHONE
        DeviceProfile.CAR_PORTRAIT -> CAR_PORTRAIT
        DeviceProfile.CAR_LANDSCAPE -> CAR_LANDSCAPE
    }
}

/**
 * 车机形态下的触控尺寸基线。
 *
 * 驾驶中无法像手机那样依赖精确点按：Android Automotive 指南要求触控目标
 * 不小于 48dp，驾驶中需要反复使用的主控件建议更大。
 * 这些取值只作用于车机形态，手机形态沿用上游的小尺寸，
 * 因此每个控件都要通过 [touchTargetSize] 按当前形态取值。
 */
object CarTouchTargets {
    /** 次要控件的最小命中区域。 */
    val Minimum: Dp = 48.dp

    /** 驾驶中频繁操作的主控件命中区域。 */
    val Primary: Dp = 56.dp

    /** 相邻控件之间的最小间距。 */
    val Spacing: Dp = 12.dp

    /** 配套 [Minimum] 的图标尺寸。 */
    val IconMedium: Dp = 24.dp

    /** 配套 [Primary] 的图标尺寸。 */
    val IconLarge: Dp = 28.dp
}

/**
 * 按当前设备形态返回触控尺寸。
 *
 * 车机形态取 [carSize]（默认 [CarTouchTargets.Minimum]），手机形态取 [phoneSize]。
 */
@Composable
internal fun touchTargetSize(phoneSize: Dp, carSize: Dp = CarTouchTargets.Minimum): Dp =
    if (LocalDisplaySettings.current.isCar) carSize else phoneSize

/**
 * 按当前设备形态返回字号（sp）。
 *
 * 车机形态下控件变大，配套的图标字号也要跟着放大，
 * 否则会出现「大按钮里放小图标」的失衡。
 */
@Composable
internal fun touchTargetTextSize(phoneSp: Int, carSp: Int): Int =
    if (LocalDisplaySettings.current.isCar) carSp else phoneSp
