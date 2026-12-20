package com.ella.music.core.adapter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptAlgorithmTest {

    private fun compute(
        w: Int,
        h: Int,
        density: Float = 2f,
        fontScale: Float = 1f,
        zoom: Float = 1f,
        enabled: Boolean = true,
        insets: SafeInsets = SafeInsets.NONE,
        config: AdaptConfig = AdaptConfig.DEFAULT,
    ) = AdaptAlgorithm.compute(w, h, density, fontScale, zoom, enabled, insets, config)

    // ========= 1080p@2x 基准（scale=1.0） =========

    @Test
    fun fullHdAt2x_scaleOne() {
        val result = compute(1920, 1080)
        assertEquals(1.0f, result.densityScale, 0.01f)
        assertEquals(960f, result.spec.windowWidthDp, 1f)
        assertEquals(540f, result.spec.windowHeightDp, 1f)
    }

    // ========= 720p@2x（640×360dp，scale≈0.667） =========

    @Test
    fun hdAt2x_scalesUp() {
        val result = compute(1280, 720)
        // rawW=640, rawH=360 → min(640/960, 360/540) = 0.667
        assertTrue(result.densityScale >= 0.64f)
        assertTrue(result.densityScale < 1.0f)
        assertTrue(result.spec.windowWidthDp >= 900f)
        assertTrue(result.spec.windowHeightDp >= 500f)
    }

    // ========= 4K@2x（1920×1080dp，scale 被钳到 1.48） =========

    @Test
    fun fourKAt2x_scaleClampedToMax() {
        val result = compute(3840, 2160)
        // rawW=1920, rawH=1080 → min(2.0, 2.0) = 2.0 → clamp 1.48
        assertEquals(1.48f, result.densityScale, 0.01f)
    }

    // ========= 超宽屏 3440×1440 =========

    @Test
    fun ultrawide_stageClassExpanded() {
        val result = compute(3440, 1440)
        assertTrue(
            result.spec.widthClass == WidthClass.EXPANDED ||
                result.spec.widthClass == WidthClass.ULTRAWIDE
        )
    }

    // ========= 关闭适配（scale=1.0 但 spec 照常） =========

    @Test
    fun disabled_scaleOneButSpecStillComputed() {
        val result = compute(1920, 1080, enabled = false)
        assertEquals(1.0f, result.densityScale, 0.01f)
        assertTrue(result.spec.windowWidthDp > 0f)
        assertTrue(result.spec.windowHeightDp > 0f)
    }

    // ========= densityScale 钳制 =========

    @Test
    fun densityScale_clampedToMin() {
        // 800×450@2x → rawW=400, rawH=225 → 0.417 → clamp 0.64
        val result = compute(800, 450)
        assertEquals(0.64f, result.densityScale, 0.01f)
    }

    @Test
    fun densityScale_clampedToMax() {
        val result = compute(8000, 4500)
        assertEquals(1.48f, result.densityScale, 0.01f)
    }

    // ========= fontScale 独立层钳制 =========

    @Test
    fun fontScale_clampedBelowMin() {
        val result = compute(1920, 1080, fontScale = 0.5f)
        assertEquals(0.85f, result.clampedFontScale, 0.01f)
    }

    @Test
    fun fontScale_clampedAboveMax() {
        val result = compute(1920, 1080, fontScale = 2.0f)
        assertEquals(1.1f, result.clampedFontScale, 0.01f)
    }

    @Test
    fun fontScaleClamp_appliesEvenWhenAdaptDisabled() {
        // 开关只关掉密度重算这一层，fontScale 钳制是独立层
        val result = compute(1920, 1080, fontScale = 2.0f, enabled = false)
        assertEquals(1.1f, result.clampedFontScale, 0.01f)
    }

    // ========= 零输入 / 异常输入不崩 =========

    @Test
    fun zeroInput_doesNotCrash() {
        val result = compute(0, 0)
        assertTrue(result.densityScale > 0f)
    }

    @Test
    fun zeroDensity_doesNotCrash() {
        val result = compute(1920, 1080, density = 0f)
        assertTrue(result.newDensity > 0f)
    }

    @Test
    fun negativeDensity_doesNotCrash() {
        val result = compute(1920, 1080, density = -1f)
        assertTrue(result.newDensity > 0f)
    }

    // ========= 横竖屏双基准 =========

    @Test
    fun portrait_usesPortraitBaseline() {
        val result = compute(1080, 1920)
        assertTrue(result.spec.isPortrait)
        // 竖屏基准 540×960 → rawW=540, rawH=960 → scale = 1.0
        assertEquals(1.0f, result.densityScale, 0.01f)
    }

    @Test
    fun portrait_autoSwitchCanBeDisabled() {
        val config = AdaptConfig(autoPortrait = false)
        val result = compute(1080, 1920, config = config)
        assertFalse(result.spec.isPortrait)
    }

    // ========= 安全区 =========

    @Test
    fun safeInsets_reduceDensity() {
        val without = compute(1920, 1080)
        val with = compute(1920, 1080, insets = SafeInsets(top = 100))
        assertTrue(with.densityScale < without.densityScale)
    }

    @Test
    fun safeInsets_canBeIgnored() {
        val config = AdaptConfig(respectSafeArea = false)
        val with = compute(1920, 1080, insets = SafeInsets(top = 100), config = config)
        assertEquals(1.0f, with.densityScale, 0.01f)
    }

    // ========= 档位放宽上限 =========

    @Test
    fun tier2_8k_relaxesScaleMax() {
        val result = compute(2560, 1600)
        // 2.8K 档上限 1.6，rawW=1280, rawH=800 → min(1.333, 0.741) = 0.741，未触上限
        assertTrue(result.densityScale <= 1.6f)
        assertEquals(DisplayTier.TIER_2_8K, result.spec.displayTier)
    }

    // ========= 界面缩放与适配叠乘（兼容性收敛） =========

    @Test
    fun zoom_scalesDensityAndKeepsZoomEffective() {
        val base = compute(1920, 1080)
        val zoomed = compute(1920, 1080, zoom = 1.2f)
        assertEquals(base.newDensity * 1.2f, zoomed.newDensity, 0.01f)
        assertEquals(1.2f, zoomed.effectiveZoom, 0.01f)
        assertEquals(1.2f, zoomed.totalScale, 0.01f)
    }

    @Test
    fun zoom_totalScaleIsClampedToDeviceBand() {
        // 适配系数 1.0 × 缩放 2.0 → 超出 1.48 上限，回落到上限，界面不会被推到异常偏大
        val zoomed = compute(1920, 1080, zoom = 2.0f)
        assertEquals(1.48f, zoomed.totalScale, 0.01f)
        assertEquals(1.48f, zoomed.effectiveZoom, 0.01f)
        assertTrue(zoomed.densityScale <= zoomed.totalScale + 0.001f)
    }

    @Test
    fun zoom_layoutFollowsFinalCanvas() {
        val plain = compute(1920, 1080)
        val zoomed = compute(1920, 1080, zoom = 1.3f)
        // 画布与排版都按最终密度收敛，缩放后不会沿用旧画布的列宽
        assertTrue(zoomed.spec.windowWidthDp < plain.spec.windowWidthDp)
        assertTrue(zoomed.spec.stageWidthDp < plain.spec.stageWidthDp)
        assertTrue(zoomed.spec.stageWidthDp > 0f)
    }

    // ========= 车机分辨率矩阵 =========

    @Test
    fun carResolutionMatrix_producesUsableLayout() {
        val matrix = listOf(
            1280 to 720,
            1920 to 1080,
            2560 to 1440,
            2560 to 1600,
            2880 to 1800,
        )
        for ((w, h) in matrix) {
            val result = compute(w, h)
            assertTrue("${w}x$h", result.densityScale >= 0.6f)
            assertTrue("${w}x$h", result.spec.windowWidthDp >= 320f)
            assertTrue("${w}x$h", result.spec.windowHeightDp >= 240f)
        }
    }

    // ========= 触控目标 =========

    @Test
    fun recommendedTouchTarget_default48() {
        val result = compute(1920, 1080)
        assertEquals(48f, result.spec.recommendedTouchTargetDp, 0.01f)
    }

    // ========= 物理安全带（guard 路径集成） =========

    @Test
    fun guard_realCarAnchor_convergesWithinBand() {
        val r = AdaptAlgorithm.compute(
            physicalWidthPx = 1920, physicalHeightPx = 1080,
            baseDensity = 1.83125f, currentFontScale = 1f,
            zoomFactor = 1f, adaptEnabled = true,
            config = AdaptConfig.CAR_REAL,
            systemDensity = 1.1625f,
        )
        val scale = r.carScale!!
        assertFalse(scale.bandConflict)
        // 不变量：newDensity == baseDensity × totalScale（spec 与最终密度同源）
        assertEquals(1.83125f * r.totalScale, r.newDensity, 0.01f)
        assertEquals(1920f / r.newDensity, r.spec.windowWidthDp, 1f)
        // 用户未请求缩放时，生效缩放为 1
        assertEquals(1.0f, r.effectiveZoom, 0.02f)
        assertEquals(1.0f, r.clampedFontScale, 0.01f)
        assertEquals(CarScaleClampReason.NONE, scale.clampReason)
    }

    @Test
    fun guard_densityMismatch_normalizesCanvasIntoBand() {
        // 密度误报 1.0 的 1080P 车机：安全带把画布归一到设计基准附近
        val r = AdaptAlgorithm.compute(
            physicalWidthPx = 1920, physicalHeightPx = 1080,
            baseDensity = 1.0f, currentFontScale = 1f,
            zoomFactor = 1f, adaptEnabled = true,
            config = AdaptConfig.CAR_REAL,
        )
        assertTrue(r.carScale != null)
        assertTrue("w=${r.spec.windowWidthDp}", r.spec.windowWidthDp <= 1441f)
        assertTrue("h=${r.spec.windowHeightDp}", r.spec.windowHeightDp >= 359f)
        // 物理字高下限：16sp 正文 ≥ 4mm（按区间内最高 PPI 验证）
        assertTrue(r.spec.textPhysicalHeightMmMin >= 3.99f)
    }

    @Test
    fun guard_userZoomConverged_effectiveZoomReflectsClamp() {
        val r = AdaptAlgorithm.compute(
            physicalWidthPx = 1920, physicalHeightPx = 1080,
            baseDensity = 1.83125f, currentFontScale = 1f,
            zoomFactor = 1f, adaptEnabled = true,
            config = AdaptConfig.CAR_REAL,
            userScale = 1.6f,
        )
        val scale = r.carScale!!
        assertTrue(scale.effectiveUserScale < 1.6f)
        assertEquals(scale.effectiveUserScale, r.effectiveZoom, 0.001f)
        // 不变量：totalScale == densityScale（贴合层）× effectiveZoom
        assertEquals(scale.adaptScale * scale.effectiveUserScale, r.totalScale, 0.01f)
        assertEquals(CarScaleClampReason.TOO_LARGE, scale.clampReason)
    }

    @Test
    fun guard_adaptDisabled_guardStillActive() {
        // 安全带是安全层：即使关闭适配，也不允许画布被压出物理带
        val r = AdaptAlgorithm.compute(
            physicalWidthPx = 1920, physicalHeightPx = 1080,
            baseDensity = 1.0f, currentFontScale = 1f,
            zoomFactor = 1f, adaptEnabled = false,
            config = AdaptConfig.CAR_REAL,
        )
        assertTrue("w=${r.spec.windowWidthDp}", r.spec.windowWidthDp <= 1441f)
        assertTrue(r.spec.textPhysicalHeightMmMin >= 3.99f)
        assertEquals(CarScaleClampReason.TOO_SMALL, r.carScale!!.clampReason)
    }

    @Test
    fun guard_marginInsets_shrinkSpecCanvas() {
        val plain = AdaptAlgorithm.compute(
            physicalWidthPx = 1920, physicalHeightPx = 1080,
            baseDensity = 1.83125f, currentFontScale = 1f,
            zoomFactor = 1f, adaptEnabled = true,
            config = AdaptConfig.CAR_REAL,
        )
        val margined = AdaptAlgorithm.compute(
            physicalWidthPx = 1920, physicalHeightPx = 1080,
            baseDensity = 1.83125f, currentFontScale = 1f,
            zoomFactor = 1f, adaptEnabled = true,
            config = AdaptConfig.CAR_REAL,
            edgeInsets = EdgeInsetsPercent(top = 7),
        )
        assertTrue(margined.spec.windowHeightDp < plain.spec.windowHeightDp)
        assertEquals(plain.spec.windowWidthDp, margined.spec.windowWidthDp, 0.5f)
    }
}
