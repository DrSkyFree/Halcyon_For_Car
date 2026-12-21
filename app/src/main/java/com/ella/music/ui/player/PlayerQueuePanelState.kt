package com.ella.music.ui.player

/**
 * 车机：播放页右侧「继续播放」队列面板的会话状态。
 *
 * 播放页上的队列按钮默认开启，重启或重新打开 APP 后进入播放页时右侧面板直接展开；
 * 用户手动收起后，本次会话保持收起状态，重新打开 APP 后再次默认展开。
 */
internal object PlayerQueuePanelState {
    /** 用户是否在本次会话中手动收起过右侧队列面板。 */
    var dismissedByUser: Boolean = false
}
