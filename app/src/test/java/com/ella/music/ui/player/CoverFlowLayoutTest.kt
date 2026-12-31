package com.ella.music.ui.player

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CoverFlow 播放页的纵向布局约束。
 *
 * 车机实机截图：mini 歌词落在 y≈1113（屏幕 1080 高），贴着屏幕下沿几乎看不见。
 * 原因：封面墙用 weight(1f) 撑满剩余空间，歌词槽只有最小高度就被顶到了最底部。
 * 这里锁住「歌词槽有确定高度、封面墙为它让出位置」这个约束。
 */
class CoverFlowLayoutTest {

    @Test
    fun lyricSlot_hasFixedHeightSoItIsNotPushedToScreenEdge() {
        // 最小高度会被 weight(1f) 的封面墙顶到屏幕下沿；必须有确定高度。
        assertTrue(
            "歌词槽必须有确定高度（>=48dp），否则会被封面墙顶出屏外",
            COVER_FLOW_LYRIC_SLOT_HEIGHT >= 48.dp
        )
    }

    @Test
    fun lyricSlotHeight_isReasonableForSingleLineLyric() {
        // 单行歌词 15sp 文字约 20dp 行高，槽位 56dp 留出上下呼吸空间。
        assertTrue(
            "歌词槽不应过大（<=96dp），否则白白吃掉封面空间",
            COVER_FLOW_LYRIC_SLOT_HEIGHT <= 96.dp
        )
    }
}
