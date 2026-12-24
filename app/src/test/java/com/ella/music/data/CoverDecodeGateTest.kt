package com.ella.music.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 封面解码闸门：滚动 / 扫描期间应当推迟列表封面解码，但不能把闸门永久关死。
 */
class CoverDecodeGateTest {
    @Test fun idleGateIsOpen() {
        assertFalse(CoverDecodeGate.isPaused)
    }

    @Test fun scrollingListPausesDecoding() {
        val token = Any()
        CoverDecodeGate.beginScroll(token)
        try {
            assertTrue(CoverDecodeGate.isPaused)
        } finally {
            CoverDecodeGate.endScroll(token)
        }
        assertFalse(CoverDecodeGate.isPaused)
    }

    @Test fun scanPausesDecoding() {
        CoverDecodeGate.setScanning(true)
        try {
            assertTrue(CoverDecodeGate.isPaused)
        } finally {
            CoverDecodeGate.setScanning(false)
        }
        assertFalse(CoverDecodeGate.isPaused)
    }

    @Test fun rescanningDuringAScanDoesNotLeaveTheGateStuckClosed() {
        // 全量重扫会顶掉正在跑的扫描，旧扫描的 finishScanning() 被跳过。
        // 如果用计数器记数，闸门就会永久关死（每个封面都要等 3 秒）。
        CoverDecodeGate.setScanning(true)
        CoverDecodeGate.setScanning(true)
        CoverDecodeGate.setScanning(false)
        assertFalse(
            "重扫后闸门必须恢复开放",
            CoverDecodeGate.isPaused
        )
    }

    @Test fun endingOneScrollKeepsTheOtherListPaused() {
        val first = Any()
        val second = Any()
        CoverDecodeGate.beginScroll(first)
        CoverDecodeGate.beginScroll(second)
        try {
            CoverDecodeGate.endScroll(first)
            // 第二个列表还在滚动，闸门不能被关上。
            assertTrue(CoverDecodeGate.isPaused)
            CoverDecodeGate.endScroll(second)
            assertFalse(CoverDecodeGate.isPaused)
        } finally {
            CoverDecodeGate.endScroll(first)
            CoverDecodeGate.endScroll(second)
        }
    }

    @Test fun endingAnUnknownScrollDoesNotBreakTheGate() {
        val token = Any()
        CoverDecodeGate.beginScroll(token)
        try {
            // 重复结束不应把计数冲为负数。
            CoverDecodeGate.endScroll(token)
            CoverDecodeGate.endScroll(token)
            assertFalse(CoverDecodeGate.isPaused)
        } finally {
            CoverDecodeGate.endScroll(token)
        }
    }

    @Test fun awaitOpenReturnsImmediatelyWhenTheGateIsOpen() = runBlocking {
        CoverDecodeGate.awaitOpen()
        assertFalse(CoverDecodeGate.isPaused)
    }

    @Test fun awaitOpenStaggeredReportsWhetherItWaited() = runBlocking {
        // 闸门开着：直接执行，不经过错峰。
        assertFalse(CoverDecodeGate.awaitOpenStaggered())
        val token = Any()
        CoverDecodeGate.beginScroll(token)
        try {
            // 等待过的调用方返回 true，并按全局最小间隔错峰后放行。
            assertTrue(CoverDecodeGate.awaitOpenStaggered())
        } finally {
            CoverDecodeGate.endScroll(token)
        }
    }

    @Test fun awaitOpenReturnsOnceTheGateOpens() = runBlocking {
        val token = Any()
        CoverDecodeGate.beginScroll(token)
        try {
            val opener = launch(Dispatchers.Default) {
                delay(50L)
                CoverDecodeGate.endScroll(token)
            }
            // 闸门关着时请求不能永久悬着：它必须在闸门开后立即返回。
            CoverDecodeGate.awaitOpen()
            opener.join()
            assertFalse(CoverDecodeGate.isPaused)
        } finally {
            CoverDecodeGate.endScroll(token)
        }
    }

    @Test fun waitBudgetIsBounded() {
        // 闸门不能无限期待：这个上限保证封面最终会出来。
        assertTrue(CoverDecodeGate.MAX_GATE_WAIT_MS in 1_000L..5_000L)
    }
}
