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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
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
 * 细噪声磨砂贴图。
 *
 * 车机是 Android 9，没有 RenderEffect，毛玻璃那条路走不通时面板会退化成一块实色，
 * 边缘显得很生硬。这里一次性生成 48x48 的灰度噪声并平铺，逐帧只多一次 drawRect，
 * 代价可以忽略，但面板立刻有"磨砂"的颗粒质感。
 */
@Composable
private fun rememberFrostGrainBrush(): Brush? {
    val shader = remember {
        runCatching {
            val size = 48
            val pixels = IntArray(size * size)
            val random = java.util.Random(0x5EEDL)
            for (i in pixels.indices) {
                // 对比度要够大：噪声贴图的可见度来自方差而不是均值，
                // 围绕 128 的窄幅抖动在低透明度下几乎看不出来。
                val value = 128 + random.nextInt(96) - 48
                pixels[i] = (value shl 24) or (value shl 16) or (value shl 8) or 255
            }
            val bitmap = android.graphics.Bitmap.createBitmap(
                pixels,
                size,
                size,
                android.graphics.Bitmap.Config.ARGB_8888
            )
            // Android 上 Compose 的 Shader 就是 android.graphics.Shader，
            // 因此 BitmapShader 可以直接交给 ShaderBrush，不需要额外转换。
            android.graphics.BitmapShader(
                bitmap,
                android.graphics.Shader.TileMode.REPEAT,
                android.graphics.Shader.TileMode.REPEAT
            )
        }.getOrNull()
    }
    return remember(shader) { shader?.let { ShaderBrush(it) } }
}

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
    // 车机 mini 浮条的拟物增强（默认关闭，其它调用点不受影响）：
    // - shadowOffsetY：投影整体下移，浮条是"压"在页面上方，而不是对称发光；
    // - edgeGlow：内侧一圈递减的柔光描边，边缘由硬线变成向外淡出的光晕；
    // - frostGrainAlpha：细噪声磨砂，实色面板不再是一块死色。
    shadowOffsetY: Dp = 0.dp,
    edgeGlowColor: Color? = null,
    edgeGlowAlpha: Float = 0f,
    frostGrainAlpha: Float = 0f,
    // 玻璃光晕：面板外一圈真模糊的柔光。
    // 半径为 0 表示关闭（其它调用点观感不变）。
    edgeGlowRadius: Dp = 0.dp,
    ambientShadowAlpha: Float = 0f,
    // 外置投影：把阴影画在裁剪之前，让投影与边缘光晕真正露在面板之外。
    // 默认关闭，保持其它调用点（手机底栏）原有观感不变。
    outerShadow: Boolean = false,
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

    // 阴影与边缘光晕的绘制位置很关键：
    // Modifier.clip 之后的绘制都会被面板形状裁掉，所以浮条要"浮起来"，
    // 阴影必须画在裁剪之前，光晕则要跨在边缘两侧（外侧半圈 + 内侧半圈）。
    val shadowDecor = Modifier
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
                offset = DpOffset(0.dp, shadowOffsetY),
            ),
        )

    // 面板轮廓路径：柔光与羽化共用，避免各写一份。
    fun shapePathOf(scope: androidx.compose.ui.graphics.drawscope.DrawScope): Path {
        val outline = resolvedShape.createOutline(scope.size, scope.layoutDirection, scope)
        return when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        }
    }

    val grainDecor = if (frostGrainAlpha > 0f) {
        // 磨砂画刷必须在组合阶段取一次，drawBehind 的绘制 lambda 里不能再调 @Composable。
        val grain = rememberFrostGrainBrush()
        Modifier.drawBehind {
            if (grain != null) drawRect(brush = grain, alpha = frostGrainAlpha)
        }
    } else Modifier

    Box(
        modifier = modifier
            // outerShadow=true：阴影画在裁剪之前，才会真的露在面板之外。
            .then(if (outerShadow) shadowDecor else Modifier)
            // 玻璃光晕：一次真模糊画出的柔光。
            // 之前是九层羽化 + 十四层光晕叠出来的，每层各带一条抗锯齿边，
            // 叠在一起边缘就长出了毛刺；平台级模糊（API 28 走软件遮罩）一次成型，
            // 边缘干净、通透，是玻璃该有的样子。
            .then(
                if (edgeGlowRadius > 0.dp && edgeGlowColor != null && edgeGlowAlpha > 0f) {
                    Modifier.dropShadow(
                        shape = resolvedShape,
                        shadow = Shadow(
                            radius = edgeGlowRadius,
                            color = edgeGlowColor,
                            alpha = edgeGlowAlpha
                        )
                    )
                } else {
                    Modifier
                }
            )
            .clip(resolvedShape)
            .then(if (outerShadow) Modifier else shadowDecor)
            .then(glassModifier)
            .then(grainDecor)
            .then(if (highlight != null) Modifier.touchHighlight(highlight) else Modifier),
        content = content
    )
}
