package com.ella.music.ui.display

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 车机设备形态。
 *
 * 本应用已收敛为**纯横屏车机**：12–16 寸中控横屏是唯一目标形态，
 * 竖屏专属的布局、参数与设置项全部移除，因此这里只剩一档。
 * 保留枚举而不是换成常量，是为了让设置页与参数表继续以「形态」为查询键，
 * 将来若要支持竖屏只需加回一个成员。
 */
enum class DeviceProfile {
    /** 车机横屏：宽屏侧栏布局，左主视觉 38% + 右列表 62%。 */
    CAR_LANDSCAPE;

    companion object {
        /** 持久化键使用的字符串标识；历史值（含旧竖屏）一律归一到横屏。 */
        fun fromKey(key: String?): DeviceProfile = CAR_LANDSCAPE
    }

    /** 持久化用的稳定字符串标识。 */
    val key: String
        get() = name.lowercase()

    /** 是否属于车机形态（手机形态已裁剪，恒为 true）。 */
    val isCar: Boolean
        get() = true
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

    /** 车机横屏基准参数。 */
    val CAR_LANDSCAPE = DeviceProfileMetrics(
        topBarHeight = 72,
        topBarTitle = 28,
        listPrimaryText = 26,
        listSecondaryText = 22,
        labelText = 20,
        listRowHeight = 88,
        primaryControl = 104,
        secondaryControl = 72,
        iconButton = 64,
        playerCover = 520,
        controlSpacing = 24,
        screenPadding = 24,
        albumGridColumns = 5
    )

    /** 查询指定形态的基准参数。 */
    fun of(profile: DeviceProfile): DeviceProfileMetrics = CAR_LANDSCAPE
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
 * 返回车机触控尺寸（手机形态已裁剪，phoneSize 参数仅为兼容既有调用点保留，恒不生效）。
 */
@Composable
internal fun touchTargetSize(phoneSize: Dp, carSize: Dp = CarTouchTargets.Minimum): Dp =
    if (LocalDisplaySettings.current.isCar) carSize else phoneSize

/**
 * 返回车机字号（sp）。手机形态已裁剪，phoneSp 参数仅为兼容既有调用点保留，恒不生效。
 */
@Composable
internal fun touchTargetTextSize(phoneSp: Int, carSp: Int): Int =
    if (LocalDisplaySettings.current.isCar) carSp else phoneSp
