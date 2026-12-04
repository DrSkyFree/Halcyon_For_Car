package com.ella.music

import com.ella.music.data.SettingsManager
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLocaleTest {
    @Test
    fun systemLanguageUsesFirstSupportedLocaleFromOrderedPreferences() {
        val locale = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_SYSTEM,
            listOf(Locale.forLanguageTag("es-MX"), Locale.forLanguageTag("en-GB"))
        )

        assertEquals("en", locale.language)
    }

    @Test
    fun unsupportedSystemLanguageFallsBackToEnglishInsteadOfBaseChinese() {
        val locale = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_SYSTEM,
            listOf(Locale.forLanguageTag("es-MX"), Locale.forLanguageTag("th-TH"))
        )

        assertEquals(Locale.ENGLISH, locale)
    }

    @Test
    fun systemChineseScriptAndRegionSelectTheMatchingVariant() {
        // 车机版 D-07 只保留简体中文与英文：繁体中文资源已下线，统一回退到简体中文。
        val locale = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_SYSTEM,
            listOf(Locale.forLanguageTag("zh-Hant-HK"))
        )

        assertEquals(Locale.SIMPLIFIED_CHINESE, locale)
    }

    @Test
    fun explicitInAppChoiceOverridesDeviceLanguages() {
        val locale = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_EN,
            listOf(Locale.SIMPLIFIED_CHINESE, Locale.ENGLISH)
        )

        assertEquals(Locale.ENGLISH, locale)
    }

    @Test
    fun retiredLanguagesFallBackToEnglish() {
        // 已下线的语种（德语等）不再随包发布，显式选择时回退到英文。
        val locale = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_DE,
            listOf(Locale.SIMPLIFIED_CHINESE)
        )

        assertEquals(Locale.ENGLISH, locale)
    }
}
