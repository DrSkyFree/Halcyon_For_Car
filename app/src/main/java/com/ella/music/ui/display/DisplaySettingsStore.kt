package com.ella.music.ui.display

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ella.music.data.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 车机显示与缩放设置。
 *
 * 持久化键名沿用 abts_car 已真机验证的语义，便于两套实现对照：
 * display_device / display_scale / display_text_scale / display_cover_scale /
 * display_margin_top / display_margin_bottom / display_margin_left / display_margin_right /
 * display_fullscreen。
 *
 * 全部数值都带范围保护，损坏或越界的备份数据会被收敛到合法区间，
 * 保证旧版本升级后设置页不会崩溃。
 */
data class DisplaySettings(
    val deviceProfile: DeviceProfile = DeviceProfile.PHONE,
    /** 整体界面缩放系数，影响所有 dp 尺寸。 */
    val scale: Float = 1.00f,
    /** 字号额外缩放系数，在系统 fontScale 之上再乘一次。 */
    val textScale: Float = 1.00f,
    /** 封面尺寸系数，大于 1 时封面更大、每行列数更少。 */
    val coverScale: Float = 1.00f,
    /** 上边距，按屏高百分比，0-30。 */
    val marginTopPercent: Int = 0,
    /** 下边距，按屏高百分比，0-30。 */
    val marginBottomPercent: Int = 0,
    /** 左边距，按屏宽百分比，0-30。 */
    val marginLeftPercent: Int = 0,
    /** 右边距，按屏宽百分比，0-30。 */
    val marginRightPercent: Int = 0,
    /** 强制全屏，开启后四周边距不生效。 */
    val fullscreen: Boolean = false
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
        val SCALE = floatPreferencesKey("display_scale")
        val TEXT_SCALE = floatPreferencesKey("display_text_scale")
        val COVER_SCALE = floatPreferencesKey("display_cover_scale")
        val MARGIN_TOP = floatPreferencesKey("display_margin_top")
        val MARGIN_BOTTOM = floatPreferencesKey("display_margin_bottom")
        val MARGIN_LEFT = floatPreferencesKey("display_margin_left")
        val MARGIN_RIGHT = floatPreferencesKey("display_margin_right")
        val FULLSCREEN = booleanPreferencesKey("display_fullscreen")
    }

    /** 监听显示设置变化，供 Compose 根容器实时响应。 */
    val settings: Flow<DisplaySettings> = context.dataStore.data.map { prefs ->
        DisplaySettings(
            deviceProfile = DeviceProfile.fromKey(prefs[Keys.DEVICE]),
            scale = (prefs[Keys.SCALE] ?: 1.00f).coerceIn(MIN_SCALE, MAX_SCALE),
            textScale = (prefs[Keys.TEXT_SCALE] ?: 1.00f).coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE),
            coverScale = (prefs[Keys.COVER_SCALE] ?: 1.00f).coerceIn(MIN_COVER_SCALE, MAX_COVER_SCALE),
            marginTopPercent = (prefs[Keys.MARGIN_TOP] ?: 0f).toInt().coerceIn(0, MAX_MARGIN_PERCENT),
            marginBottomPercent = (prefs[Keys.MARGIN_BOTTOM] ?: 0f).toInt().coerceIn(0, MAX_MARGIN_PERCENT),
            marginLeftPercent = (prefs[Keys.MARGIN_LEFT] ?: 0f).toInt().coerceIn(0, MAX_MARGIN_PERCENT),
            marginRightPercent = (prefs[Keys.MARGIN_RIGHT] ?: 0f).toInt().coerceIn(0, MAX_MARGIN_PERCENT),
            fullscreen = prefs[Keys.FULLSCREEN] ?: false
        )
    }

    /** 写入单个设置项。 */
    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    /** 切换设备形态，并套用该形态的预设值。 */
    suspend fun setDeviceProfile(profile: DeviceProfile) {
        val preset = presetFor(profile)
        update { prefs ->
            prefs[Keys.DEVICE] = profile.key
            prefs[Keys.SCALE] = preset.scale
            prefs[Keys.TEXT_SCALE] = preset.textScale
            prefs[Keys.COVER_SCALE] = preset.coverScale
            prefs[Keys.MARGIN_TOP] = preset.marginTopPercent.toFloat()
            prefs[Keys.MARGIN_BOTTOM] = preset.marginBottomPercent.toFloat()
            prefs[Keys.MARGIN_LEFT] = preset.marginLeftPercent.toFloat()
            prefs[Keys.MARGIN_RIGHT] = preset.marginRightPercent.toFloat()
            prefs[Keys.FULLSCREEN] = preset.fullscreen
        }
    }

    /** 设置整体界面缩放。 */
    suspend fun setScale(value: Float) {
        update { it[Keys.SCALE] = value.coerceIn(MIN_SCALE, MAX_SCALE) }
    }

    /** 设置字号额外缩放。 */
    suspend fun setTextScale(value: Float) {
        update { it[Keys.TEXT_SCALE] = value.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE) }
    }

    /** 设置封面尺寸系数。 */
    suspend fun setCoverScale(value: Float) {
        update { it[Keys.COVER_SCALE] = value.coerceIn(MIN_COVER_SCALE, MAX_COVER_SCALE) }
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

    /** 恢复当前设备形态的预设值（并退出全屏）。 */
    suspend fun restoreDefaults(profile: DeviceProfile) {
        val preset = presetFor(profile)
        update { prefs ->
            prefs[Keys.SCALE] = preset.scale
            prefs[Keys.TEXT_SCALE] = preset.textScale
            prefs[Keys.COVER_SCALE] = preset.coverScale
            prefs[Keys.MARGIN_TOP] = preset.marginTopPercent.toFloat()
            prefs[Keys.MARGIN_BOTTOM] = preset.marginBottomPercent.toFloat()
            prefs[Keys.MARGIN_LEFT] = preset.marginLeftPercent.toFloat()
            prefs[Keys.MARGIN_RIGHT] = preset.marginRightPercent.toFloat()
            prefs[Keys.FULLSCREEN] = preset.fullscreen
        }
    }

    companion object {
        /** 整体界面缩放下限。 */
        const val MIN_SCALE = 0.70f

        /** 整体界面缩放上限。 */
        const val MAX_SCALE = 1.40f

        /** 字号缩放下限。 */
        const val MIN_TEXT_SCALE = 0.80f

        /** 字号缩放上限。 */
        const val MAX_TEXT_SCALE = 2.00f

        /** 封面系数下限。 */
        const val MIN_COVER_SCALE = 0.60f

        /** 封面系数上限。 */
        const val MAX_COVER_SCALE = 1.30f

        /** 单边边距最大百分比。 */
        const val MAX_MARGIN_PERCENT = 30

        /**
         * 设备预设值。
         *
         * 横屏车机的「字号放大 + 封面缩小 + 顶部留 7%」直接沿用
         * abts_car 真机验证过的数值，不要自行修改。
         */
        fun presetFor(profile: DeviceProfile): DisplaySettings = when (profile) {
            DeviceProfile.PHONE -> DisplaySettings(deviceProfile = profile)
            DeviceProfile.CAR_PORTRAIT -> DisplaySettings(deviceProfile = profile)
            DeviceProfile.CAR_LANDSCAPE -> DisplaySettings(
                deviceProfile = profile,
                scale = 1.00f,
                textScale = 1.30f,
                coverScale = 0.85f,
                marginTopPercent = 7,
                marginBottomPercent = 0,
                marginLeftPercent = 0,
                marginRightPercent = 0,
                fullscreen = false
            )
        }
    }
}
