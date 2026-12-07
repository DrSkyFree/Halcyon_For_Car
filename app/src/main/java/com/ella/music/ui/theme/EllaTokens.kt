package com.ella.music.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Pure-data half of the global colour token layer.
 *
 * Everything in here is a plain [Color] constant or a pure function, so the values can be
 * asserted from a plain JVM unit test without a Compose runtime or a themed composition.
 */
object EllaTokensColors {
    /** Dark page canvas. Pinned value — changing it is a visual regression. */
    val canvasDark = Color(0xFF101014)

    /** Light page canvas. Pinned value — changing it is a visual regression. */
    val canvasLight = Color(0xFFF4F4F7)

    /** Alpha of the third text level. */
    const val TEXT_TERTIARY_ALPHA = 0.6f

    /** Alpha of the disabled text level. */
    const val TEXT_DISABLED_ALPHA = 0.38f

    /** Alpha of the divider line. */
    const val DIVIDER_ALPHA = 0.08f

    /** The page canvas for the given scheme brightness. */
    fun canvasFor(isDark: Boolean): Color = if (isDark) canvasDark else canvasLight

    /** Third text level: the [base] hue at [TEXT_TERTIARY_ALPHA]. */
    fun textTertiary(base: Color): Color = base.copy(alpha = TEXT_TERTIARY_ALPHA)

    /** Disabled text level: the [base] hue at [TEXT_DISABLED_ALPHA]. */
    fun textDisabled(base: Color): Color = base.copy(alpha = TEXT_DISABLED_ALPHA)

    /** Divider line: the [base] hue at [DIVIDER_ALPHA]. */
    fun divider(base: Color): Color = base.copy(alpha = DIVIDER_ALPHA)
}

/**
 * Semantic colour tokens shared by every page.
 *
 * [textSecondary] keeps MIUIX's `onSurfaceVariantSummary` verbatim, because the whole app
 * already renders secondary copy with it. [textTertiary] and [textDisabled] reuse the
 * `onSurface` hue (the [textPrimary] colour) with a reduced alpha: `onSurfaceVariantSummary`
 * already carries its own alpha (0.6 in light, 0.5 in dark), so stacking another alpha on
 * top of it would make the lower levels brighter than the level above them.
 */
@Immutable
data class EllaTokens(
    /** Page canvas behind all content. */
    val canvas: Color,
    /** Default surface (cards, list items). */
    val surface: Color,
    /** Elevated surface (raised cards, sheets). */
    val surfaceHigh: Color,
    /** Recessed surface (slots, dividers behind content). */
    val surfaceLow: Color,
    /** Primary text level. */
    val textPrimary: Color,
    /** Secondary text level (summaries, captions). */
    val textSecondary: Color,
    /** Tertiary text level (hints, empty-state icons). */
    val textTertiary: Color,
    /** Disabled text level. */
    val textDisabled: Color,
    /** Hairline separator colour. */
    val divider: Color,
    /** Brand / selection accent. */
    val accent: Color,
    /** Destructive action colour. */
    val error: Color
)

/**
 * The page canvas token for the active scheme.
 *
 * Split out of [ellaTokens] so hot paths (page background, top bar, sheet canvas) can read
 * the canvas without materialising the whole token set.
 */
@Composable
fun ellaCanvasToken(): Color =
    EllaTokensColors.canvasFor(MiuixTheme.colorScheme.background.luminance() < 0.5f)

/**
 * Reads the active Miuix scheme and exposes it as semantic tokens.
 *
 * A plain `@Composable` function rather than a CompositionLocal is used on purpose: the
 * tokens are derived from the scheme on every read, so there is no stale value to keep in
 * sync and no fallback default that would be wrong for one of the two themes.
 */
@Composable
fun ellaTokens(): EllaTokens {
    val scheme = MiuixTheme.colorScheme
    return EllaTokens(
        canvas = EllaTokensColors.canvasFor(scheme.background.luminance() < 0.5f),
        surface = scheme.surfaceContainer,
        surfaceHigh = scheme.surfaceContainerHigh,
        surfaceLow = scheme.surface,
        textPrimary = scheme.onSurface,
        textSecondary = scheme.onSurfaceVariantSummary,
        textTertiary = EllaTokensColors.textTertiary(scheme.onSurface),
        textDisabled = EllaTokensColors.textDisabled(scheme.onSurface),
        divider = EllaTokensColors.divider(scheme.onSurface),
        accent = scheme.primary,
        error = scheme.error
    )
}
