package com.ella.music.ui.settings

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import com.ella.music.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 外观与主页的设置结构校验：
 * 重组后每个条目必须只出现在它应该出现的那一层，功能跳转也随之匹配。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AppearanceSettingsStructureTest {

    @get:Rule
    val compose = createComposeRule()

    private fun text(res: Int): String = RuntimeEnvironment.getApplication().getString(res)

    private fun render(page: String, waitForRes: Int) {
        compose.setContent {
            MiuixTheme {
                Column { SettingsAppearanceSection(page = page) }
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text(waitForRes)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun count(res: Int): Int =
        compose.onAllNodesWithText(text(res)).fetchSemanticsNodes().size

    @Test
    fun hubKeepsOnlyTopLevelEntries() {
        render(APPEARANCE_PAGE_HUB, R.string.settings_display_font_page)

        // 新的二级入口
        assertEquals(1, count(R.string.settings_display_font_page))
        assertEquals(1, count(R.string.settings_appearance_theme_page))
        // 已移走的条目不能留在主页
        assertEquals(0, count(R.string.settings_app_font_scale))
        assertEquals(0, count(R.string.settings_font_settings))
        assertEquals(0, count(R.string.car_device_title))
        assertEquals(0, count(R.string.car_display_tuning_title))
        assertEquals(0, count(R.string.settings_resolution_adapt_page))
        assertEquals(0, count(R.string.settings_appearance_system_bars_page))
        assertEquals(0, count(R.string.settings_bottom_dock_items))
    }

    @Test
    fun displayAndFontPageHoldsFontAndDisplayEntries() {
        render(APPEARANCE_PAGE_DISPLAY_FONT, R.string.settings_display_font_page)

        assertEquals(1, count(R.string.settings_app_font_scale))
        assertEquals(1, count(R.string.settings_font_settings))
        assertEquals(1, count(R.string.car_device_title))
        assertEquals(1, count(R.string.car_display_tuning_title))
        assertEquals(1, count(R.string.settings_resolution_adapt_page))
    }

    @Test
    fun themePageHoldsSystemBarsAndDockOnly() {
        render(APPEARANCE_PAGE_THEME, R.string.settings_appearance_theme_page)

        assertEquals(1, count(R.string.settings_appearance_system_bars_page))
        assertEquals(1, count(R.string.settings_bottom_dock_items))
        // 字号与界面缩放已经移出主题页
        assertEquals(0, count(R.string.settings_app_font_scale))
        assertEquals(0, count(R.string.settings_app_display_scale))
    }
}
