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
