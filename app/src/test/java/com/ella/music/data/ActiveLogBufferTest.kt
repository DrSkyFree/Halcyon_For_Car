package com.ella.music.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 主动日志缓冲的容量预算、导出合并与实时发布节流。
 */
class ActiveLogBufferTest {

    @Test
    fun exportKeepsAllDistinctEntriesAndOrdersByTime() {
        val buffer = ActiveLogBuffer()
        buffer.add(AppLogEntry(3L, "ERROR", "Player", "third"))
        buffer.add(AppLogEntry(1L, "INFO", "Player", "first"))
        buffer.add(AppLogEntry(2L, "INFO", "Player", "second"))
        val exported = buffer.exportEntries()
        assertEquals(listOf(1L, 2L, 3L), exported.map { it.time })
        // 完全相同时间与内容的重复条目才合并。
        buffer.add(AppLogEntry(4L, "INFO", "Player", "dup"))
        buffer.add(AppLogEntry(4L, "INFO", "Player", "dup"))
        assertEquals(4, buffer.exportEntries().size)
    }

    @Test
    fun exportRespectsTimeWindow() {
        val buffer = ActiveLogBuffer()
        buffer.add(AppLogEntry(1_000L, "INFO", "Player", "old"))
        buffer.add(AppLogEntry(5_000L, "INFO", "Player", "recent"))
        val exported = buffer.exportEntries(sinceMillis = 3_000L)
        assertEquals(listOf("recent"), exported.map { it.message })
    }

    @Test
    fun charBudgetEvictsOldEntriesEvenBelowCountLimit() {
        val buffer = ActiveLogBuffer(maxEntries = 3_000, maxChars = 2_000)
        repeat(200) { index ->
            buffer.add(AppLogEntry(index.toLong(), "INFO", "Player", "x".repeat(100)))
        }
        assertTrue(buffer.retainedChars() <= 2_000)
        assertTrue(buffer.retainedSize() < 200)
        // 最新条目一定还在。
        assertTrue(buffer.exportEntries().last().time >= 100L)
        assertEquals(100, buffer.exportEntries().last().message.length)
    }

    @Test
    fun liveSnapshotIsNotRebuiltWithoutSubscribersUntilForced() {
        val buffer = ActiveLogBuffer()
        buffer.add(AppLogEntry(1L, "INFO", "Player", "one"))
        buffer.add(AppLogEntry(2L, "INFO", "Player", "two"))
        // 没有订阅者：不做每条一次的列表重建，live 保持为空。
        assertTrue(buffer.live.value.isEmpty())
        assertTrue(buffer.hasPendingPublish())
        // 页面打开时强制刷新一次，拿到完整快照（最新在前）。
        buffer.publishNow()
        assertEquals(2, buffer.live.value.size)
        assertEquals("two", buffer.live.value.first().message)
        assertFalse(buffer.hasPendingPublish())
    }
}
