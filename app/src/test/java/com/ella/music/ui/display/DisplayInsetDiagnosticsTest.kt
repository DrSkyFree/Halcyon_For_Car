package com.ella.music.ui.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 画面留白自检。
 *
 * 车机的状态栏与底部 Dock 是固定层，内容被盖住时画面上看得出来、
 * 日志里却查不到。这里锁住「下边留白为 0 就一定不安全」这条判据。
 */
class DisplayInsetDiagnosticsTest {

    @Test
    fun bottomIsUnsafeWhenNoBottomMargin() {
        // 非全屏且下边留白为 0：内容一定压在底部 Dock 上。
        assertFalse(DisplayInsetDiagnostics.bottomSafe(fullscreen = false, bottomPx = 0))
    }

    @Test
    fun bottomIsSafeWithAnyPositiveMargin() {
        assertTrue(DisplayInsetDiagnostics.bottomSafe(fullscreen = false, bottomPx = 1))
        assertTrue(DisplayInsetDiagnostics.bottomSafe(fullscreen = false, bottomPx = 69))
    }

    @Test
    fun fullscreenDoesNotRequireBottomMargin() {
        // 强制全屏本来就是内容铺满整屏，不存在被 Dock 裁的问题。
        assertTrue(DisplayInsetDiagnostics.bottomSafe(fullscreen = true, bottomPx = 0))
    }

    @Test
    fun recordedSnapshotKeepsEffectivePaddingAndUserIntent() {
        DisplayInsetDiagnostics.record(
            fullscreen = false,
            topPx = 0,
            bottomPx = 69,
            leftPx = 0,
            rightPx = 0,
            insetTopPx = 70,
            insetBottomPx = 70,
            userTopPercent = 0,
            userBottomPercent = 7
        )
        val text = DisplayInsetDiagnostics.exportText()
        // 用户设 0% 时上边留白为 0（不再强制 7%）；检测到的栏高与用户设定都要看得见。
        assertTrue(text.contains("top=0px"))
        assertTrue(text.contains("bottom=69px"))
        assertTrue(text.contains("insetTop=70px"))
        assertTrue(text.contains("insetBottom=70px"))
        assertTrue(text.contains("userTop=0%"))
        assertTrue(text.contains("userBottom=7%"))
    }
}
