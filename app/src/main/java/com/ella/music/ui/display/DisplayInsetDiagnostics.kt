package com.ella.music.ui.display

import java.util.ArrayDeque

/**
 * 画面留白的自检信息。
 *
 * 车机的状态栏与底部 Dock 都是固定层，WindowInsets 在这台机器上不可靠：
 * 内容被它们盖住时，画面上看着「歌词少了一行 / 按钮点不到」，
 * 但日志里什么也看不出来——日志记的是 inset 高度，不是内容实际落在哪里。
 *
 * 这里把根容器真正算出来的四边留白记下来：导出诊断包时一眼能看出
 * 「底部只留了 0px，内容一定压在 Dock 上」，不用再去截图量像素。
 */
internal object DisplayInsetDiagnostics {
    private val lock = Any()

    /** 最近若干条留白快照。 */
    private val snapshots = ArrayDeque<String>()

    /**
     * 记录一次实际生效的留白。
     *
     * @param fullscreen 是否处于强制全屏
     * @param topPx 上边留白（像素）
     * @param bottomPx 下边留白（像素）
     * @param leftPx 左边留白（像素）
     * @param rightPx 右边留白（像素）
     * @param insetTopPx 检测到的状态栏高度（像素，0 = 未检测到）
     * @param insetBottomPx 检测到的底部 Dock / 导航栏高度（像素，0 = 未检测到）
     * @param userTopPercent 用户设定的上边距百分比
     * @param userBottomPercent 用户设定的下边距百分比
     */
    fun record(
        fullscreen: Boolean,
        topPx: Int,
        bottomPx: Int,
        leftPx: Int,
        rightPx: Int,
        insetTopPx: Int,
        insetBottomPx: Int,
        userTopPercent: Int,
        userBottomPercent: Int
    ) {
        val line = buildString {
            append("fullscreen=").append(fullscreen)
            append(" | top=").append(topPx).append("px")
            append(" | bottom=").append(bottomPx).append("px")
            append(" | left=").append(leftPx).append("px")
            append(" | right=").append(rightPx).append("px")
            append(" | insetTop=").append(insetTopPx).append("px")
            append(" | insetBottom=").append(insetBottomPx).append("px")
            append(" | userTop=").append(userTopPercent).append("%")
            append(" | userBottom=").append(userBottomPercent).append("%")
        }
        synchronized(lock) {
            snapshots.addLast(line)
            while (snapshots.size > MAX_SNAPSHOTS) snapshots.removeFirst()
        }
    }

    /** 最近的留白快照，按时间顺序。 */
    fun exportText(): String = synchronized(lock) {
        if (snapshots.isEmpty()) {
            "（本次会话没有记录到留白快照）"
        } else {
            snapshots.joinToString("\n")
        }
    }

    /**
     * 留白是否够放下底部固定层。
     *
     * 纯函数，便于单测：内容底边必须高于 Dock 顶部，
     * 也就是说下边留白不能为 0。
     */
    fun bottomSafe(fullscreen: Boolean, bottomPx: Int): Boolean =
        fullscreen || bottomPx > 0

    private const val MAX_SNAPSHOTS = 20
}
