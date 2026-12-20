package com.ella.music.ui.display

import com.ella.music.data.SettingsManager
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 分辨率适配预设的持久化契约：
 * ordinal 即持久化值，任何重排都会让老用户的车机落到错误的预设上。
 */
class ResolutionAdaptPresetTest {

    @Test
    fun persistedPresetRangeMatchesPresetEnum() {
        assertEquals(
            SettingsManager.RESOLUTION_ADAPT_PRESET_COUNT,
            ResolutionAdaptPreset.entries.size
        )
    }

    @Test
    fun presetOrdinalsAreStable() {
        assertEquals(0, ResolutionAdaptPreset.DEFAULT.ordinal)
        assertEquals(1, ResolutionAdaptPreset.CAR_LANDSCAPE.ordinal)
        // 0.2.48：ordinal 2 由已裁剪的 CAR_PORTRAIT 改为 CAR_REAL（物理安全带），
        // 持久化值不变——旧备份里的 2 直接升级为真实车机预设。
        assertEquals(2, ResolutionAdaptPreset.CAR_REAL.ordinal)
        assertEquals(3, ResolutionAdaptPreset.CAR_HIGH_DENSITY.ordinal)
    }

    @Test
    fun unknownOrdinalFallsBackToDefault() {
        assertEquals(ResolutionAdaptPreset.DEFAULT, ResolutionAdaptPreset.fromOrdinal(-1))
        assertEquals(ResolutionAdaptPreset.DEFAULT, ResolutionAdaptPreset.fromOrdinal(999))
    }
}
