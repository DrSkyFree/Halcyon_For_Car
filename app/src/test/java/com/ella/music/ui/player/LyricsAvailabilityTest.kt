package com.ella.music.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 播放页歌词按钮的可用性：本地歌词搜索与在线歌词搜索任一开启即可用，
 * 两者都关才置灰。
 */
class LyricsAvailabilityTest {
    @Test fun eitherSwitchAloneEnablesTheLyricsButton() {
        assertTrue(lyricsPanelAvailable(localLyricSearchEnabled = true, onlineLyricsEnabled = false))
        assertTrue(lyricsPanelAvailable(localLyricSearchEnabled = false, onlineLyricsEnabled = true))
    }

    @Test fun bothSwitchesOnEnableTheLyricsButton() {
        assertTrue(lyricsPanelAvailable(localLyricSearchEnabled = true, onlineLyricsEnabled = true))
    }

    @Test fun bothSwitchesOffGreyTheLyricsButton() {
        assertFalse(lyricsPanelAvailable(localLyricSearchEnabled = false, onlineLyricsEnabled = false))
    }
}
