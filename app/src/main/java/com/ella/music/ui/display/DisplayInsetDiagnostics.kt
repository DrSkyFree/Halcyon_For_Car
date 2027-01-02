package com.ella.music.ui.display

import java.util.ArrayDeque

/**
 * 画面留白的自检信息。
 *
 * 车机的状态栏与底部 Dock 都是固定层，WindowInsets 在这台机器上不可靠：
 * 内容被它们盖住时，画面上看着「歌词少了一行 / 按钮点不到」，
 * 但日志里什么也看不出来——日志记的是 inset 高度，不是内容实际落在哪里。
 *
 * 这里把根容器真正算出来的四边留白记下来，同时记下全屏覆盖开关、用户设定、
 * 检测到的栏高与据此预留的高度：导出诊断包时一眼能看出
 * 「底部只留了 0px，内容一定压在 Dock 上」，也能判断覆盖开关是否真的生效。
 */
internal object DisplayInsetDiagnostics {
    private val lock = Any()

    /** 最近若干条留白快照。 */
    private val snapshots = ArrayDeque<Snapshot>()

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
     * @param overrideStatusBar 是否开启「全屏覆盖状态栏」
     * @param overrideNavigationBar 是否开启「全屏覆盖 Dock」
     * @param reservedTopPx 全屏时为状态栏预留的高度（像素）
     * @param reservedBottomPx 全屏时为 Dock 预留的高度（像素）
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
        userBottomPercent: Int,
        overrideStatusBar: Boolean = false,
        overrideNavigationBar: Boolean = false,
        reservedTopPx: Int = 0,
        reservedBottomPx: Int = 0
    ) {
        val snapshot = Snapshot(
            fullscreen = fullscreen,
            topPx = topPx,
            bottomPx = bottomPx,
            leftPx = leftPx,
            rightPx = rightPx,
            insetTopPx = insetTopPx,
            insetBottomPx = insetBottomPx,
            userTopPercent = userTopPercent,
            userBottomPercent = userBottomPercent,
            overrideStatusBar = overrideStatusBar,
            overrideNavigationBar = overrideNavigationBar,
            reservedTopPx = reservedTopPx,
            reservedBottomPx = reservedBottomPx
        )
        synchronized(lock) {
            snapshots.addLast(snapshot)
            while (snapshots.size > MAX_SNAPSHOTS) snapshots.removeFirst()
        }
    }

    /** 最近的留白快照（先给最新一条的判定，再按时间顺序列出快照）。 */
    fun exportText(): String = synchronized(lock) {
        if (snapshots.isEmpty()) {
            "（本次会话没有记录到留白快照）"
        } else {
            buildString {
                appendLine("判定(最新): " + snapshots.last().verdict())
                snapshots.forEach { appendLine(it.line()) }
            }.trimEnd()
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

    private data class Snapshot(
        val fullscreen: Boolean,
        val topPx: Int,
        val bottomPx: Int,
        val leftPx: Int,
        val rightPx: Int,
        val insetTopPx: Int,
        val insetBottomPx: Int,
        val userTopPercent: Int,
        val userBottomPercent: Int,
        val overrideStatusBar: Boolean,
        val overrideNavigationBar: Boolean,
        val reservedTopPx: Int,
        val reservedBottomPx: Int
    ) {
        fun line(): String = buildString {
            append("fullscreen=").append(fullscreen)
            append(" | top=").append(topPx).append("px")
            append(" | bottom=").append(bottomPx).append("px")
            append(" | left=").append(leftPx).append("px")
            append(" | right=").append(rightPx).append("px")
            append(" | insetTop=").append(insetTopPx).append("px")
            append(" | insetBottom=").append(insetBottomPx).append("px")
            append(" | userTop=").append(userTopPercent).append("%")
            append(" | userBottom=").append(userBottomPercent).append("%")
            append(" | overrideStatusBar=").append(overrideStatusBar)
            append(" | overrideNav=").append(overrideNavigationBar)
            append(" | reservedTop=").append(reservedTopPx).append("px")
            append(" | reservedBottom=").append(reservedBottomPx).append("px")
        }

        fun verdict(): String = if (fullscreen) {
            val topState = when {
                overrideStatusBar -> "覆盖状态栏(检测 ${insetTopPx}px，顶部留白应为 0，实际 ${topPx}px" +
                    (if (topPx == 0) "，已生效)" else "，未生效)")
                insetTopPx > 0 -> "预留状态栏 ${topPx}px / 检测 ${insetTopPx}px" +
                    (if (topPx >= insetTopPx) "，足够" else "，不足")
                else -> "未检测到状态栏(顶部留白 ${topPx}px)"
            }
            val bottomState = when {
                overrideNavigationBar -> "覆盖 Dock(检测 ${insetBottomPx}px，底部留白应为 0，实际 ${bottomPx}px" +
                    (if (bottomPx == 0) "，已生效)" else "，未生效)")
                insetBottomPx > 0 -> "预留 Dock ${bottomPx}px / 检测 ${insetBottomPx}px" +
                    (if (bottomPx >= insetBottomPx) "，足够" else "，不足")
                else -> "未检测到 Dock(底部留白 ${bottomPx}px)"
            }
            "全屏模式：$topState；$bottomState"
        } else {
            val topState = if (topPx > 0) {
                "上边距 ${topPx}px（用户 ${userTopPercent}%）"
            } else {
                "上边距 0px（内容贴顶，用户 ${userTopPercent}%，检测状态栏 ${insetTopPx}px）"
            }
            val bottomState = if (DisplayInsetDiagnostics.bottomSafe(fullscreen = false, bottomPx = bottomPx)) {
                "下边距 ${bottomPx}px（用户 ${userBottomPercent}%）"
            } else {
                "下边距 0px（内容贴底，用户 ${userBottomPercent}%，检测 Dock ${insetBottomPx}px）"
            }
            "非全屏：$topState；$bottomState"
        }
    }

    private const val MAX_SNAPSHOTS = 20
}
