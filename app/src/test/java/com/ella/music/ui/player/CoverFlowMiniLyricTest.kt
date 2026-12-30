package com.ella.music.ui.player

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 封面墙 mini 歌词与动态配色的单测。
 *
 * 封面墙模式下倒影被移除，原位置改放单行 mini 歌词；
 * 歌词颜色必须按背景亮度动态选，否则浅色封面上白字会看不见。
 */
class CoverFlowMiniLyricTest {

    private fun luminance(color: Color): Float =
        0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue

    @Test
    fun darkBackground_getsLightText() {
        val dark = Color(0xFF241012)
        val text = readableLyricColor(dark)
        assertTrue("深背景应配浅色字，实际: $text", luminance(text) > 0.6f)
    }

    @Test
    fun lightBackground_getsDarkText() {
        val light = Color(0xFFF2EDE4)
        val text = readableLyricColor(light)
        assertTrue("浅背景应配深色字，实际: $text", luminance(text) < 0.4f)
    }

    @Test
    fun textAlwaysContrastsWithBackground() {
        // 逐档检查：文字与背景的亮度差必须够大，任何背景都不该糊成一片。
        val backgrounds = listOf(
            Color(0xFF000000), Color(0xFF3A2020), Color(0xFF7F5A48),
            Color(0xFFB9A99A), Color(0xFFE8E2D8), Color(0xFFFFFFFF),
            Color(0xFF1F4E79), Color(0xFF2E7D32)
        )
        backgrounds.forEach { background ->
            val text = readableLyricColor(background)
            val diff = kotlin.math.abs(luminance(text) - luminance(background))
            assertTrue(
                "背景 $background 的文字对比度不足: $text (差 $diff)",
                diff > 0.35f
            )
        }
    }

    @Test
    fun resultIsDeterministic() {
        val bg = Color(0xFF445566)
        assertEquals(readableLyricColor(bg), readableLyricColor(bg))
    }
}
