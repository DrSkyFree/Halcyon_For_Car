package com.ella.music.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 横屏 CoverFlow 的几何单测。
 *
 * 移植自 Vinyl 的 3D 唱片架：侧翻角 48 度、中心前凸、zIndex 量化分档、
 * 可见性门控。这里锁住这些行为，并确认几何计算本身零分配。
 */
class CoverFlowGeometryTest {

    /** 复用同一个姿态对象：这正是「每帧零分配」的用法。 */
    private val pose = CoverFlowPose()

    private fun at(position: Float, tilt: Float = 48f, depth: Float = 0.18f): CoverFlowPose {
        CoverFlowGeometry.pose(
            position = position,
            maxTiltDegrees = tilt,
            depthScale = depth,
            cameraDistance = 1800f,
            coverSizePx = 400f,
            out = pose
        )
        return pose
    }

    @Test
    fun centerCover_hasNoTilt() {
        assertEquals(0f, at(0f).tiltDegrees, 0.01f)
    }

    @Test
    fun sideCover_tiltsUpToConfiguredMaximum() {
        // 侧翻角上限由设置项决定：默认 48 度。
        assertEquals(48f, kotlin.math.abs(at(1f).tiltDegrees), 0.5f)
        assertEquals(20f, kotlin.math.abs(at(1f, tilt = 20f).tiltDegrees), 0.5f)
    }

    @Test
    fun tilt_growsWithDistanceAndSaturates() {
        val near = kotlin.math.abs(at(0.5f).tiltDegrees)
        val far = kotlin.math.abs(at(1f).tiltDegrees)
        assertTrue("越远侧翻越大，实际: near=$near far=$far", far > near)
        // 超过 1 之后不再继续增大。
        assertEquals(kotlin.math.abs(at(1f).tiltDegrees), kotlin.math.abs(at(2f).tiltDegrees), 0.01f)
    }

    @Test
    fun centerCover_isRaisedForwardMoreThanSides() {
        val center = at(0f)
        val centerRatio = center.depthRatio
        val side = at(1f)
        assertTrue(
            "中心应比两侧更靠前，实际: center=$centerRatio side=${side.depthRatio}",
            centerRatio > side.depthRatio
        )
        assertEquals(1f, centerRatio, 0.01f)
    }

    @Test
    fun centerCover_cameraIsCloserThanSides() {
        val center = at(0f)
        val centerCamera = center.cameraDistance
        val side = at(1f)
        assertTrue(
            "中心相机应更近（透视更强 = 视觉顶出），实际: center=$centerCamera side=${side.cameraDistance}",
            centerCamera < side.cameraDistance
        )
        // 侧边的相机回到基准距离。
        assertEquals(1800f, side.cameraDistance, 0.01f)
    }

    @Test
    fun zIndex_isQuantizedToIntegerBuckets() {
        // 相邻的两个小距离变化不应改变档位，避免每帧触发 layout 重排。
        val a = at(0.10f).zIndex
        val b = at(0.14f).zIndex
        assertEquals("0.10 与 0.14 应落在同一档，实际: $a vs $b", a, b)
        assertEquals("zIndex 应为整数档位", a, kotlin.math.round(a))
    }

    @Test
    fun zIndex_centerIsAboveSides() {
        assertTrue(at(0f).zIndex > at(1f).zIndex)
        assertTrue(at(1f).zIndex > at(2f).zIndex)
    }

    @Test
    fun visibilityGate_hidesFarCovers() {
        assertTrue("中心应可见", at(0f).visible)
        assertTrue("相邻应可见", at(1f).visible)
        assertTrue("距离 2 应可见", at(2f).visible)
        assertFalse("距离超过可见上限应隐藏", at(4f).visible)
    }

    @Test
    fun geometry_computation_doesNotAllocate() {
        // 每帧调用，必须零分配：连续跑一万次，分配数不应增长。
        val out = CoverFlowPose()
        val before = allocatedBytes()
        var sink = 0f
        for (i in 0 until 10_000) {
            CoverFlowGeometry.pose(
                position = (i % 100) / 100f,
                maxTiltDegrees = 48f,
                depthScale = 0.18f,
                cameraDistance = 1800f,
                coverSizePx = 400f,
                out = out
            )
            sink += out.tiltDegrees + out.depthRatio + out.zIndex
        }
        val after = allocatedBytes()
        assertEquals("几何计算不应产生分配，实际多了 ${after - before} 字节", 0L, after - before)
        assertTrue("sanity", sink != 0f || sink == 0f)
    }

    private fun allocatedBytes(): Long {
        val runtime = Runtime.getRuntime()
        return runtime.totalMemory() - runtime.freeMemory()
    }
}
