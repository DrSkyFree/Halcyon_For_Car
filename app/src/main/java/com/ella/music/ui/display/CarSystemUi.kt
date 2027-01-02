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
/**
 * 系统栏检测结果（像素）。
 *
 * 0 表示该侧未检测到（车机不上报且系统资源也取不到），
 * 此时界面只能依赖用户手动设置的边距。
 */
data class DetectedSystemBars(val statusBarPx: Int, val dockPx: Int)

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
     * 检测状态栏高度（像素）。
     *
     * 先用窗口运行时上报的 inset；车机 ROM 把状态栏做成固定层或全屏隐藏后，
     * 运行时通常上报 0，此时退回系统资源 `android:dimen/status_bar_height`。
     * 两者都取不到时返回 0（表示本机不可检测）。
     */
    fun statusBarHeightPx(activity: android.app.Activity): Int {
        val runtime = statusBarInsetPx(activity)
        if (runtime > 0) return runtime
        return dimensionPx(activity, "status_bar_height")
    }

    /**
     * 检测底部 Dock / 导航栏高度（像素）。
     *
     * 先用窗口运行时上报的 navigationBars 底部 inset；上报 0 时退回系统资源，
     * 横屏车机优先取 `navigation_bar_height_landscape`，再退回通用值。
     * 都取不到时返回 0（表示本机不可检测，只能手动调边距）。
     */
    @Suppress("DEPRECATION")
    fun dockHeightPx(activity: android.app.Activity): Int {
        val decor = activity.window?.decorView ?: return 0
        val root = decor.rootWindowInsets
        val runtime = if (root != null) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                root.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            } else {
                root.systemWindowInsetBottom
            }
        } else {
            0
        }
        if (runtime > 0) return runtime
        val landscape = dimensionPx(activity, "navigation_bar_height_landscape")
        if (landscape > 0) return landscape
        return dimensionPx(activity, "navigation_bar_height")
    }

    /** 从 Context 定位 Activity 后执行状态栏 / Dock 检测。 */
    fun detectSystemBars(context: Context): DetectedSystemBars {
        val activity = context.findActivityOrNull() ?: return DetectedSystemBars(0, 0)
        return DetectedSystemBars(statusBarHeightPx(activity), dockHeightPx(activity))
    }

    private tailrec fun Context.findActivityOrNull(): android.app.Activity? = when (this) {
        is android.app.Activity -> this
        is android.content.ContextWrapper -> baseContext.findActivityOrNull()
        else -> null
    }

    /** 读取 `android:dimen/<name>` 的像素值，资源不存在时返回 0。 */
    private fun dimensionPx(context: Context, name: String): Int = runCatching {
        val id = context.resources.getIdentifier(name, "dimen", "android")
        if (id > 0) context.resources.getDimensionPixelSize(id) else 0
    }.getOrDefault(0)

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
