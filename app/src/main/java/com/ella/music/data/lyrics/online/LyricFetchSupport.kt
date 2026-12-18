package com.ella.music.data.lyrics.online

import kotlinx.coroutines.CancellationException
import kotlin.math.abs

/**
 * 在线取词的「失败语义」辅助。
 *
 * 背景（线上踩坑）：用 runCatching{...}.getOrNull() 包裹取词会把
 * CancellationException 当成普通失败吞掉，导致「被切歌取消」被误判为
 * 「四个源都没搜到」，并且空结果被写进缓存锁死。
 * 这里统一提供「只吞业务异常、透传取消」的语义，编排层一律改用本工具。
 */
object LyricFetchSupport {

    /** 业务异常返回 fallback；取消异常原样抛出。 */
    inline fun <T> ignoreErrorsExceptCancellation(fallback: T, block: () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            fallback
        }

    /** 业务异常返回 null；取消异常原样抛出。 */
    inline fun <T> nullOnErrorExceptCancellation(block: () -> T?): T? =
        ignoreErrorsExceptCancellation(null, block)

    /** suspend 版本：业务异常返回 null；取消异常原样抛出。 */
    suspend inline fun <T> nullOnSuspendErrorExceptCancellation(crossinline block: suspend () -> T?): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            null
        }

    /**
     * 时长匹配策略：软惩罚替代硬淘汰。
     *
     * 旧实现超过 4s 直接淘汰，Live/Remix/现场版与录音室版时长差异常超阈值，
     * 正确候选被提前剔除。现改为：
     *   - 无时长信息（任一为 0）：不惩罚
     *   - 差 <= FREE_MS：不扣分
     *   - 差 <= SOFT_CAP_MS：线性软惩罚，最多 MAX_PENALTY
     *   - 差 > HARD_CAP_MS：视为不同曲目，返回 null 硬淘汰（仅极端保护）
     *
     * 返回 null 表示「极端时长差，硬淘汰」；非 null 为应扣分数。
     */
    const val FREE_MS = 4_000L
    const val SOFT_CAP_MS = 30_000L
    const val HARD_CAP_MS = 60_000L
    const val MAX_PENALTY = 25.0

    fun durationPenalty(queryMs: Long, candidateMs: Long): Double? {
        if (queryMs <= 0 || candidateMs <= 0) return 0.0
        val diff = abs(queryMs - candidateMs)
        if (diff <= FREE_MS) return 0.0
        if (diff > HARD_CAP_MS) return null
        if (diff <= SOFT_CAP_MS) {
            val ratio = (diff - FREE_MS).toDouble() / (SOFT_CAP_MS - FREE_MS)
            return MAX_PENALTY * ratio
        }
        val ratio = (diff - SOFT_CAP_MS).toDouble() / (HARD_CAP_MS - SOFT_CAP_MS)
        return (MAX_PENALTY + 10.0 * ratio).coerceAtMost(MAX_PENALTY + 10.0)
    }
}
