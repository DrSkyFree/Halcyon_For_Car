package com.ella.music.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ella.music.data.BottomBarGlassEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Finger-following spotlight for liquid-glass surfaces: the moment a finger lands, a soft
 * highlight springs up under the touch point and trails the drag; it fades on release.
 * The gesture pipe only observes pointers — it never consumes them, so press/drag handling
 * (click, morph, horizontal swipe) keeps working untouched.
 */
private class TouchHighlight(private val scope: CoroutineScope) {
    private val progressAnim = Animatable(0f)
    private val positionAnim = Animatable(Offset.Zero, Offset.VectorConverter)
    val progress get() = progressAnim.value
    val position get() = positionAnim.value

    fun press(at: Offset) {
        scope.launch { positionAnim.snapTo(at) }
        scope.launch {
            progressAnim.animateTo(1f, tween(durationMillis = 200))
        }
    }

    fun moveTo(at: Offset) {
        scope.launch {
            positionAnim.animateTo(at, tween(durationMillis = 200))
        }
    }

    fun release() {
        scope.launch {
            progressAnim.animateTo(0f, tween(durationMillis = 200))
        }
    }
}

private fun Modifier.touchHighlight(highlight: TouchHighlight): Modifier =
    pointerInput(highlight) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            highlight.press(down.position)
            var tracking = true
            while (tracking) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { change ->
                    if (change.id == down.id && change.pressed) {
                        highlight.moveTo(change.position)
                    }
                }
                if (event.changes.none { it.pressed }) tracking = false
            }
            highlight.release()
        }
    }.drawWithContent {
        drawContent()
        val progress = highlight.progress
        if (progress > 0.01f) {
            drawRect(Color.White.copy(alpha = 0.07f * progress), blendMode = BlendMode.Plus)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f * progress),
                        Color.Transparent
                    ),
                    center = highlight.position,
                    radius = size.minDimension.coerceAtLeast(1f) * 1.2f
                ),
                blendMode = BlendMode.Plus
            )
        }
    }

@Composable
fun GlassPill(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape? = null,
    cornerRadiusDp: Float? = null,
    /** 圆角上限：默认 32f（底栏）；车机 mini 浮条需要更大圆角时单独放宽。 */
    maxCornerRadiusDp: Float = 32f,
    blurRadius: Float = 34f,
    glassEffect: BottomBarGlassEffect = BottomBarGlassEffect.Blur,
    disableRefraction: Boolean = false,
    liquidGlassConfig: BottomBarLiquidGlassConfig? = null,
    touchHighlight: Boolean = false,
    containerColor: Color? = null,
    // 车机 mini 面板材质：上亮下暗的垂直渐变 + 顶棱高光 + 底缘暗边，
    // 让浮条呈现实体的「上盖」质感而不是一块死白。null 表示仍用纯色面板。
    panelTopColor: Color? = null,
    panelBottomColor: Color? = null,
    panelTopHighlight: Color? = null,
    panelBottomEdge: Color? = null,
    // 车机 mini：强制画一层不透明实色底，避免 Android 9 无 RenderEffect 时毛玻璃路径失效导致透明。
    opaqueSurface: Boolean = false,
    // 阴影与描边强度：手机形态保持原值，车机形态由调用方加强，
    // 否则浮条在浅色页面上几乎看不出投影，视觉上接近透明。
    shadowRadius: Dp = 10.dp,
    shadowAlphaLight: Float = 0.1f,
    shadowAlphaDark: Float = 0.2f,
    edgeAlphaLight: Float? = null,
    edgeAlphaDark: Float? = null,
    // 拟物悬浮：可选的第二层宽幅环境投影（车机 mini 浮条启用），
    // 与贴身投影叠加形成「浮在页面之上」的立体层次；默认关闭，其它调用点不受影响。
    ambientShadowRadius: Dp = 0.dp,
    ambientShadowAlpha: Float = 0f,
    content: @Composable BoxScope.() -> Unit
) {
    val resolvedShape = shape ?: RoundedCornerShape(
        (cornerRadiusDp ?: LocalBottomBarCornerRadiusDp.current).coerceIn(0f, maxCornerRadiusDp).dp
    )
    val resolvedLiquidGlassConfig = liquidGlassConfig ?: LocalBottomBarLiquidGlassConfig.current
    val isLight = MiuixTheme.colorScheme.background.simpleLuminance() > 0.5f
    val isInDark = !isLight
    val resolvedContainerColor = containerColor ?: bottomBarGlassContainerColor(
        isLight = isLight,
        glassEffect = glassEffect,
        lightAlpha = 0.56f,
        darkAlpha = 0.58f,
        lightLiquidAlpha = 0.34f,
        darkLiquidAlpha = 0.38f
    )

    val glassModifier = if (opaqueSurface && containerColor != null) {
        // Android 9 基底：车机 mini 用不透明实色，完全不依赖 RenderEffect / RuntimeShader。
        if (panelTopColor != null && panelBottomColor != null) {
            // 拟物面板：垂直渐变（顶亮底暗）+ 顶棱高光 + 底缘暗边。
            Modifier
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(panelTopColor, panelBottomColor)
                    ),
                    shape = resolvedShape,
                )
                .drawWithContent {
                    drawContent()
                    // 顶棱高光：面板上缘一条极淡的亮线。
                    panelTopHighlight?.let { top ->
                        drawRect(
                            color = top,
                            topLeft = Offset(0f, 0f),
                            size = androidx.compose.ui.geometry.Size(size.width, 1.5f),
                        )
                    }
                    // 底缘暗边：面板下缘一条压暗的细线，强化厚度。
                    panelBottomEdge?.let { bottom ->
                        drawRect(
                            color = bottom,
                            topLeft = Offset(0f, size.height - 2f),
                            size = androidx.compose.ui.geometry.Size(size.width, 2f),
                        )
                    }
                }
        } else {
            Modifier.background(containerColor, resolvedShape)
        }
    } else if (backdrop != null) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { resolvedShape },
            effects = {
                applyBottomBarGlassEffect(
                    glassEffect = glassEffect,
                    blurRadius = blurRadius,
                    liquidBlurRadius = resolvedLiquidGlassConfig.blurRadiusDp,
                    liquidRefractionHeight = resolvedLiquidGlassConfig.refractionHeightDp,
                    liquidRefractionAmount = resolvedLiquidGlassConfig.refractionAmountDp,
                    liquidChromaticAberration = resolvedLiquidGlassConfig.chromaticAberration,
                    disableRefraction = disableRefraction,
                )
            },
            onDrawSurface = {
                drawRect(resolvedContainerColor)
            }
        ).edgeStroke(
            shape = resolvedShape,
            stroke = GlassEdgeStrokes.forTheme(
                isDark = isInDark,
                light = GlassEdgeStrokes.SmallLight,
                dark = GlassEdgeStrokes.SmallDark,
            ),
            alpha = if (isInDark) {
                edgeAlphaDark ?: bottomBarGlassHighlightAlpha(isLight, glassEffect)
            } else {
                edgeAlphaLight ?: bottomBarGlassHighlightAlpha(isLight, glassEffect)
            },

        )
    } else {
        Modifier.background(resolvedContainerColor, resolvedShape)
    }

    val highlightEnabled = touchHighlight && backdrop != null
    val highlightScope = rememberCoroutineScope()
    val highlight = if (highlightEnabled) remember { TouchHighlight(highlightScope) } else null

    Box(
        modifier = modifier
            .clip(resolvedShape)
            .then(
                if (ambientShadowRadius > 0.dp && ambientShadowAlpha > 0f) {
                    Modifier.dropShadow(
                        shape = resolvedShape,
                        shadow = Shadow(
                            radius = ambientShadowRadius,
                            color = Color.Black,
                            alpha = ambientShadowAlpha,
                        ),
                    )
                } else Modifier
            )
            .dropShadow(
                shape = resolvedShape,
                shadow = Shadow(
                    radius = shadowRadius,
                    color = Color.Black,
                    alpha = if (isInDark) shadowAlphaDark else shadowAlphaLight,
                ),
            )
            .then(glassModifier)
            .then(if (highlight != null) Modifier.touchHighlight(highlight) else Modifier),
        content = content
    )
}
