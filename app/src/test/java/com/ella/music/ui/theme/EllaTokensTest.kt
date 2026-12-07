package com.ella.music.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guard tests for the global colour token layer.
 *
 * The canvas values are pinned: the page canvas used to be a literal inside
 * `ellaPageCanvasColor()`, and moving it into the token layer must not change a single pixel.
 */
class EllaTokensTest {

    private fun moduleFile(relative: String): File {
        // Gradle runs unit tests with the module dir as the working dir; fall back to repo-root.
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("Cannot locate $relative from ${File(".").absolutePath}")
    }

    @Test
    fun pageCanvasIsPinnedToTheLegacyLightAndDarkValues() {
        assertEquals(Color(0xFFF4F4F7), EllaTokensColors.canvasLight)
        assertEquals(Color(0xFF101014), EllaTokensColors.canvasDark)

        assertEquals(Color(0xFFF4F4F7), EllaTokensColors.canvasFor(isDark = false))
        assertEquals(Color(0xFF101014), EllaTokensColors.canvasFor(isDark = true))
    }

    @Test
    fun theCanvasLiteralNowLivesInExactlyOnePlace() {
        // Zero visual regression: the canvas colour may only be spelled out in the token file.
        val tokens = moduleFile("src/main/java/com/ella/music/ui/theme/EllaTokens.kt").readText()
        assertTrue(tokens.contains("Color(0xFF101014)"))
        assertTrue(tokens.contains("Color(0xFFF4F4F7)"))

        val pageBackground = moduleFile("src/main/java/com/ella/music/ui/components/EllaPageBackground.kt").readText()
        assertTrue(
            "the page canvas literal must not be duplicated outside the token layer",
            !pageBackground.contains("0xFF101014") && !pageBackground.contains("0xFFF4F4F7")
        )
    }

    @Test
    fun dividerKeepsTheOnSurfaceHueAtEightPercent() {
        val onSurface = Color(0xFFF2F2F2)
        val divider = EllaTokensColors.divider(onSurface)

        // Compose 的 sRGB 颜色把 alpha 量化成 8 位，0.08 实际存成 20/255，容差取 1/255。
        assertEquals(0.08f, divider.alpha, 0.002f)
        assertEquals(onSurface.red, divider.red, 0.0001f)
        assertEquals(onSurface.green, divider.green, 0.0001f)
        assertEquals(onSurface.blue, divider.blue, 0.0001f)
    }

    @Test
    fun theFourTextLevelsStayOrderedInBothThemes() {
        // MIUIX ships `onSurfaceVariantSummary` with its own alpha: 0.6 in light, ~0.5 in dark.
        val schemes = listOf(
            "light" to (Color(0xFF000000) to Color(0x99000000)),
            "dark" to (Color(0xFFF2F2F2) to Color(0x80FFFFFF))
        )

        schemes.forEach { (name, colors) ->
            val (onSurface, summary) = colors
            val primary = onSurface
            val tertiary = EllaTokensColors.textTertiary(onSurface)
            val disabled = EllaTokensColors.textDisabled(onSurface)

            assertEquals("$name: primary is fully opaque", 1f, primary.alpha, 0.0001f)
            assertEquals("$name: tertiary alpha", 0.6f, tertiary.alpha, 0.002f)
            assertEquals("$name: disabled alpha", 0.38f, disabled.alpha, 0.002f)

            assertTrue("$name: primary must be the strongest level", primary.alpha > tertiary.alpha)
            assertTrue("$name: tertiary must be stronger than disabled", tertiary.alpha > disabled.alpha)
            assertTrue("$name: secondary must not be stronger than primary", summary.alpha <= primary.alpha)
            assertTrue("$name: secondary must not be weaker than disabled", summary.alpha >= disabled.alpha)

            // The lower levels only drop the alpha, the hue stays the onSurface one.
            assertEquals("$name: tertiary hue", onSurface.red, tertiary.red, 0.0001f)
            assertEquals("$name: disabled hue", onSurface.blue, disabled.blue, 0.0001f)
        }
    }
}
