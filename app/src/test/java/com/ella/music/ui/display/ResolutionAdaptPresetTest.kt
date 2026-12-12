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
        assertEquals(2, ResolutionAdaptPreset.CAR_PORTRAIT.ordinal)
        assertEquals(3, ResolutionAdaptPreset.CAR_HIGH_DENSITY.ordinal)
    }

    @Test
    fun unknownOrdinalFallsBackToDefault() {
        assertEquals(ResolutionAdaptPreset.DEFAULT, ResolutionAdaptPreset.fromOrdinal(-1))
        assertEquals(ResolutionAdaptPreset.DEFAULT, ResolutionAdaptPreset.fromOrdinal(999))
    }
}
