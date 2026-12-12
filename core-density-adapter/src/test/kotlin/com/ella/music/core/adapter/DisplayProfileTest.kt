package com.ella.music.core.adapter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayProfileTest {

    // ========= 档位判定（按物理像素短边） =========

    @Test
    fun tier_720p() {
        assertEquals(DisplayTier.TIER_720P, DisplayProfile.detect(1280, 720).tier)
    }

    @Test
    fun tier_1080p() {
        assertEquals(DisplayTier.TIER_1080P, DisplayProfile.detect(1920, 1080).tier)
    }

    @Test
    fun tier_1440p() {
        assertEquals(DisplayTier.TIER_1440P, DisplayProfile.detect(2560, 1440).tier)
    }

    @Test
    fun tier_2_8k() {
        assertEquals(DisplayTier.TIER_2_8K, DisplayProfile.detect(2560, 1600).tier)
    }

    @Test
    fun tier_3k() {
        assertEquals(DisplayTier.TIER_3K, DisplayProfile.detect(2880, 1800).tier)
    }

    @Test
    fun tier_4k() {
        assertEquals(DisplayTier.TIER_4K, DisplayProfile.detect(3840, 2160).tier)
    }

    @Test
    fun tier_480p_legacyCarUnit() {
        assertEquals(DisplayTier.TIER_480P, DisplayProfile.detect(800, 480).tier)
    }

    @Test
    fun tier_usesShortSide_regardlessOfOrientation() {
        assertEquals(DisplayTier.TIER_720P, DisplayProfile.detect(720, 1280).tier)
    }

    // ========= 方向 =========

    @Test
    fun landscape_notPortrait() {
        assertFalse(DisplayProfile.detect(1920, 1080).isPortrait)
    }

    @Test
    fun portrait_detected() {
        assertTrue(DisplayProfile.detect(1080, 1920).isPortrait)
    }

    @Test
    fun square_isLandscape() {
        assertFalse(DisplayProfile.detect(1024, 1024).isPortrait)
    }

    // ========= 超宽屏 =========

    @Test
    fun ultrawide_detected() {
        assertTrue(DisplayProfile.detect(1920, 720).isUltrawide)
    }

    @Test
    fun normalScreen_notUltrawide() {
        assertFalse(DisplayProfile.detect(1920, 1080).isUltrawide)
    }

    // ========= 宽高比与摘要 =========

    @Test
    fun aspectRatio_16_9() {
        val profile = DisplayProfile.detect(1920, 1080)
        assertEquals(16f / 9f, profile.aspectRatio, 0.001f)
        assertTrue(profile.label().contains("16:9"))
    }

    @Test
    fun aspectRatio_portrait_9_16() {
        val profile = DisplayProfile.detect(1080, 1920)
        assertTrue(profile.label().contains("9:16"))
        assertTrue(profile.label().contains("竖屏"))
    }

    @Test
    fun label_containsTierAndDirection() {
        val label = DisplayProfile.detect(1280, 720).label()
        assertTrue(label.contains("720P"))
        assertTrue(label.contains("横屏"))
    }

    @Test
    fun zeroInput_doesNotCrash() {
        val profile = DisplayProfile.detect(0, 0)
        assertEquals(DisplayTier.TIER_480P, profile.tier)
        assertTrue(profile.aspectRatio > 0f)
    }
}
