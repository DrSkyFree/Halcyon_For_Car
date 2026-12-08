package com.ella.music

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLocaleTest {
    @Test
    fun appAlwaysUsesSimplifiedChinese() {
        // 车机版只随包发布简体中文：任何入口都强制简体中文。
        assertEquals(
            Locale.SIMPLIFIED_CHINESE,
            resolveHalcyonLocale(com.ella.music.data.SettingsManager.APP_LANGUAGE_ZH_CN)
        )
    }

    @Test
    fun legacyLanguageValuesFallBackToSimplifiedChinese() {
        // 历史设备上可能残留英文等旧语种偏好，统一回落到简体中文。
        listOf("system", "en", "zh-TW", "ja", "de").forEach { tag ->
            assertEquals(
                "legacy tag $tag must resolve to Simplified Chinese",
                Locale.SIMPLIFIED_CHINESE,
                resolveHalcyonLocale(tag)
            )
        }
    }

    @Test
    fun traditionalChineseResolvesToSimplifiedChinese() {
        assertEquals(Locale.SIMPLIFIED_CHINESE, resolveHalcyonLocale("zh-TW"))
    }
}
