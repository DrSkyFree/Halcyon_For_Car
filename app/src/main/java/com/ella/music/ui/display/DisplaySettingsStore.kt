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
 * display_fullscreen。
 * （display_cover_scale 已在 0.2.48 移除；display_override_status_bar / display_override_nav_bar
 * 已在 0.2.86 移除——强制全屏即为真全屏，不再有单独覆盖某一侧的模式。）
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
    /** 强制全屏，开启后四周不留白、边距不生效且全部置灰。 */
    val fullscreen: Boolean = false,
    /** 首次安装的自动边距预设是否已执行（之后不再自动改写用户边距）。 */
    val autoMarginSeeded: Boolean = false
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
        val AUTO_MARGIN_SEEDED = booleanPreferencesKey("display_auto_margin_seeded")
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
            autoMarginSeeded = prefs[Keys.AUTO_MARGIN_SEEDED] ?: false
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

    /**
     * 设置强制全屏。
     *
     * 真全屏语义：开启后隐藏系统状态栏与导航栏（车机 Dock 被应用覆盖并自动隐藏），
     * 四边不留白、边距设置全部置灰；关闭后恢复常规形态，按用户边距避让。
     */
    suspend fun setFullscreen(enabled: Boolean) {
        update { prefs -> prefs[Keys.FULLSCREEN] = enabled }
    }

    /**
     * 首次安装打开后按系统栏检测的建议值预设上 / 下边距。
     *
     * 只在「尚未预设过」且用户当前上下边距都还是默认 0%（且未开全屏）时写入；
     * 之后用户手动调整的值永远不会被覆盖。返回是否实际写入了边距。
     */
    suspend fun seedAutoMarginsIfNeeded(recommendedTop: Int, recommendedBottom: Int): Boolean {
        if (recommendedTop <= 0 && recommendedBottom <= 0) return false
        var applied = false
        update { prefs ->
            if (prefs[Keys.AUTO_MARGIN_SEEDED] == true) return@update
            val currentTop = (prefs[Keys.MARGIN_TOP] ?: 0f).toInt()
            val currentBottom = (prefs[Keys.MARGIN_BOTTOM] ?: 0f).toInt()
            val untouched = currentTop == 0 && currentBottom == 0 &&
                prefs[Keys.FULLSCREEN] != true
            prefs[Keys.AUTO_MARGIN_SEEDED] = true
            if (untouched) {
                if (recommendedTop > 0) {
                    prefs[Keys.MARGIN_TOP] =
                        recommendedTop.coerceIn(0, MAX_MARGIN_PERCENT).toFloat()
                }
                if (recommendedBottom > 0) {
                    prefs[Keys.MARGIN_BOTTOM] =
                        recommendedBottom.coerceIn(0, MAX_MARGIN_PERCENT).toFloat()
                }
                applied = true
            }
        }
        return applied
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
