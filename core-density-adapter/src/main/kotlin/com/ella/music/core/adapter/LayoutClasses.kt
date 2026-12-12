package com.ella.music.core.adapter

/**
 * 宽 / 高分级枚举。
 *
 * WidthClass 由有效舞台区宽度 / max(用户缩放, 0.75) 推导：
 *   COMPACT     < 560dp
 *   MEDIUM      < 760dp
 *   EXPANDED    < 980dp
 *   ULTRAWIDE   ≥ 980dp（超宽屏专属档）
 *
 * HeightClass 由内容区高度 / 用户缩放修正推导：
 *   ULTRA_SHORT < 365dp
 *   SHORT       < 430dp
 *   STANDARD    ≥ 430dp
 */
enum class WidthClass(val label: String) {
    COMPACT("紧凑"),
    MEDIUM("中等"),
    EXPANDED("扩展"),
    ULTRAWIDE("超宽屏")
}

enum class HeightClass(val label: String) {
    ULTRA_SHORT("极矮"),
    SHORT("矮"),
    STANDARD("标准")
}
