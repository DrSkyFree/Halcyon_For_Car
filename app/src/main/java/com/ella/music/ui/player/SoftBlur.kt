package com.ella.music.ui.player

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * 安卓 9 没有 RenderEffect，Compose 的 Modifier.blur 是空操作，模糊设置在车机上完全无效。
 *
 * 这里用「同形状叠加多层、逐层加宽并递减透明度」模拟柔化：只多画几条路径，
 * 不需要离屏位图，也不会给小堆车机带来额外的分配压力。
 */
internal object SoftBlur {
    /** 最多叠加的层数，避免模糊值很大时把绘制量拉爆。 */
    const val MAX_LAYERS = 6

    fun layers(blurDp: Int): Int = if (blurDp <= 0) 0 else min(MAX_LAYERS, 1 + blurDp / 7)
}

/** 同形状的多层描边，最宽的一层最淡，最后再画一遍实心本体。 */
internal fun DrawScope.softStroke(path: Path, color: Color, width: Float, blurDp: Int) {
    val layers = SoftBlur.layers(blurDp)
    if (layers <= 0) {
        drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        return
    }
    val spread = with(density) { (blurDp * 0.9f).dp.toPx() }
    for (layer in layers downTo 1) {
        val ratio = layer.toFloat() / layers
        drawPath(
            path,
            color.copy(alpha = color.alpha * ((1f - ratio) * 0.42f + 0.10f)),
            style = Stroke(width + spread * ratio, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** 只画柔化光晕（不画本体），供本体需要用渐变 Brush 的场合使用。 */
internal fun DrawScope.softStrokeHalo(path: Path, color: Color, width: Float, blurDp: Int) {
    val layers = SoftBlur.layers(blurDp)
    if (layers <= 0) return
    val spread = with(density) { (blurDp * 0.9f).dp.toPx() }
    for (layer in layers downTo 1) {
        val ratio = layer.toFloat() / layers
        drawPath(
            path,
            color.copy(alpha = color.alpha * ((1f - ratio) * 0.42f + 0.10f)),
            style = Stroke(width + spread * ratio, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/** 圆角矩形的柔化：先画几层更大更淡的，再画本体。 */
internal fun DrawScope.softRoundRect(
    color: Color,
    topLeft: Offset,
    size: Size,
    cornerRadius: CornerRadius,
    blurDp: Int
) {
    val layers = SoftBlur.layers(blurDp)
    if (layers <= 0) {
        drawRoundRect(color, topLeft, size, cornerRadius)
        return
    }
    val spread = with(density) { (blurDp * 0.8f).dp.toPx() }
    for (layer in layers downTo 1) {
        val ratio = layer.toFloat() / layers
        val grow = spread * ratio
        drawRoundRect(
            color = color.copy(alpha = color.alpha * ((1f - ratio) * 0.40f + 0.10f)),
            topLeft = Offset(topLeft.x - grow, topLeft.y - grow),
            size = Size(size.width + grow * 2f, size.height + grow * 2f),
            cornerRadius = CornerRadius(cornerRadius.x + grow, cornerRadius.y + grow)
        )
    }
    drawRoundRect(color, topLeft, size, cornerRadius)
}

/** 圆点的柔化。 */
internal fun DrawScope.softCircle(color: Color, radius: Float, center: Offset, blurDp: Int) {
    val layers = SoftBlur.layers(blurDp)
    if (layers <= 0) {
        drawCircle(color, radius, center)
        return
    }
    val spread = with(density) { (blurDp * 0.8f).dp.toPx() }
    for (layer in layers downTo 1) {
        val ratio = layer.toFloat() / layers
        drawCircle(
            color = color.copy(alpha = color.alpha * ((1f - ratio) * 0.40f + 0.10f)),
            radius = radius + spread * ratio,
            center = center
        )
    }
    drawCircle(color, radius, center)
}
