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
    fun carAutoAvoidKeepsSevenPercentForStatusBarAndDock() {
        // 车机 ROM 把状态栏与底部 Dock 做成固定层：未开启强制全屏时，
        // 上下各自动避让 7%，用户把边距调到 0 也不能突破这个下限。
        val auto = DisplayCompatibility.CAR_AUTO_AVOID_PERCENT
        assertEquals(7, auto)
        assertEquals(7, DisplayCompatibility.effectiveMarginPercent(0, auto))
        assertEquals(7, DisplayCompatibility.effectiveMarginPercent(7, auto))
        // 用户想留更多空白时按用户设置走。
        assertEquals(15, DisplayCompatibility.effectiveMarginPercent(15, auto))
        // 全屏时不自动避让（内容就是要铺满整屏）。
        assertEquals(0, DisplayCompatibility.effectiveMarginPercent(0, 0))
    }

    @Test
    fun carPresetReservesStatusBarAndDockEqually() {
        val preset = DisplaySettingsStore.presetFor(DeviceProfile.CAR_LANDSCAPE)
        assertEquals(
            DisplayCompatibility.CAR_AUTO_AVOID_PERCENT,
            preset.marginTopPercent
        )
        assertEquals(
            DisplayCompatibility.CAR_AUTO_AVOID_PERCENT,
            preset.marginBottomPercent
        )
    }

    @Test
    fun usableCanvasMatchesTheAutoAvoidActuallyApplied() {
        // 分辨率适配推导可用画布时，必须与真正生效的边距一致：
        // 用户把上下都设成 0，未开强制全屏时实际留 7%+7%，
        // 画布按 0 算就会比真实画布大 14%，密度推错。
        val settings = DisplaySettings(
            marginTopPercent = 0,
            marginBottomPercent = 0,
            marginLeftPercent = 0,
            marginRightPercent = 0
        )
        val pixels = DisplayCompatibility.usablePixels(settings, 1920, 990)
        val auto = DisplayCompatibility.CAR_AUTO_AVOID_PERCENT
        val expectedHeight = (990 * (100 - auto - auto) / 100f).toInt()
        assertEquals(expectedHeight, pixels.heightPx)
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
