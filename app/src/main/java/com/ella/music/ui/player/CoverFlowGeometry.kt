package com.ella.music.ui.player

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 横屏 CoverFlow 的几何计算（纯函数，便于单测）。
 *
 * 移植自 Vinyl 的 3D 唱片架（RecordShelf.tsx）：
 * 侧翻角 48 度、中心前凸、zIndex 量化分档、可见性门控。
 *
 * 车机只有 8 核且堆很小，所以这里刻意做了两件事：
 * 1. 计算结果写进调用方持有的可变对象，**每帧零分配**（Vinyl 是直接写 DOM、不建对象）；
 * 2. zIndex 按整数档位量化，避免每帧微小的层级变化触发 layout 重排。
 */
internal object CoverFlowGeometry {

    /** 侧翻角上限（度）。Vinyl 用 63 度，车机屏幕窄、取 48 度更贴近纵深又不糊。 */
    const val MAX_TILT_DEGREES = 48f

    /** zIndex 每档的间隔：距离每增加 1 档，层级降 1。 */
    const val Z_INDEX_STEP = 1

    /** zIndex 基准档：中心封面永远在最上层。 */
    const val Z_INDEX_BASE = 20

    /** 距离超过这个值就完全不画（不可见门控）。 */
    const val VISIBLE_DISTANCE = 3f

    /** alpha 低于这个值视为不可见。 */
    const val VISIBLE_ALPHA_THRESHOLD = 0.02f

    /** 弹性 fling 的阻尼比：小于 1 会过冲一点，手感更「弹」。 */
    const val FLING_DAMPING = 0.72f

    /** 弹性 fling 的刚度。 */
    const val FLING_STIFFNESS = 320f

    /**
     * 一个封面的 3D 姿态。
     *
     * 复用同一个实例：每帧计算都写进它，避免每次都新建对象（车机小堆，
     * 每帧新建对象会直接推高 GC 频率）。
     *
     * @param position 相对中心页的连续位置：0 是中心，正数在右侧，负数在左侧。
     * @param maxTiltDegrees 侧翻角上限（度），由设置项控制。
     * @param depthScale 中心前凸的深度比例（0 = 不前凸）。
     * @param cameraDistance 透视相机距离（像素），越大透视越平。
     * @param coverSizePx 封面边长（像素），用于按比例计算前凸。
     * @param out 计算结果写入这个对象。
     */
    fun pose(
        position: Float,
        maxTiltDegrees: Float,
        depthScale: Float,
        cameraDistance: Float,
        coverSizePx: Float,
        out: CoverFlowPose
    ) {
        val distance = abs(position)
        // 侧翻：中心为 0，越远越接近上限；用正弦让靠近中心的一段更柔和。
        val turn = sin(distance.coerceAtMost(1f) * (Math.PI.toFloat() / 2f))
        // 侧翻角按「距离」饱和，而不是按 position 线性放大：
        // 否则距离 2 的封面会是距离 1 的两倍角（96 度），反而比相邻的更斜。
        val sign = if (position > 0f) 1f else if (position < 0f) -1f else 0f
        out.tiltDegrees = sign * maxTiltDegrees * turn
        // 中心前凸：这个 Compose 版本的 GraphicsLayerScope 没有 translationZ，
        // 改用等效实现——中心项放大（朝观众凸出）、相机拉近（透视更强），
        // 两侧退回基准缩放。视觉上就是中心封面「顶出来」。
        out.depthRatio = 1f - distance.coerceAtMost(1f)
        val scale = ((1f - distance * 0.13f) + depthScale * out.depthRatio).coerceAtLeast(0.58f)
        out.scale = scale
        out.alpha = (1f - distance * 0.14f).coerceAtLeast(0.34f)
        // zIndex 量化分档：只有跨过整数档位才会变，避免每帧触发 layout 重排。
        out.zIndex = (Z_INDEX_BASE - (distance * Z_INDEX_STEP).roundToInt()).toFloat()
        out.visible = distance <= VISIBLE_DISTANCE && out.alpha > VISIBLE_ALPHA_THRESHOLD
        // 中心前凸的第二半：相机距离随前凸比例缩短，透视更强。
        // 相机越近，靠近中心的封面看起来越「靠前」，两侧则后退形成纵深。
        out.cameraDistance = cameraDistance / (1f + depthScale * out.depthRatio)
    }
}

/** 一个封面的姿态快照（全部是标量；复用同一实例以做到每帧零分配）。 */
internal class CoverFlowPose {
    var tiltDegrees: Float = 0f
    /** 中心前凸比例：1 = 完全在中心（最前），0 = 与两侧同深。 */
    var depthRatio: Float = 0f
    var scale: Float = 1f
    var alpha: Float = 1f
    var zIndex: Float = 0f
    var visible: Boolean = true
    var cameraDistance: Float = 0f
}
