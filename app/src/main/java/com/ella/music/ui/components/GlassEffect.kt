package com.ella.music.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.ella.music.data.BottomBarGlassEffect
import com.ella.music.ui.components.liquid.lens
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.blur

/**
 * Runtime knobs for the refractive bottom-bar surfaces. Defaults intentionally match the
 * existing Halcyon look; settings only opt into stronger/weaker lens and blur treatment.
 */
@Immutable
data class BottomBarLiquidGlassConfig(
    val blurRadiusDp: Float = 6f,
    val refractionHeightDp: Float = 24f,
    val refractionAmountDp: Float = 24f,
    val chromaticAberration: Float = 0f,
)

/** Shared only by the bottom dock subtree; other glass surfaces keep their own defaults. */
val LocalBottomBarCornerRadiusDp = staticCompositionLocalOf { 32f }
val LocalBottomBarLiquidGlassConfig = staticCompositionLocalOf { BottomBarLiquidGlassConfig() }

internal fun BackdropEffectScope.applyBottomBarGlassEffect(
    glassEffect: BottomBarGlassEffect,
    blurRadius: Float,
    liquidBlurRadius: Float,
    disableRefraction: Boolean = false,
    liquidRefractionHeight: Float = liquidBlurRadius,
    liquidRefractionAmount: Float = liquidBlurRadius,
    liquidChromaticAberration: Float = 0f,
) {
    when (glassEffect) {
        BottomBarGlassEffect.Blur -> {
            blur(blurRadius.dp.toPx())
        }

        BottomBarGlassEffect.LiquidGlass -> {
            blur(liquidBlurRadius.coerceAtLeast(0f).dp.toPx())
            if (!disableRefraction) {
                runCatching {
                    val refractionHeight = liquidRefractionHeight.coerceAtLeast(0f).dp.toPx()
                    val refractionAmount = liquidRefractionAmount.coerceAtLeast(0f).dp.toPx()
                    lens(
                        refractionHeight = refractionHeight,
                        refractionAmount = refractionAmount,
                        chromaticAberration = liquidChromaticAberration.coerceIn(0f, 1f),
                    )
                }
            }
        }
    }
}

internal fun bottomBarGlassContainerColor(
    isLight: Boolean,
    glassEffect: BottomBarGlassEffect,
    lightAlpha: Float,
    darkAlpha: Float,
    lightLiquidAlpha: Float = 0.38f,
    darkLiquidAlpha: Float = 0.42f
): Color {
    val alpha = when (glassEffect) {
        BottomBarGlassEffect.Blur -> if (isLight) lightAlpha else darkAlpha
        BottomBarGlassEffect.LiquidGlass -> if (isLight) lightLiquidAlpha else darkLiquidAlpha
    }
    return if (isLight) {
        Color.White.copy(alpha = alpha)
    } else {
        Color(0xFF111114).copy(alpha = alpha)
    }
}

internal fun bottomBarGlassHighlightAlpha(isLight: Boolean, glassEffect: BottomBarGlassEffect): Float =
    when (glassEffect) {
        BottomBarGlassEffect.Blur -> if (isLight) 0.22f else 0.14f
        BottomBarGlassEffect.LiquidGlass -> if (isLight) 0.18f else 0.10f
    }

/**
 * 车机形态 mini 播放器浮条的表面色。
 *
 * 页面画布是浅色 #F4F4F7 / 深色 #101014，浮条必须比画布更「实」一点，
 * 否则浮条与背景几乎融在一起，看起来像透明。
 */
internal fun carMiniPlayerSurfaceColor(isLight: Boolean): Color =
    // 车机：浮条必须与页面画布拉开明显色差，否则看起来像画在页面上而不是浮在上面。
    // 浅色画布 #F4F4F7 -> 浮条用更冷更亮的 #FFFFFF 仍不足以分离，
    // 因此浅色下改用略深的冷白 #EAEDF4（比画布深一档），靠明度差 + 描边 + 双层投影立起来；
    // 深色画布 #101014 -> 浮条用更亮一档的蓝灰 #333B49。
    if (isLight) Color(0xFFEAEDF4) else Color(0xFF333B49)

/** 车机浮条的投影强度：浅底要看得见才立得住，暗底要更实才不会糊进背景。
 *  数值较原实现收敛，配合「单层投影」使用，避免与扁平侧栏割裂。 */
internal fun carMiniPlayerShadowAlpha(isLight: Boolean): Float = if (isLight) 0.18f else 0.46f

/** 车机浮条的描边高光强度。 */
internal fun carMiniPlayerEdgeAlpha(isLight: Boolean): Float = if (isLight) 0.40f else 0.16f

/**
 * 车机浮条四周的柔和光晕强度。
 *
 * 单靠一层投影在车机大屏上「贴」得住但不够立体，加一层更散的光晕
 * 才能让浮条看起来是悬在界面之上，而不是画在界面上。
 */
internal fun carMiniPlayerGlowAlpha(isLight: Boolean): Float = if (isLight) 0.22f else 0.40f

internal fun Color.simpleLuminance(): Float {
    return 0.2126f * red + 0.7152f * green + 0.0722f * blue
}
