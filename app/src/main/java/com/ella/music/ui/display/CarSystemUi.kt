package com.ella.music.ui.display

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.util.Log
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * 车机原生能力集合。
 *
 * 覆盖《Halcyon 车机版可行性研究报告》§4.2 / §4.3 要求的四类能力：
 * 强制全屏（含 2000ms 周期重挂）、状态栏高度兜底、leanback 判定、屏幕常亮。
 *
 * 所有实现都在 Activity 层完成，不依赖跨语言通道。
 */
object CarSystemUi {

    private const val TAG = "CarSystemUi"

    /** 强制全屏的重挂周期。 */
    const val FULLSCREEN_REMOUNT_INTERVAL_MS = 2000L

    /**
     * 判断当前窗口是否处于 leanback（无触摸、遥控导航）环境。
     *
     * 部分车机盒子不声明 leanback 特性但使用方向键，
     * 因此额外用「无触摸屏」作为判据。
     */
    fun isLeanback(context: Context): Boolean {
        val hasLeanbackFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val hasTouchscreen = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        return hasLeanbackFeature || !hasTouchscreen
    }

    /**
     * 读取状态栏实际高度（像素）。
     *
     * API 30+ 使用 getInsets(statusBars()).top；
     * Android 9 使用 systemWindowInsetTop。
     * 车机 ROM 常把状态栏做成固定层导致 insets 不上报，
     * 此时上层可以用用户可调的顶部边距来避让。
     *
     * @return 状态栏高度（像素），无法获取时返回 0
     */
    @Suppress("DEPRECATION")
    fun statusBarInsetPx(activity: android.app.Activity): Int {
        val decor = activity.window?.decorView ?: return 0
        val root = decor.rootWindowInsets ?: return 0
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            root.getInsets(WindowInsetsCompat.Type.statusBars()).top
        } else {
            root.systemWindowInsetTop
        }
    }

    /**
     * 应用强制全屏。
     *
     * 窗口级与系统级三层同时设置：
     * 1. 窗口 flag：FLAG_LAYOUT_NO_LIMITS + FLAG_FULLSCREEN；
     * 2. API 28+：挖孔屏区域可用；
     * 3. API 30+：setDecorFitsSystemWindows(false) + 隐藏系统栏；
     * 4. API 24-29（Android 9 走这一支）：systemUiVisibility 沉浸式标记。
     *
     * @param window 目标窗口
     */
    @Suppress("DEPRECATION")
    fun applyFullscreen(window: Window) {
        runCatching {
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                // 保留已有位（含 LIGHT_STATUS_BAR），避免夜间模式下状态栏图标变成深色。
                window.decorView.systemUiVisibility =
                    window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            }
        }.onFailure { Log.w(TAG, "Unable to apply fullscreen", it) }
    }

    /**
     * 取消强制全屏，恢复常规形态。
     */
    @Suppress("DEPRECATION")
    fun clearFullscreen(window: Window) {
        runCatching {
            window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            } else {
                // 同上：只补布局位，不清掉 LIGHT_STATUS_BAR。
                window.decorView.systemUiVisibility =
                    window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            }
        }.onFailure { Log.w(TAG, "Unable to clear fullscreen", it) }
    }

    /**
     * 设置屏幕常亮。
     *
     * @param keepOn 是否常亮
     */
    fun setKeepScreenOn(window: Window, keepOn: Boolean) {
        runCatching { window.decorView.keepScreenOn = keepOn }
    }
}
