package com.ella.music.core.adapter


import kotlin.math.roundToInt



/**

 * 车机缩放安全带（纯函数，无平台依赖，可单测）。

 *

 * 现状密度链是「系统 density × 适配系数 × 用户缩放」三者直接叠乘，没有任何上/下限收敛，

 * 在真实车机（1080P~3K、12~16 寸）上会出现四类问题：

 *

 * 1. **过大**：15.6" 1920×1080 上 48dp 触控目标达 17.7mm；正文字高 5.76mm

 *    ——只看 dp 数量，屏幕变大物理尺寸等比放大；

 * 2. **过小**：density 上报 1.0 的车机上正文字高仅 3.36mm，驾驶员看不清；

 * 3. **截断 / 溢出**：叠乘无界时画布可被压到 647×364dp，固定左栏占掉 56% 宽度；

 * 4. **畸变**：画布尺寸不受约束，随用户滑杆漂移。

 *

 * ## 本策略（车机可视性优先）

 *

 * 车机与手机/平板的关键差异：视距远（约 0.7~1m）、驾驶中一瞥辨识、颠簸中点按，

 * 因此**元素偏小的代价远大于偏大**。策略把**最终总倍率**（相对 base density）

 * 收敛进两条安全带：

 *

 * 1. **画布带**：扣掉边距后的可用逻辑画布必须落在

 *    `[canvasWidthMinDp, canvasWidthMaxDp] × [canvasHeightMinDp, canvasHeightMaxDp]`

 *    （默认 640×360 ~ 1440×810，下限覆盖 720P 紧凑车机档），

 *    保证左右栏排版不挤压、不截断、不溢出；

 * 2. **物理尺寸带（硬下限 + 宽松上限）**：

 *    - 硬下限按区间内**最高 PPI（最小屏）**反解并参与密度求解：48dp 触控 ≥ `touchMmMin`

 *      （默认 **11mm**）、16sp 正文在字体 1× 时字高 ≥ `textMmMin`（默认 **4.0mm**）。

 *      最小屏达标后，区间内更大屏幕的物理尺寸只会更大；

 *    - 宽松上限（触控 20mm、正文 8.5mm）只拦截极端过大，不再为照顾区间最大屏而

 *      把密度整体回压。

 *

 * 两条带无解冲突（低分辨率小屏 + 错误 density 上报）时**保物理下限**（可点、可辨），

 * 取 `lo` 并受 [TOTAL_SCALE_MAX] 硬顶约束，同时置 `bandConflict` 与

 * [CarScaleClampReason.BAND_CONFLICT]；宿主应切换紧凑布局/滚动，而不是继续缩小字号。

 *

 * ## 校准依据（真实车机实测 + 典型机型设计基准）

 *

 * - 实测锚点 [RealCarAnchor]：1920×1080，应用密度 1.83px/dp；

 * - 12" ~ 16" 的 1080P 屏对应 137.7 ~ 183.6 PPI；本策略在该区间统一归一到

 *   density ≈ 2.0（960×540dp），物理触控 13.3 ~ 17.7mm、正文 4.4 ~ 5.9mm，

 *   全部高于硬下限且不触宽松上限。

 */

object CarScalePolicy {



    /** 设计基准画布（横屏 960×540dp） */

    const val DESIGN_WIDTH_DP: Float = 960f

    const val DESIGN_HEIGHT_DP: Float = 540f



    /** 合成总缩放兜底钳制 */

    const val TOTAL_SCALE_MIN: Float = 0.45f

    const val TOTAL_SCALE_MAX: Float = 2.0f



    /** 用户层：界面缩放倍率范围 */

    const val USER_SCALE_MIN: Float = 0.7f

    const val USER_SCALE_MAX: Float = 1.6f



    /** 用户层：字体大小倍率范围 */

    const val USER_FONT_MIN: Float = 0.75f

    const val USER_FONT_MAX: Float = 1.75f



    /** 系统字号钳制（独立层，与适配开关无关） */

    const val SYSTEM_FONT_MIN: Float = 0.85f

    const val SYSTEM_FONT_MAX: Float = 1.1f



    private const val MM_PER_INCH: Float = 25.4f

    private const val MIN_BASE_DENSITY: Float = 0.5f

    private const val EPSILON: Float = 0.005f



    /** 字体倍率绝对硬顶（仅物理带无解冲突时兜底） */

    private const val FONT_SCALE_HARD_MAX: Float = 2.2f



    /**

     * 求解最终 density / fontScale。

     *

     * @param input 输入（物理像素 + base density + 适配系数 + 用户设置 + 可用画布）

     * @param guard 安全带参数（默认按真实车机标定值）

     * @return 最终结果 + 诊断信息（设置页据此提示"实际生效值"）

     */

    fun resolve(

        input: CarScaleInput,

        guard: PhysicalGuardConfig = PhysicalGuardConfig.DEFAULT,

    ): CarScaleResult {

        val pxW = input.physicalWidthPx.coerceAtLeast(1)

        val pxH = input.physicalHeightPx.coerceAtLeast(1)

        val base = input.baseDensity

            .takeIf { it.isFinite() && it > 0f }

            ?.coerceAtLeast(MIN_BASE_DENSITY)

            ?: 1f



        val profile = input.profile ?: CarScreenProfile(

            physicalWidthPx = pxW,

            physicalHeightPx = pxH,

            baseDensity = base,

            systemDensity = input.systemDensity,

            diagonalInches = input.diagonalInches,

        )



        // ① 适配层系数：由 AdaptAlgorithm 产出（已含分辨率→设计基准的贴合）

        val adapt = input.adaptScale

            .takeIf { it.isFinite() && it > 0f }

            ?: 1f



        // ② 用户层

        val userScale = input.userScale

            .takeIf { it.isFinite() && it > 0f }

            ?.coerceIn(USER_SCALE_MIN, USER_SCALE_MAX)

            ?: 1f

        val requested = adapt * userScale



        // ③ 可用画布（宿主直接给像素则优先，否则按四边百分比边距折算）

        val usableWpx = input.usableWidthPx?.coerceAtLeast(1f)

            ?: (pxW * (100 - input.insetLeftPercent.coerceIn(0, 40) -

                input.insetRightPercent.coerceIn(0, 40)).coerceIn(20, 100) / 100f)

        val usableHpx = input.usableHeightPx?.coerceAtLeast(1f)

            ?: (pxH * (100 - input.insetTopPercent.coerceIn(0, 40) -

                input.insetBottomPercent.coerceIn(0, 40)).coerceIn(20, 100) / 100f)



        // ④ 画布带（总倍率 g 相对 base density）

        val canvasLo = maxOf(

            usableWpx / (base * guard.canvasWidthMaxDp),

            usableHpx / (base * guard.canvasHeightMaxDp),

        )

        val canvasHi = minOf(

            usableWpx / (base * guard.canvasWidthMinDp),

            usableHpx / (base * guard.canvasHeightMinDp),

        )



        // ⑤ 物理尺寸带（触控目标 + 正文硬下限）

        // 下限按区间内最高 PPI（最小屏）反解：最小屏达标后，区间内更大屏的物理尺寸只会更大。

        val physicalLo = guard.touchMmMin * profile.ppiMax / (guard.touchTargetDp * MM_PER_INCH * base)

        val physicalHi = guard.touchMmMax * profile.ppiMin / (guard.touchTargetDp * MM_PER_INCH * base)

        // 正文物理字高下限直接参与密度求解（按字体 1× 的出厂状态保证）：

        // 仅靠字体倍率在 density 过低时可能补不回来（字体倍率同样有上下限）。

        val textPhysicalLo = guard.textMmMin * profile.ppiMax / (guard.textDp * MM_PER_INCH * base)



        // ⑥ 求安全带。车机可视性优先：

        // 正常区间把请求倍率收敛进 [lo, hi]；无解冲突时保下限（可点/可辨优先于画布 dp 数），

        // 仅受全局总倍率硬顶约束，并置 bandConflict 供宿主切换紧凑布局。

        val lo = maxOf(canvasLo, physicalLo, textPhysicalLo, TOTAL_SCALE_MIN)

        val hi = minOf(canvasHi, physicalHi, TOTAL_SCALE_MAX)

        val bandConflict = lo > hi

        val guarded = if (bandConflict) {

            lo.coerceAtMost(TOTAL_SCALE_MAX)

        } else {

            requested.coerceIn(lo, hi)

        }



        val finalDensity = base * guarded

        val canvasWidthDp = pxW / finalDensity

        val canvasHeightDp = pxH / finalDensity

        val usableWidthDp = usableWpx / finalDensity

        val usableHeightDp = usableHpx / finalDensity



        // ⑦ 字号带（正文物理字高）

        val systemFont = input.systemFontScale

            .takeIf { it.isFinite() && it > 0f }

            ?.coerceIn(SYSTEM_FONT_MIN, SYSTEM_FONT_MAX)

            ?: 1f

        val userFont = input.userFontScale

            .takeIf { it.isFinite() && it > 0f }

            ?.coerceIn(USER_FONT_MIN, USER_FONT_MAX)

            ?: 1f

        val fontRequested = systemFont * userFont

        val fontLo = guard.textMmMin * profile.ppiMax / (guard.textDp * MM_PER_INCH * finalDensity)

        val fontHi = guard.textMmMax * profile.ppiMin / (guard.textDp * MM_PER_INCH * finalDensity)

        val finalFontScale = if (fontLo <= fontHi) {

            fontRequested.coerceIn(fontLo, fontHi)

        } else {

            // 物理带无解时保字高下限（辨识优先），但不超过字体绝对硬顶

            fontRequested.coerceAtLeast(fontLo).coerceAtMost(FONT_SCALE_HARD_MAX)

        }



        val clampReason = when {

            bandConflict -> CarScaleClampReason.BAND_CONFLICT

            guarded < requested - EPSILON -> CarScaleClampReason.TOO_LARGE

            guarded > requested + EPSILON -> CarScaleClampReason.TOO_SMALL

            else -> CarScaleClampReason.NONE

        }



        return CarScaleResult(

            finalDensity = finalDensity,

            finalFontScale = finalFontScale,

            adaptScale = adapt,

            requestedTotalScale = requested,

            guardedTotalScale = guarded,

            requestedUserScale = userScale,

            effectiveUserScale = if (adapt > 0f) guarded / adapt else 1f,

            requestedFontScale = fontRequested,

            effectiveFontScale = finalFontScale,

            canvasWidthDp = canvasWidthDp,

            canvasHeightDp = canvasHeightDp,

            usableWidthDp = usableWidthDp,

            usableHeightDp = usableHeightDp,

            recommendedLeftColumnWidthDp = (usableWidthDp * guard.leftColumnRatio)

                .coerceIn(guard.leftColumnMinDp, guard.leftColumnMaxDp),

            touchTargetMmMin = guard.touchTargetDp * finalDensity / profile.ppiMax * MM_PER_INCH,

            touchTargetMmMax = guard.touchTargetDp * finalDensity / profile.ppiMin * MM_PER_INCH,

            textHeightMmMin = guard.textDp * finalFontScale * finalDensity / profile.ppiMax * MM_PER_INCH,

            textHeightMmMax = guard.textDp * finalFontScale * finalDensity / profile.ppiMin * MM_PER_INCH,

            minTotalScale = lo,

            maxTotalScale = hi,

            bandConflict = bandConflict,

            clampReason = clampReason,

            profile = profile,

        )

    }

}



/**

 * 物理安全带参数。

 *

 * 默认值按 [RealCarAnchor] 实测车机与典型 1080P/14 寸车机联合标定，

 * 遵循车机可视性优先（硬下限保可点可辨、宽松上限只防极端）；换车型/换屏可整体覆盖。

 */

data class PhysicalGuardConfig(

    /**

     * 可用逻辑画布宽下限（dp）——紧凑车机档（720P 老车机、错误 density 上报）允许到 640，

     * 对应 16:9 的 640×360 紧凑布局；低于此值左右栏才会实质挤压。

     */

    val canvasWidthMinDp: Float = 640f,

    /** 可用逻辑画布宽上限（dp）——高于此值右侧舞台过度拉伸、元素整体显小 */

    val canvasWidthMaxDp: Float = 1440f,

    /** 可用逻辑画布高下限（dp）——紧凑档 360 */

    val canvasHeightMinDp: Float = 360f,

    /** 可用逻辑画布高上限（dp） */

    val canvasHeightMaxDp: Float = 810f,

    /** 触控目标基准尺寸（dp） */

    val touchTargetDp: Float = 48f,

    /** 触控目标物理硬下限（mm）——车机颠簸 + 驾驶视距下建议 ≥11mm，低于此值难点按 */

    val touchMmMin: Float = 11f,

    /** 触控目标物理宽松上限（mm）——只拦截极端过大；大屏车机偏大有利于远距离点按 */

    val touchMmMax: Float = 20f,

    /** 正文字号基准（sp） */

    val textDp: Float = 16f,

    /** 正文物理字高硬下限（mm）——≥4mm 保证驾驶位一瞥可辨 */

    val textMmMin: Float = 4.0f,

    /** 正文物理字高宽松上限（mm）——只拦截极端过大，避免一行字数过少 */

    val textMmMax: Float = 8.5f,

    /** 左栏宽度占可用画布宽比例 */

    val leftColumnRatio: Float = 0.33f,

    /** 左栏宽度硬下限（dp） */

    val leftColumnMinDp: Float = 240f,

    /** 左栏宽度硬上限（dp） */

    val leftColumnMaxDp: Float = 380f,

) {

    companion object {

        /** 默认值（真实车机 1080P / 12~16 寸标定） */

        val DEFAULT = PhysicalGuardConfig()

    }

}



/**

 * 策略输入：物理像素 + base density + 适配系数 + 用户设置 + 可用画布。

 *

 * @param adaptScale 分辨率适配层系数（由 [AdaptAlgorithm] 产出）

 * @param baseDensity 应用侧 density（px/dp）——宿主应传 Compose `LocalDensity.current.density`

 * @param systemDensity 系统侧 density，仅用于密度来源背离诊断，可为 null

 * @param usableWidthPx 扣边距后的可用物理画布宽；为 null 时按 inset 百分比折算

 */

data class CarScaleInput(

    val physicalWidthPx: Int,

    val physicalHeightPx: Int,

    val baseDensity: Float,

    val adaptScale: Float = 1f,

    val userScale: Float = 1f,

    val systemFontScale: Float = 1f,

    val userFontScale: Float = 1f,

    val insetLeftPercent: Int = 0,

    val insetTopPercent: Int = 0,

    val insetRightPercent: Int = 0,

    val insetBottomPercent: Int = 0,

    val usableWidthPx: Float? = null,

    val usableHeightPx: Float? = null,

    val systemDensity: Float? = null,

    val diagonalInches: DiagonalRange? = null,

    /** 预先算好的屏幕画像（宿主已构造时传入，避免重复计算） */

    val profile: CarScreenProfile? = null,

)



/**

 * 策略输出：最终 density / fontScale + 诊断信息。

 *

 * 设置页据此提示"实际生效值"，避免用户拖到某个百分比后界面没变化却不知原因。

 */

data class CarScaleResult(

    val finalDensity: Float,

    val finalFontScale: Float,

    val adaptScale: Float,

    val requestedTotalScale: Float,

    val guardedTotalScale: Float,

    val requestedUserScale: Float,

    val effectiveUserScale: Float,

    val requestedFontScale: Float,

    val effectiveFontScale: Float,

    val canvasWidthDp: Float,

    val canvasHeightDp: Float,

    val usableWidthDp: Float,

    val usableHeightDp: Float,

    val recommendedLeftColumnWidthDp: Float,

    val touchTargetMmMin: Float,

    val touchTargetMmMax: Float,

    val textHeightMmMin: Float,

    val textHeightMmMax: Float,

    val minTotalScale: Float,

    val maxTotalScale: Float,

    val bandConflict: Boolean,

    val clampReason: CarScaleClampReason,

    val profile: CarScreenProfile,

) {

    /** 用户缩放真正生效的百分比（四舍五入到整数，设置页展示用） */

    val effectiveUserScalePercent: Int get() = (effectiveUserScale * 100f).roundToInt()



    /** 用户请求的缩放百分比 */

    val requestedUserScalePercent: Int get() = (requestedUserScale * 100f).roundToInt()



    /** 画布相对设计基准 960×540 的宽高比偏移（0 = 完全贴合基准） */

    val aspectDrift: Float

        get() = if (canvasHeightDp > 0f) {

            canvasWidthDp / canvasHeightDp - (CarScalePolicy.DESIGN_WIDTH_DP / CarScalePolicy.DESIGN_HEIGHT_DP)

        } else {

            0f

        }

}



/**

 * 收敛原因：

 * NONE 请求落在安全带内；TOO_LARGE 请求超宽松上限被压回；TOO_SMALL 低于硬下限被抬回；

 * BAND_CONFLICT 画布带与物理带无解冲突，已按可视性优先保下限，宿主需切紧凑布局/滚动。

 */

enum class CarScaleClampReason { NONE, TOO_LARGE, TOO_SMALL, BAND_CONFLICT }

