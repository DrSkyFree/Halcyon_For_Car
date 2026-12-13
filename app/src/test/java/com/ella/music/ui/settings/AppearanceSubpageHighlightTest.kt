package com.ella.music.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceSubpageHighlightTest {
    @Test
    fun mapsBackgroundTertiaryKeys() {
        listOf(
            "bg_effect_version",
            "beautiful_lyrics",
            "beautiful_lyrics_speed",
            "beautiful_lyrics_blur",
            "beautiful_lyrics_brightness",
            "apple_flow_speed",
            "player_dynamic_flow",
            "player_background_opacity"
        ).forEach { key ->
            assertEquals(key, APPEARANCE_PAGE_BACKGROUND, appearanceSubpageForHighlight(key))
        }
    }

    @Test
    fun mapsPlayerTertiaryKeys() {
        listOf(
            "player_page",
            "player_landscape",
            "player_title_position",
            "player_show_song_annotation",
            "player_immersive",
            "player_apple_music_immersive_cover",
            "hi_res_logo",
            "transport_button_outlines",
            "player_quality_chip_outline"
        ).forEach { key ->
            assertEquals(key, APPEARANCE_PAGE_PLAYER, appearanceSubpageForHighlight(key))
        }
    }

    @Test
    fun mapsListAndSystemBarsAndThemeKeys() {
        assertEquals(APPEARANCE_PAGE_LIST, appearanceSubpageForHighlight("search_click_playback_mode"))
        assertEquals(APPEARANCE_PAGE_LIST, appearanceSubpageForHighlight("search_reopen_behavior"))
        assertEquals(APPEARANCE_PAGE_LIST, appearanceSubpageForHighlight("auto_show_search_keyboard"))
        assertEquals(APPEARANCE_PAGE_LIST, appearanceSubpageForHighlight("list_quality_display"))
        assertEquals(APPEARANCE_PAGE_SYSTEM_BARS, appearanceSubpageForHighlight("system_bars"))
        assertEquals(APPEARANCE_PAGE_SYSTEM_BARS, appearanceSubpageForHighlight("system_bars_reserve_space"))
        assertEquals(APPEARANCE_PAGE_SYSTEM_BARS, appearanceSubpageForHighlight("player_system_bars"))
        assertEquals(
            APPEARANCE_PAGE_SYSTEM_BARS,
            appearanceSubpageForHighlight("player_landscape_hide_system_bars")
        )
        assertEquals(APPEARANCE_PAGE_THEME, appearanceSubpageForHighlight("player_bg_theme"))
        assertEquals(APPEARANCE_PAGE_THEME, appearanceSubpageForHighlight("app_icon"))
        assertEquals(APPEARANCE_PAGE_THEME, appearanceSubpageForHighlight("appearance"))
    }

    @Test
    fun mapsDisplayAndFontKeys() {
        assertEquals(APPEARANCE_PAGE_DISPLAY_FONT, appearanceSubpageForHighlight("font_scale"))
        assertEquals(APPEARANCE_PAGE_DISPLAY_FONT, appearanceSubpageForHighlight("font_settings"))
        assertEquals(APPEARANCE_PAGE_DISPLAY_FONT, appearanceSubpageForHighlight("car_device"))
        assertEquals(APPEARANCE_PAGE_CAR_DISPLAY, appearanceSubpageForHighlight("display_scale"))
        assertEquals(APPEARANCE_PAGE_CAR_DISPLAY, appearanceSubpageForHighlight("cover_scale"))
        assertEquals(APPEARANCE_PAGE_CAR_DISPLAY, appearanceSubpageForHighlight("margin_top"))
    }

    @Test
    fun mapsResolutionAdaptKeys() {
        assertEquals(APPEARANCE_PAGE_RESOLUTION, appearanceSubpageForHighlight("resolution_adapt"))
        assertEquals(
            APPEARANCE_PAGE_RESOLUTION,
            appearanceSubpageForHighlight("resolution_adapt_preset")
        )
    }
}
