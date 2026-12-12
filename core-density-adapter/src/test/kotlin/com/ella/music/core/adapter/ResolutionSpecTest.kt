package com.ella.music.core.adapter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolutionSpecTest {

    @Test
    fun summary_format() {
        val spec = ResolutionSpec.DEFAULT
        assertEquals("1920×1080px × 等效 960×540dp (100%)", spec.summary())
    }

    @Test
    fun summaryWithTier_containsTier() {
        val summary = ResolutionSpec.DEFAULT.summaryWithTier()
        assertTrue(summary.contains("1080P"))
        assertTrue(summary.contains("横屏"))
    }

    @Test
    fun gridColumns_withinBounds() {
        val spec = ResolutionSpec.DEFAULT
        val columns = spec.computeGridColumns(itemW = 120f, gap = 12f, min = 2, max = 6)
        assertTrue(columns in 2..6)
    }

    @Test
    fun gridColumns_clampsToMin() {
        val spec = ResolutionSpec.DEFAULT
        assertEquals(2, spec.computeGridColumns(itemW = 900f, gap = 12f, min = 2, max = 6))
    }

    @Test
    fun gridColumns_clampsToMax() {
        val spec = ResolutionSpec.DEFAULT
        assertEquals(6, spec.computeGridColumns(itemW = 20f, gap = 12f, min = 2, max = 6))
    }
}
