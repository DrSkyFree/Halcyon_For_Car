package com.ella.music.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 采集落盘文件的单行格式：每条日志一行、含级别与 Tag，附加信息跟在后面。
 */
class LogCaptureFormatTest {

    @Test
    fun formatsEntriesWithLevelTagAndRelations() {
        val text = LogCaptureSession.formatEntriesForFile(
            listOf(
                AppLogEntry(
                    time = 1_700_000_000_000L,
                    level = "INFO",
                    tag = "LogCapture",
                    message = "日志采集已开启",
                    detail = null,
                    relatedId = "session-1"
                ),
                AppLogEntry(
                    time = 1_700_000_000_500L,
                    level = "ERROR",
                    tag = "Player",
                    message = "播放失败",
                    detail = "java.io.IOException: boom"
                )
            )
        )
        val lines = text.trim().lines()
        assertTrue(lines.size >= 2)
        assertTrue(lines[0].contains("[INFO] [LogCapture] 日志采集已开启"))
        assertTrue(lines[0].contains("related=session-1"))
        assertTrue(lines[1].contains("[ERROR] [Player] 播放失败"))
        assertTrue(lines[1].contains("java.io.IOException: boom"))
    }

    @Test
    fun emptyDetailIsNotAppended() {
        val text = LogCaptureSession.formatEntriesForFile(
            listOf(AppLogEntry(1L, "DEBUG", "UiInteraction", "手势 DOWN @ (10,20)"))
        )
        assertTrue(text.trim().endsWith("手势 DOWN @ (10,20)"))
        assertTrue(!text.contains("| |"))
    }
}
