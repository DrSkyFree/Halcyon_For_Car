package com.ella.music.ui.player

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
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

/**
 * 预先构造好的柔化描边层：最宽的一层最淡。
 *
 * 描边对象在样式外构造一次并复用；每帧新建 Stroke 会在车机小堆上持续制造垃圾。
 */
internal fun softHaloStrokes(width: Float, blurDp: Int, density: Density): Array<Stroke> {
    val layers = SoftBlur.layers(blurDp)
    if (layers <= 0) return emptyArray()
    val spread = with(density) { (blurDp * 0.9f).dp.toPx() }
    return Array(layers) { index ->
        val ratio = (index + 1).toFloat() / layers
        Stroke(width = width + spread * ratio, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
}

/** 只画柔化光晕（不画本体），描边对象由调用方常驻复用。 */
internal fun DrawScope.softStrokeHalo(path: Path, color: Color, strokes: Array<Stroke>) {
    val layers = strokes.size
    if (layers <= 0) return
    for (index in strokes.indices.reversed()) {
        val ratio = (index + 1).toFloat() / layers
        drawPath(
            path,
            color.copy(alpha = color.alpha * ((1f - ratio) * 0.42f + 0.10f)),
            style = strokes[index]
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
