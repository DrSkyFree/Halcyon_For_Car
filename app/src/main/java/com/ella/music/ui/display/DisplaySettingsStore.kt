package com.ella.music.ui.display

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ella.music.data.SettingsManager
import com.ella.music.data.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 车机显示与缩放设置。
 *
 * 持久化键名沿用 abts_car 已真机验证的语义，便于两套实现对照：
 * display_device / display_scale / display_text_scale /
 * display_margin_top / display_margin_bottom / display_margin_left / display_margin_right /
 * display_fullscreen / display_override_status_bar / display_override_nav_bar。
 * （display_cover_scale 已在 0.2.48 移除：封面随整体缩放，不再单独调。）
 *
 * 全部数值都带范围保护，损坏或越界的备份数据会被收敛到合法区间，
 * 保证旧版本升级后设置页不会崩溃。
 */
data class DisplaySettings(
    val deviceProfile: DeviceProfile = DeviceProfile.CAR_LANDSCAPE,
    /** 上边距，按屏高百分比，0-30。 */
    val marginTopPercent: Int = 0,
    /** 下边距，按屏高百分比，0-30。 */
    val marginBottomPercent: Int = 0,
    /** 左边距，按屏宽百分比，0-30。 */
    val marginLeftPercent: Int = 0,
    /** 右边距，按屏宽百分比，0-30。 */
    val marginRightPercent: Int = 0,
    /** 强制全屏，开启后四周边距不生效。 */
    val fullscreen: Boolean = false,
    /**
     * 全屏时是否由应用覆盖状态栏占位（默认关 = 预留避让）。
     * 开启后全屏内容延伸到状态栏区域，关闭则保留其占位空间。
     */
    val overrideStatusBar: Boolean = false,
    /**
     * 全屏时是否由应用覆盖 Dock/导航栏占位（默认关 = 预留避让）。
     */
    val overrideNavigationBar: Boolean = false
) {
    /** 是否处于车机形态（用于全局判断隐藏手机专属交互）。 */
    val isCar: Boolean get() = deviceProfile.isCar
}

/**
 * 显示设置的读写入口。
 *
 * 通过 [Context.dataStore] 持久化，与项目内其它设置保持一致的存储位置，
 * 因此备份 / 恢复逻辑无需额外适配。
 */
class DisplaySettingsStore(private val context: Context) {

    private object Keys {
        val DEVICE = stringPreferencesKey("display_device")
        val MARGIN_TOP = floatPreferencesKey("display_margin_top")
        val MARGIN_BOTTOM = floatPreferencesKey("display_margin_bottom")
        val MARGIN_LEFT = floatPreferencesKey("display_margin_left")
        val MARGIN_RIGHT = floatPreferencesKey("display_margin_right")
        val FULLSCREEN = booleanPreferencesKey("display_fullscreen")
        val OVERRIDE_STATUS_BAR = booleanPreferencesKey("display_override_status_bar")
        val OVERRIDE_NAV_BAR = booleanPreferencesKey("display_override_nav_bar")
    }

    /** 监听显示设置变化，供 Compose 根容器实时响应。 */
    val settings: Flow<DisplaySettings> = context.dataStore.data.map { prefs ->
        DisplaySettings(
            deviceProfile = DeviceProfile.fromKey(prefs[Keys.DEVICE]),
            marginTopPercent = (prefs[Keys.MARGIN_TOP] ?: 0f).toInt().coerceIn(0, MAX_MARGIN_PERCENT),
            marginBottomPercent = (prefs[Keys.MARGIN_BOTTOM] ?: 0f).toInt().coerceIn(0, MAX_MARGIN_PERCENT),
            marginLeftPercent = (prefs[Keys.MARGIN_LEFT] ?: 0f).toInt().coerceIn(0, MAX_MARGIN_PERCENT),
            marginRightPercent = (prefs[Keys.MARGIN_RIGHT] ?: 0f).toInt().coerceIn(0, MAX_MARGIN_PERCENT),
            fullscreen = prefs[Keys.FULLSCREEN] ?: false,
            overrideStatusBar = prefs[Keys.OVERRIDE_STATUS_BAR] ?: false,
            overrideNavigationBar = prefs[Keys.OVERRIDE_NAV_BAR] ?: false
        )
    }

    /** 写入单个设置项。 */
    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    /**
     * 切换设备形态，并套用该形态的预设值。
     *
     * 整体界面缩放与字号缩放不在这里：车机版把这两项收敛到
     * 「设置 → 外观 → 主题与显示 → 界面缩放 / 字体大小」，由 [EllaTheme] 统一套用，
     * 两边各缩一次会互相叠乘，缩放结果无法预期。这里只负责把形态预设里的
     * 字号倍率写进那一项设置，保证形态切换后车机仍然保持既有观感。
     */
    suspend fun setDeviceProfile(profile: DeviceProfile) {
        val preset = presetFor(profile)
        update { prefs ->
            prefs[Keys.DEVICE] = profile.key
            prefs[Keys.MARGIN_TOP] = preset.marginTopPercent.toFloat()
            prefs[Keys.MARGIN_BOTTOM] = preset.marginBottomPercent.toFloat()
            prefs[Keys.MARGIN_LEFT] = preset.marginLeftPercent.toFloat()
            prefs[Keys.MARGIN_RIGHT] = preset.marginRightPercent.toFloat()
            prefs[Keys.FULLSCREEN] = preset.fullscreen
            prefs[Keys.OVERRIDE_STATUS_BAR] = false
            prefs[Keys.OVERRIDE_NAV_BAR] = false
            prefs[SettingsManager.KEY_APP_FONT_SCALE_PERCENT] = fontScalePercentFor(profile)
            prefs[SettingsManager.KEY_APP_DISPLAY_SCALE_PERCENT] = displayScalePercentFor(profile)
        }
    }

    /** 设置上边距百分比。 */
    suspend fun setMarginTop(percent: Int) {
        update { it[Keys.MARGIN_TOP] = percent.coerceIn(0, MAX_MARGIN_PERCENT).toFloat() }
    }

    /** 设置下边距百分比。 */
    suspend fun setMarginBottom(percent: Int) {
        update { it[Keys.MARGIN_BOTTOM] = percent.coerceIn(0, MAX_MARGIN_PERCENT).toFloat() }
    }

    /** 设置左边距百分比。 */
    suspend fun setMarginLeft(percent: Int) {
        update { it[Keys.MARGIN_LEFT] = percent.coerceIn(0, MAX_MARGIN_PERCENT).toFloat() }
    }

    /** 设置右边距百分比。 */
    suspend fun setMarginRight(percent: Int) {
        update { it[Keys.MARGIN_RIGHT] = percent.coerceIn(0, MAX_MARGIN_PERCENT).toFloat() }
    }

    /** 设置强制全屏。 */
    suspend fun setFullscreen(enabled: Boolean) {
        update { it[Keys.FULLSCREEN] = enabled }
    }

    /** 设置全屏时是否覆盖状态栏占位。 */
    suspend fun setOverrideStatusBar(enabled: Boolean) {
        update { it[Keys.OVERRIDE_STATUS_BAR] = enabled }
    }

    /** 设置全屏时是否覆盖 Dock/导航栏占位。 */
    suspend fun setOverrideNavigationBar(enabled: Boolean) {
        update { it[Keys.OVERRIDE_NAV_BAR] = enabled }
    }

    /** 恢复当前设备形态的预设值（并退出全屏）。 */
    suspend fun restoreDefaults(profile: DeviceProfile) {
        val preset = presetFor(profile)
        update { prefs ->
            prefs[Keys.MARGIN_TOP] = preset.marginTopPercent.toFloat()
            prefs[Keys.MARGIN_BOTTOM] = preset.marginBottomPercent.toFloat()
            prefs[Keys.MARGIN_LEFT] = preset.marginLeftPercent.toFloat()
            prefs[Keys.MARGIN_RIGHT] = preset.marginRightPercent.toFloat()
            prefs[Keys.FULLSCREEN] = preset.fullscreen
            prefs[Keys.OVERRIDE_STATUS_BAR] = false
            prefs[Keys.OVERRIDE_NAV_BAR] = false
            prefs[SettingsManager.KEY_APP_FONT_SCALE_PERCENT] = fontScalePercentFor(profile)
            prefs[SettingsManager.KEY_APP_DISPLAY_SCALE_PERCENT] = displayScalePercentFor(profile)
        }
    }

    companion object {
        /** 单边边距最大百分比。 */
        const val MAX_MARGIN_PERCENT = 30

        /**
         * 设备预设值。
         *
         * 横屏车机的「字号放大 + 封面缩小 + 顶部留 7%」直接沿用
         * abts_car 真机验证过的数值，不要自行修改。
         */
        fun presetFor(profile: DeviceProfile): DisplaySettings =
            DisplaySettings(
                deviceProfile = profile,
                marginTopPercent = DisplayCompatibility.CAR_PRESET_VERTICAL_MARGIN_PERCENT,
                // 底部 Dock 是固定层：与状态栏对称默认留 7%（仅初始值，用户可调到 0%–30%）。
                marginBottomPercent = DisplayCompatibility.CAR_PRESET_VERTICAL_MARGIN_PERCENT,
                marginLeftPercent = 0,
                marginRightPercent = 0,
                fullscreen = false
            )

        /**
         * 形态预设对应的界面缩放 / 字号缩放百分比。
         *
         * 车机横屏沿用真机验证过的 130% 字号；界面缩放统一回到 100%，
         * 缩放本身交给「设置 → 外观 → 主题与显示」那一项，避免两处实现互相叠乘。
         */
        fun fontScalePercentFor(profile: DeviceProfile): Int = when (profile) {
            DeviceProfile.CAR_LANDSCAPE -> 130
            else -> 100
        }

        fun displayScalePercentFor(profile: DeviceProfile): Int = 100
    }
}
