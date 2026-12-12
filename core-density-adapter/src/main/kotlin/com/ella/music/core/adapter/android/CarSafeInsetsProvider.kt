package com.ella.music.core.adapter.android

import android.os.Build
import android.view.DisplayCutout
import android.view.View
import android.view.WindowInsets
import com.ella.music.core.adapter.SafeInsets

/**
 * 车机安全区（刘海 / 挖孔 / 系统栏）采集。
 *
 * **最低兼容 Android 9.0（API 28）**：
 * - `DisplayCutout` / `WindowInsets.getDisplayCutout()` 正是 API 28 引入的，API 28 直接可用
 * - 系统栏 inset 用 `WindowInsets.getSystemWindowInsetTop/Bottom`（API 20 起），
 *   API 30 标记废弃但**行为未变**
 * - 全文件**不引用任何 API 29+ 的符号**
 *
 * 车机与手机的三点差异：
 *  1. **挖孔屏在中控很常见**，内容压到孔上会露馅
 *  2. **厂商常驻状态栏** 是系统 UI 覆盖层，部分 ROM 上系统栏 inset 返回 0
 *  3. **导航栏在车机上常被隐藏**，此时底部 inset 应视为 0
 */
object CarSafeInsetsProvider {

    /**
     * 采集当前窗口的安全区（物理像素）。
     *
     * @param decorView 宿主窗口的 decorView
     * @param includeStatusBar 是否把系统状态栏计入（沉浸式全屏时传 false）
     * @param includeNavigationBar 是否把导航栏计入（车机常隐藏导航栏，默认 false）
     */
    @JvmStatic
    @Suppress("DEPRECATION")
    fun collect(
        decorView: View,
        includeStatusBar: Boolean = true,
        includeNavigationBar: Boolean = false,
    ): SafeInsets {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return SafeInsets.NONE
        val rootInsets: WindowInsets = decorView.rootWindowInsets ?: return SafeInsets.NONE

        // ① 挖孔 / 刘海（API 28 起）
        val cutout = rootInsets.displayCutout
        var left = cutout?.safeInsetLeft ?: 0
        var top = cutout?.safeInsetTop ?: 0
        var right = cutout?.safeInsetRight ?: 0
        var bottom = cutout?.safeInsetBottom ?: 0

        // ② 系统状态栏 / 导航栏
        if (includeStatusBar) {
            val statusBar = rootInsets.systemWindowInsetTop
            if (statusBar > top) top = statusBar
        }
        if (includeNavigationBar) {
            val navBar = rootInsets.systemWindowInsetBottom
            if (navBar > bottom) bottom = navBar
        }

        return SafeInsets(left = left, top = top, right = right, bottom = bottom)
    }

    /**
     * 只采集挖孔 / 刘海（不含系统栏）。
     *
     * Halcyon 已经用自己的系统栏设置处理了状态栏 / 导航栏占位，
     * 适配层若再扣一次系统栏就会双重扣除，因此这里只取硬件挖孔。
     */
    @JvmStatic
    fun collectCutout(decorView: View): SafeInsets = collect(
        decorView = decorView,
        includeStatusBar = false,
        includeNavigationBar = false,
    )

    /**
     * 从 DisplayCutout 直接取安全区（宿主已持有 cutout 对象时用）。
     */
    @JvmStatic
    fun fromCutout(cutout: DisplayCutout?): SafeInsets {
        if (cutout == null) return SafeInsets.NONE
        return SafeInsets(
            left = cutout.safeInsetLeft,
            top = cutout.safeInsetTop,
            right = cutout.safeInsetRight,
            bottom = cutout.safeInsetBottom,
        )
    }
}
