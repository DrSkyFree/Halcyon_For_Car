package com.ella.music.core.adapter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DensityAdapterTest {

    @Test
    fun adapt_fullHd_defaultConfig() {
        val adapter = DensityAdapter()
        val result = adapter.adapt(1920, 1080)
        assertEquals(1.0f, result.densityScale, 0.01f)
        assertEquals(2.0f, result.newDensity, 0.01f)
        assertEquals(960f, result.spec.windowWidthDp, 1f)
    }

    @Test
    fun adapt_disabled_returnsScaleOne() {
        val adapter = DensityAdapter(adaptEnabled = false)
        val result = adapter.adapt(1920, 1080)
        assertEquals(1.0f, result.densityScale, 0.01f)
    }

    @Test
    fun adapt_customBaseDensity() {
        val adapter = DensityAdapter(baseDensity = 2.5f)
        val result = adapter.adapt(1920, 1080)
        // density=2.5 时 rawW=768dp < 960dp → scale=0.8 → newDensity=2.0
        assertEquals(2.0f, result.newDensity, 0.01f)
        assertEquals(0.8f, result.densityScale, 0.01f)
        assertEquals(960f, result.spec.windowWidthDp, 1f)
    }

    @Test
    fun clampFontScale_belowMin() {
        assertEquals(0.85f, DensityAdapter().clampFontScale(0.5f), 0.01f)
    }

    @Test
    fun clampFontScale_aboveMax() {
        assertEquals(1.1f, DensityAdapter().clampFontScale(2.0f), 0.01f)
    }

    @Test
    fun clampFontScale_withinRange() {
        assertEquals(1.0f, DensityAdapter().clampFontScale(1.0f), 0.01f)
        assertEquals(0.95f, DensityAdapter().clampFontScale(0.95f), 0.01f)
    }

    @Test
    fun scaleDp_usesInstanceScale() {
        assertEquals(62.4f, DensityAdapter(uiScaleFactor = 1.2f).scaleDp(52f), 0.5f)
    }

    @Test
    fun clampScaled_withinRange() {
        assertEquals(52f, DensityAdapter().clampScaled(52f, 44f, 64f), 0.1f)
    }

    @Test
    fun clampScaled_belowMin() {
        assertEquals(44f, DensityAdapter().clampScaled(30f, 44f, 64f), 0.1f)
    }

    @Test
    fun clampScaled_aboveMax() {
        assertEquals(64f, DensityAdapter().clampScaled(80f, 44f, 64f), 0.1f)
    }

    @Test
    fun clampScaled_withScaleFactor() {
        // 52 × 1.5 = 78 → clamp(78, 44, 64) = 64
        assertEquals(64f, DensityAdapter(uiScaleFactor = 1.5f).clampScaled(52f, 44f, 64f), 0.1f)
    }
}
