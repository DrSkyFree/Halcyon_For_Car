package com.ella.music.core.adapter

import kotlin.math.roundToInt

/**
 * 分辨率智能适配核心算法。
 *
 * 设计基准：横屏 960×540dp = 1080p@2x 的逻辑画布；竖屏 540×960dp。
 * 不是断点换布局，而是**运行时重算 Density**：
 *
 *   1. 拿物理像素约束（窗口像素，已扣安全区与用户边距）
 *   2. densityScale = clamp(min(宽dp/基准宽, 高dp/基准高), scaleMin, tierScaleMax)
 *   3. totalScale = clamp(densityScale × zoomFactor, scaleMin, tierScaleMax)  ← 总缩放有界
 *   4. newDensity = baseDensity × totalScale
 *   5. fontScale = clamp(原 fontScale, 0.85, 1.1)  ← 独立层，适配开关不影响
 *   6. 用 newDensity 替换整棵组合树的 LocalDensity
 *
 * 关闭适配时 scale = 1.0，但排版参数推导 + fontScale 钳制照常执行——
 * 开关只关掉"密度重算"这一层，不是关掉整条链路。
 *
 * ## 车机场景适配
 *
 * 1. **横竖屏双基准**：竖屏车机（比亚迪 / 理想 / 蔚来式中控）按横屏基准推导会被
 *    "高度维"主导，元素比例失真。现按屏幕方向自动选基准。
 * 2. **安全区（刘海 / 挖孔 / 系统栏）**：可用画布先扣安全区再算 scale。
 * 3. **钳制区间不再倒挂**：有序钳制，窄画布下不会抛 IllegalArgumentException。
 * 4. **分辨率档位感知**：720P~1440P 与 4K 沿用 1.48，2.8K / 3K 逐级放宽。
 */
object AdaptAlgorithm {

    /** 横向最小逻辑画布宽（dp） */
    private const val RAW_W_MIN = 320f
    /** 横向最小逻辑画布高（dp） */
    private const val RAW_H_MIN = 240f
    /** 基准 density 下限（防御 0 / 异常上报） */
    private const val BASE_DENSITY_MIN = 0.5f

    /**
     * 输入：像素约束 + 当前 Density + 开关状态
     * 输出：新 Density + 布局快照
     *
     * @param safeInsets 刘海 / 挖孔 / 系统栏遮挡（物理像素），由宿主在 API 28+ 采集
     */
    fun compute(
        physicalWidthPx: Int,
        physicalHeightPx: Int,
        baseDensity: Float,
        currentFontScale: Float,
        zoomFactor: Float,
        adaptEnabled: Boolean,
        safeInsets: SafeInsets = SafeInsets.NONE,
        config: AdaptConfig = AdaptConfig.DEFAULT,
        systemDensity: Float? = null,
        diagonalInches: DiagonalRange? = null,
        userScale: Float = 1f,
        userFontScale: Float = 1f,
        edgeInsets: EdgeInsetsPercent = EdgeInsetsPercent.ZERO,
    ): AdapterResult {
        val profile = DisplayProfile.detect(physicalWidthPx, physicalHeightPx)
        val safeBaseDensity = baseDensity.coerceAtLeast(BASE_DENSITY_MIN)

        // ① 可用物理像素（扣掉安全区）
        val effectiveInsets = if (config.respectSafeArea) safeInsets else SafeInsets.NONE
        val usableWidthPx = (physicalWidthPx - effectiveInsets.horizontalPx).coerceAtLeast(1)
        val usableHeightPx = (physicalHeightPx - effectiveInsets.verticalPx).coerceAtLeast(1)

        // ② 原始逻辑画布
        val rawW = (usableWidthPx / safeBaseDensity).coerceAtLeast(RAW_W_MIN)
        val rawH = (usableHeightPx / safeBaseDensity).coerceAtLeast(RAW_H_MIN)

        // ③ 设计基准（横屏 / 竖屏）
        val usePortrait = config.autoPortrait && profile.isPortrait
        val designW = if (usePortrait) config.portraitDesignWidthDp else config.landscapeDesignWidthDp
        val designH = if (usePortrait) config.portraitDesignHeightDp else config.landscapeDesignHeightDp

        // ④ densityScale（适配的本体）
        val rawFit = minOf(rawW / designW, rawH / designH)
        val guard = config.physicalGuard
        val densityScale = if (adaptEnabled) {
            if (guard != null) {
                // guard 模式：贴合系数不做本地钳制，交由物理安全带统一裁决
                rawFit
            } else {
                val tierScaleMax = tierScaleMax(profile.tier)
                val scaleUpper = maxOf(config.scaleMax, tierScaleMax)
                rawFit.coerceIn(config.scaleMin, scaleUpper)
            }
        } else {
            1.0f
        }

        // ⑤ 物理安全带收敛（guard 模式）：密度回灌后重算排版 spec——
        //    spec 与渲染必须同源，否则排版会与最终画布脱节。
        if (guard != null) {
            return computeGuarded(
                profile = profile,
                physicalWidthPx = physicalWidthPx,
                physicalHeightPx = physicalHeightPx,
                baseDensity = safeBaseDensity,
                currentFontScale = currentFontScale,
                adaptEnabled = adaptEnabled,
                effectiveInsets = effectiveInsets,
                usableWidthPx = usableWidthPx,
                usableHeightPx = usableHeightPx,
                rawW = rawW,
                rawH = rawH,
                usePortrait = usePortrait,
                fitScale = densityScale,
                config = config,
                guard = guard,
                systemDensity = systemDensity,
                diagonalInches = diagonalInches,
                userScale = userScale,
                userFontScale = userFontScale,
                edgeInsets = edgeInsets,
            )
        }

        // ⑥ 总缩放有界：界面缩放（zoomFactor）与分辨率适配（densityScale）叠乘后，
        //    总量必须仍然落在设备允许的密度区间内。
        //    这是「使用设备 / 屏幕缩放与边距调整 / 分辨率适配」三项同时开启时
        //    界面不会被推到异常偏大或偏小的根因：
        //    - 叠乘总量被收敛在 [scaleMin, scaleUpper]，不会突破设备档位上限；
        //    - effectiveZoom 记录用户缩放真正生效的部分，超限时回落到上限；
        //    - 排版参数在最终密度下重新推导，缩放后画布变窄也不会沿用旧布局。
        val safeZoom = zoomFactor.coerceIn(0.5f, 2f)
        val tierScaleMax = tierScaleMax(profile.tier)
        val scaleUpper = maxOf(config.scaleMax, tierScaleMax)
        val totalScale = (densityScale * safeZoom).coerceIn(config.scaleMin, scaleUpper)
        val effectiveZoom = if (densityScale > 0f) totalScale / densityScale else safeZoom

        // ⑦ 新 density + fontScale 钳制
        val newDensity = safeBaseDensity * totalScale
        val clampedFontScale = currentFontScale.coerceIn(config.fontScaleMin, config.fontScaleMax)

        // ⑧ 有效逻辑画布（应用最终 density 后，已扣安全区与用户边距）
        val windowW = (usableWidthPx / newDensity).coerceAtLeast(config.minContentWidthDp)
        val windowH = (usableHeightPx / newDensity).coerceAtLeast(config.minContentHeightDp)

        // ⑨ 排版参数（按最终画布推导，缩放后画布变窄也不会沿用旧布局）
        val layout = if (usePortrait) {
            computePortraitLayout(windowW, windowH, effectiveZoom, config)
        } else {
            computeLandscapeLayout(windowW, windowH, effectiveZoom, config)
        }

        // ⑩ 宽 / 高分级
        val widthClass = classifyWidth(layout.stageWidthDp, effectiveZoom)
        val heightClass = classifyHeight(layout.bodyHeightDp, effectiveZoom)

        val spec = buildSpec(
            profile = profile,
            physicalWidthPx = physicalWidthPx,
            physicalHeightPx = physicalHeightPx,
            baseDensity = safeBaseDensity,
            newDensity = newDensity,
            densityScale = densityScale,
            totalScale = totalScale,
            effectiveZoom = effectiveZoom,
            rawW = rawW,
            rawH = rawH,
            usableWidthPx = usableWidthPx,
            usableHeightPx = usableHeightPx,
            effectiveInsets = effectiveInsets,
            usePortrait = usePortrait,
            uiScaleFactor = effectiveZoom,
            config = config,
        )
        return AdapterResult(
            newDensity = newDensity,
            clampedFontScale = clampedFontScale,
            spec = spec,
            profile = profile,
        )
    }

    // ================= 横屏排版 =================

    private fun computeLandscapeLayout(
        windowW: Float,
        windowH: Float,
        zoom: Float,
        config: AdaptConfig,
    ): LayoutParams {
        val outerH = when {
            windowW < 720f -> 12f
            windowW < 880f -> 16f
            else -> 20f
        }
        val outerV = when {
            windowH < 390f -> 8f
            windowH < 470f -> 10f
            else -> 12f
        }
        val f10 = zoom - 1f

        // 顶栏：下限 38dp 与"14% 有效高"上限在矮画布下会倒挂，取 max 保证有序
        val topBarBase = (0.45f * f10 + 1f) * 48f
        val topBarMax = maxOf(38f, minOf(62f, windowH * 0.14f))
        val topBarHeight = topBarBase.coerceIn(38f, topBarMax)
        val topBarGap = if (windowH < 420f) 6f else 10f

        val colGap = when {
            windowW >= 740f -> if (windowW < 880f) 14f else 16f
            else -> 10f
        }

        // 左栏卡：固定区间 [204, 316] 与比例区间 [28%, 31.5%] 求交。
        // 直接 coerceIn(min, max) 在窄画布下 min > max 会抛异常，这里改为有序兜底。
        val leftCardRaw = (0.42f * f10 + 1f) * 268f
        val fixedLo = 204f
        val fixedHi = 316f
        val lo = maxOf(fixedLo, windowW * 0.28f)
        val hi = minOf(fixedHi, windowW * 0.315f)
        val leftCardW = if (lo <= hi) {
            leftCardRaw.coerceIn(lo, hi)
        } else {
            // 可用宽不足以同时满足固定下限与比例上限：退化为按可用宽 60% 兜底
            leftCardRaw.coerceIn(fixedLo, fixedHi).coerceAtMost(windowW * 0.6f)
        }

        val stageW = (windowW - 2 * outerH - colGap - leftCardW).coerceAtLeast(config.minContentWidthDp)
        val bodyH = (windowH - 2 * outerV - topBarHeight - topBarGap).coerceAtLeast(config.minContentHeightDp)

        return LayoutParams(outerH, outerV, topBarHeight, topBarGap, colGap, leftCardW, stageW, bodyH)
    }

    // ================= 竖屏排版 =================

    /**
     * 竖屏车机中控：单列纵向堆叠。
     * 左栏卡改为"整宽顶部卡"，不再占用侧栏列。
     */
    private fun computePortraitLayout(
        windowW: Float,
        windowH: Float,
        zoom: Float,
        config: AdaptConfig,
    ): LayoutParams {
        val outerH = if (windowW < 480f) 12f else 16f
        val outerV = if (windowH < 640f) 10f else 14f
        val f10 = zoom - 1f

        val topBarBase = (0.45f * f10 + 1f) * 48f
        val topBarMax = maxOf(38f, minOf(62f, windowH * 0.12f))
        val topBarHeight = topBarBase.coerceIn(38f, topBarMax)
        val topBarGap = if (windowH < 700f) 6f else 10f

        // 竖屏单列，无列间距
        val colGap = 0f
        // 顶部卡整宽
        val leftCardW = windowW

        val stageW = (windowW - 2 * outerH).coerceAtLeast(config.minContentWidthDp)
        val bodyH = (windowH - 2 * outerV - topBarHeight - topBarGap).coerceAtLeast(config.minContentHeightDp)

        return LayoutParams(outerH, outerV, topBarHeight, topBarGap, colGap, leftCardW, stageW, bodyH)
    }

    // ================= 档位与分级 =================

    /**
     * 分辨率档位对应的 scaleMax 上限。
     *
     * 逻辑画布越大，需要的 scale 越大；上限太低会把界面压得过小。
     * 720P~1440P 与 4K 沿用 1.48，2.8K / 3K 逐级放宽。
     */
    private fun tierScaleMax(tier: DisplayTier): Float = when (tier) {
        DisplayTier.TIER_2_8K -> 1.6f
        DisplayTier.TIER_3K -> 1.7f
        else -> 1.48f
    }

    private fun classifyWidth(stageW: Float, uiScale: Float): WidthClass {
        val normalizedStage = stageW / maxOf(uiScale, 0.75f)
        return when {
            normalizedStage < 560f -> WidthClass.COMPACT
            normalizedStage < 760f -> WidthClass.MEDIUM
            normalizedStage < 980f -> WidthClass.EXPANDED
            else -> WidthClass.ULTRAWIDE
        }
    }

    private fun classifyHeight(bodyH: Float, uiScale: Float): HeightClass {
        val normalizedBody = bodyH / (0.52f * uiScale + 1f)
        return when {
            normalizedBody < 365f -> HeightClass.ULTRA_SHORT
            normalizedBody < 430f -> HeightClass.SHORT
            else -> HeightClass.STANDARD
        }
    }

    private data class LayoutParams(
        val outerHDp: Float,
        val outerVDp: Float,
        val topBarHeightDp: Float,
        val topBarGapDp: Float,
        val columnGapDp: Float,
        val leftCardWidthDp: Float,
        val stageWidthDp: Float,
        val bodyHeightDp: Float,
    )
    /**
     * guard 模式主流程：物理安全带裁决 → 回灌密度 → **重算排版 spec**。
     *
     * 重算是必须的：安全带会按物理尺寸带与画布带抬升或回压总倍率
     * （如 density 误报 1.0 的 1080P 车机，dp-fit 倍率 2.0 会被物理下限/全局顶共同收敛；
     * 720P 小屏冲突时则保物理下限），若沿用旧 spec，
     * 左栏宽度 / 舞台宽度会与最终画布脱节 → 挤压或拉伸。
     */
    private fun computeGuarded(
        profile: DisplayProfile,
        physicalWidthPx: Int,
        physicalHeightPx: Int,
        baseDensity: Float,
        currentFontScale: Float,
        adaptEnabled: Boolean,
        effectiveInsets: SafeInsets,
        usableWidthPx: Int,
        usableHeightPx: Int,
        rawW: Float,
        rawH: Float,
        usePortrait: Boolean,
        fitScale: Float,
        config: AdaptConfig,
        guard: PhysicalGuardConfig,
        systemDensity: Float?,
        diagonalInches: DiagonalRange?,
        userScale: Float,
        userFontScale: Float,
        edgeInsets: EdgeInsetsPercent,
    ): AdapterResult {
        val screenProfile = CarScreenProfile(
            physicalWidthPx = physicalWidthPx,
            physicalHeightPx = physicalHeightPx,
            baseDensity = baseDensity,
            systemDensity = systemDensity,
            diagonalInches = diagonalInches,
        )

        // 百分比边距（设置页滑动值）进一步收窄可用画布
        val bandUsableW = usableWidthPx * (100 - edgeInsets.left.coerceIn(0, 40) -
            edgeInsets.right.coerceIn(0, 40)).coerceIn(20, 100) / 100f
        val bandUsableH = usableHeightPx * (100 - edgeInsets.top.coerceIn(0, 40) -
            edgeInsets.bottom.coerceIn(0, 40)).coerceIn(20, 100) / 100f

        val carScale = CarScalePolicy.resolve(
            input = CarScaleInput(
                physicalWidthPx = physicalWidthPx,
                physicalHeightPx = physicalHeightPx,
                baseDensity = baseDensity,
                adaptScale = fitScale,
                userScale = userScale,
                systemFontScale = currentFontScale,
                userFontScale = userFontScale,
                usableWidthPx = bandUsableW,
                usableHeightPx = bandUsableH,
                systemDensity = systemDensity,
                diagonalInches = diagonalInches,
                profile = screenProfile,
            ),
            guard = guard,
        )

        // 系统字号层：安全带内部已按系统字号区间钳制，此处保持与纯 dp 路径同构
        val clampedFontScale = currentFontScale.coerceIn(config.fontScaleMin, config.fontScaleMax)

        val spec = buildSpec(
            profile = profile,
            physicalWidthPx = physicalWidthPx,
            physicalHeightPx = physicalHeightPx,
            baseDensity = baseDensity,
            newDensity = carScale.finalDensity,
            densityScale = fitScale,
            totalScale = carScale.guardedTotalScale,
            effectiveZoom = carScale.effectiveUserScale,
            rawW = rawW,
            rawH = rawH,
            usableWidthPx = bandUsableW.roundToInt(),
            usableHeightPx = bandUsableH.roundToInt(),
            effectiveInsets = effectiveInsets,
            usePortrait = usePortrait,
            uiScaleFactor = carScale.effectiveUserScale,
            config = config,
            extra = SpecDiagnostics(
                ppiMin = screenProfile.ppiMin,
                ppiMax = screenProfile.ppiMax,
                textMmMin = carScale.textHeightMmMin,
                textMmMax = carScale.textHeightMmMax,
                touchMmMin = carScale.touchTargetMmMin,
                touchMmMax = carScale.touchTargetMmMax,
                densityDivergence = screenProfile.densityDivergence ?: 1f,
                clampReason = carScale.clampReason,
                guardActive = true,
            ),
        )

        return AdapterResult(
            newDensity = carScale.finalDensity,
            clampedFontScale = carScale.finalFontScale,
            spec = spec,
            profile = profile,
            carScale = carScale,
        )
    }

    // ================= spec 构建（纯 dp 路径与 guard 路径共用） =================

    /**
     * 依最终生效密度构建排版 spec。
     *
     * 抽成独立函数是为了让 guard 路径能在密度回灌后**重算**——
     * spec 与渲染必须同源。
     *
     * @param totalScale 总缩放（适配 × 界面缩放，收敛后）。spec 内部不变量
     *   `newDensity == baseDensity × totalScale`、`totalScale == densityScale × effectiveZoom`
     *   在纯 dp 路径与 guard 路径下都成立，宿主展示与回归测试依赖它。
     * @param effectiveZoom 用户界面缩放真正生效的比例（= totalScale / densityScale）
     */
    private fun buildSpec(
        profile: DisplayProfile,
        physicalWidthPx: Int,
        physicalHeightPx: Int,
        baseDensity: Float,
        newDensity: Float,
        densityScale: Float,
        totalScale: Float,
        effectiveZoom: Float,
        rawW: Float,
        rawH: Float,
        usableWidthPx: Int,
        usableHeightPx: Int,
        effectiveInsets: SafeInsets,
        usePortrait: Boolean,
        uiScaleFactor: Float,
        config: AdaptConfig,
        extra: SpecDiagnostics? = null,
    ): ResolutionSpec {
        // 有效逻辑画布（应用新 density 后，已扣安全区）
        val windowW = (usableWidthPx / newDensity).coerceAtLeast(config.minContentWidthDp)
        val windowH = (usableHeightPx / newDensity).coerceAtLeast(config.minContentHeightDp)

        // 排版参数
        val layout = if (usePortrait) {
            computePortraitLayout(windowW, windowH, uiScaleFactor, config)
        } else {
            computeLandscapeLayout(windowW, windowH, uiScaleFactor, config)
        }

        // 宽/高分级
        val widthClass = classifyWidth(layout.stageWidthDp, uiScaleFactor)
        val heightClass = classifyHeight(layout.bodyHeightDp, uiScaleFactor)

        return ResolutionSpec(
            physicalWidthPx = physicalWidthPx,
            physicalHeightPx = physicalHeightPx,
            rawWidthDp = rawW,
            rawHeightDp = rawH,
            windowWidthDp = windowW,
            windowHeightDp = windowH,
            densityScale = densityScale,
            totalScale = totalScale,
            effectiveZoom = effectiveZoom,
            uiScaleFactor = uiScaleFactor.coerceIn(0.5f, 2f),
            stageWidthDp = layout.stageWidthDp,
            bodyHeightDp = layout.bodyHeightDp,
            widthClass = widthClass,
            heightClass = heightClass,
            displayTier = profile.tier,
            isPortrait = usePortrait,
            aspectRatio = profile.aspectRatio,
            safeInsetLeftDp = effectiveInsets.left / newDensity,
            safeInsetTopDp = effectiveInsets.top / newDensity,
            safeInsetRightDp = effectiveInsets.right / newDensity,
            safeInsetBottomDp = effectiveInsets.bottom / newDensity,
            recommendedTouchTargetDp = config.recommendedTouchTargetDp,
            physicalPpiMin = extra?.ppiMin ?: 0f,
            physicalPpiMax = extra?.ppiMax ?: 0f,
            textPhysicalHeightMmMin = extra?.textMmMin ?: 0f,
            textPhysicalHeightMmMax = extra?.textMmMax ?: 0f,
            touchTargetPhysicalMmMin = extra?.touchMmMin ?: 0f,
            touchTargetPhysicalMmMax = extra?.touchMmMax ?: 0f,
            densityDivergence = extra?.densityDivergence ?: 1f,
            clampReason = extra?.clampReason ?: CarScaleClampReason.NONE,
            physicalGuardActive = extra?.guardActive ?: false,
        )
    }

    /** guard 路径写入 spec 的物理诊断字段。 */
    private data class SpecDiagnostics(
        val ppiMin: Float,
        val ppiMax: Float,
        val textMmMin: Float,
        val textMmMax: Float,
        val touchMmMin: Float,
        val touchMmMax: Float,
        val densityDivergence: Float,
        val clampReason: CarScaleClampReason,
        val guardActive: Boolean,
    )

}

data class AdapterResult(
    val newDensity: Float,
    val clampedFontScale: Float,
    val spec: ResolutionSpec,
    val profile: DisplayProfile = DisplayProfile.detect(spec.physicalWidthPx, spec.physicalHeightPx),
    /** guard 模式的物理安全带完整诊断；纯 dp 路径为 null */
    val carScale: CarScaleResult? = null,
) {
    /** 密度重算系数（= spec.densityScale，便于宿主直接取用） */
    val densityScale: Float get() = spec.densityScale

    /** 总缩放系数（适配 × 界面缩放，已被收敛在设备允许的密度区间内） */
    val totalScale: Float get() = spec.totalScale

    /** 用户界面缩放真正生效的比例（叠乘超限时小于请求值） */
    val effectiveZoom: Float get() = spec.effectiveZoom
}

