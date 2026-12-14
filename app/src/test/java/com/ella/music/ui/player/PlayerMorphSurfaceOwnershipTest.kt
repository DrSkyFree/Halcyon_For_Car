package com.ella.music.ui.player

import com.ella.music.data.SettingsManager
import org.junit.Assert.*
import org.junit.Test

class PlayerMorphSurfaceOwnershipTest {
    @Test fun occludedPageCannotCaptureArtworkForCoverFlow() {
        for (style in listOf(SettingsManager.PLAYER_LANDSCAPE_STYLE_COVER_FLOW)) {
            assertFalse(playerMorphPageArtworkEnabled(true, true, style))
            assertTrue(playerMorphPageArtworkEnabled(true, false, style))
        }
    }
    @Test fun wideLayoutKeepsTheNormalPagesArtworkAndInactiveSurfaceNeverCaptures() {
        assertTrue(playerMorphPageArtworkEnabled(true, true, SettingsManager.PLAYER_LANDSCAPE_STYLE_WIDE))
        assertFalse(playerMorphPageArtworkEnabled(false, false, SettingsManager.PLAYER_LANDSCAPE_STYLE_WIDE))
    }
}
