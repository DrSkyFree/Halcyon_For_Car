package com.ella.music.ui.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「使用设备 / 屏幕缩放与边距调整 / 分辨率适配」三项的兼容性收敛策略。
 */
class DisplayCompatibilityTest {

    @Test
    fun presetFollowsDeviceProfileWhenUserDidNotChoose() {
        // 0.2.48：车机横屏默认映射到真实车机预设（物理安全带）。
        assertEquals(
            ResolutionAdaptPreset.CAR_REAL,
            DisplayCompatibility.resolvePreset(
                ResolutionAdaptPreset.DEFAULT,
                DeviceProfile.CAR_LANDSCAPE
            )
        )
    }

    @Test
    fun legacyPortraitPresetValueResolvesToCarReal() {
        // 旧备份持久化值 2（已裁剪的车机竖屏）由 fromOrdinal 还原为 CAR_REAL。
        assertEquals(
            ResolutionAdaptPreset.CAR_REAL,
            DisplayCompatibility.resolvePreset(
                ResolutionAdaptPreset.fromOrdinal(2),
                DeviceProfile.CAR_LANDSCAPE
            )
        )
    }

    @Test
    fun explicitPresetWinsOverDeviceProfile() {
        assertEquals(
            ResolutionAdaptPreset.CAR_HIGH_DENSITY,
            DisplayCompatibility.resolvePreset(
                ResolutionAdaptPreset.CAR_HIGH_DENSITY,
                DeviceProfile.CAR_LANDSCAPE
            )
        )
    }

    @Test
    fun marginsReduceUsableCanvas() {
        val settings = DisplaySettings(
            marginLeftPercent = 10,
            marginRightPercent = 10,
            marginTopPercent = 10,
            marginBottomPercent = 10
        )
        val pixels = DisplayCompatibility.usablePixels(settings, 1920, 1080)
        assertEquals(1536, pixels.widthPx)
        assertEquals(864, pixels.heightPx)
    }

    @Test
    fun fullscreenKeepsWholeCanvas() {
        val settings = DisplaySettings(marginLeftPercent = 20, fullscreen = true)
        val pixels = DisplayCompatibility.usablePixels(settings, 1920, 1080)
        assertEquals(1920, pixels.widthPx)
        assertEquals(1080, pixels.heightPx)
    }

    @Test
    fun zeroVerticalMarginIsAppliedAsZero() {
        // 0.2.84：上下边距与左右一致，选 0% 就真实生效 0%，不再被抬到 7% 下限。
        val settings = DisplaySettings(
            marginTopPercent = 0,
            marginBottomPercent = 0,
            marginLeftPercent = 0,
            marginRightPercent = 0
        )
        val pixels = DisplayCompatibility.usablePixels(settings, 1920, 1080)
        assertEquals(1920, pixels.widthPx)
        assertEquals(1080, pixels.heightPx)
    }

    @Test
    fun recommendedMarginPercentRoundsUpToCoverDetectedBar() {
        // 1080p 屏上 70px 状态栏 = 6.48% → 至少 7% 才能完全盖住检测到的高度。
        assertEquals(7, DisplayCompatibility.recommendedMarginPercent(70, 1080))
        // 整除时不多进一档。
        assertEquals(7, DisplayCompatibility.recommendedMarginPercent(70, 1000))
        // 990px 高的车机屏上 100px Dock = 10.1% → 11%。
        assertEquals(11, DisplayCompatibility.recommendedMarginPercent(100, 990))
        // 超过上限按 30% 截断；未检测到（0）时没有推荐值。
        assertEquals(30, DisplayCompatibility.recommendedMarginPercent(400, 1080))
        assertEquals(0, DisplayCompatibility.recommendedMarginPercent(0, 1080))
        assertEquals(0, DisplayCompatibility.recommendedMarginPercent(70, 0))
    }

    @Test
    fun carPresetReservesStatusBarAndDockEqually() {
        val preset = DisplaySettingsStore.presetFor(DeviceProfile.CAR_LANDSCAPE)
        assertEquals(
            DisplayCompatibility.CAR_PRESET_VERTICAL_MARGIN_PERCENT,
            preset.marginTopPercent
        )
        assertEquals(
            DisplayCompatibility.CAR_PRESET_VERTICAL_MARGIN_PERCENT,
            preset.marginBottomPercent
        )
    }

    @Test
    fun usableCanvasFollowsUserMargins() {
        // 分辨率适配推导可用画布时与真实留白同源：用户设多少就是多少。
        val settings = DisplaySettings(
            marginTopPercent = 0,
            marginBottomPercent = 0,
            marginLeftPercent = 0,
            marginRightPercent = 0
        )
        val pixels = DisplayCompatibility.usablePixels(settings, 1920, 990)
        assertEquals(990, pixels.heightPx)
        assertEquals(1920, pixels.widthPx)
    }

    @Test
    fun fontScaleAloneIsNeverReduced() {
        assertEquals(1.75f, DisplayCompatibility.resolveFontScale(1f, 175, 1f), 0.001f)
        assertEquals(1.0f, DisplayCompatibility.resolveFontScale(1f, 100, 1f), 0.001f)
        assertEquals(0.75f, DisplayCompatibility.resolveFontScale(1f, 75, 1f), 0.001f)
    }

    @Test
    fun fontScaleAndZoomNeverStackBeyondCap() {
        val scale = DisplayCompatibility.resolveFontScale(1f, 175, 1.6f)
        assertTrue(scale * 1.6f <= DisplayCompatibility.TEXT_SCALE_CAP + 0.001f)
        assertTrue(scale < 1.75f)
    }
}
