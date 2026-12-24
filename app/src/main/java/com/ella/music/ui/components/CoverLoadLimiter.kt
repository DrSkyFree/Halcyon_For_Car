package com.ella.music.ui.components

import com.ella.music.data.CoverDecodeGate
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

object CoverLoadLimiter {
    private val semaphore = Semaphore(2)

    /**
     * 列表封面：最多 2 个并发，并且会等 [CoverDecodeGate] 打开。
     *
     * 曲库滑动 / 扫描期间，封面解码会和界面抢 CPU，车机上实测能把帧率压到 30fps。
     * 等到闸门打开再解码，滑动就只画已经有的图，不做 IO 与解码。
     */
    suspend fun <T> run(block: suspend () -> T): T {
        CoverDecodeGate.awaitOpenStaggered()
        return semaphore.withPermit { block() }
    }

    /**
     * 播放页封面等「必须立刻出现」的场景：同样限并发，但不排在滑动/扫描的闸门后面，
     * 否则进播放页时封面会一直空着。
     */
    suspend fun <T> runPriority(block: suspend () -> T): T = semaphore.withPermit { block() }
}
