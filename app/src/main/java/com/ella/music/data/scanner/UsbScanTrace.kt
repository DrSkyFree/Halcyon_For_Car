package com.ella.music.data.scanner

import com.ella.music.data.AppLogStore
import com.ella.music.data.AppLogType

/**
 * U 盘「挂载 → 扫描 → 读取 → 识别」全链路结构化埋点。
 *
 * 背景：链路各节点原本只用 [android.util.Log]，只进 logcat；而车机 ROM 的 logcat
 * 常读不到（不支持 --uid/--pid，或只打印用法），诊断报告以 AppLogStore 的主动缓冲
 * 为权威来源，导致导出的日志里整条链路几乎空白，无法做全链路分析。
 *
 * 这里把所有链路埋点统一收口到 [AppLogStore.logGlobal]，使其必定进入主动缓冲
 * （实时日志 + 导出报告都能看到），同时仍然回写 logcat。Tag 统一为 UsbScanTrace，
 * 便于在报告里用关键字过滤出一条完整时序。
 *
 * 每条消息使用 `阶段 key=value` 形式，阶段包括：
 * mount / roots / channel / enumerate / stage1 / stage2 / library / trigger。
 */
object UsbScanTrace {
    private const val TAG = "UsbScanTrace"

    private fun emit(message: String, level: String = "INFO") {
        AppLogStore.logGlobal(
            level = level,
            type = AppLogType.LIBRARY,
            tag = TAG,
            skipIfRecent = false,
            message = message,
            echoToLogcat = true
        )
    }

    /** 扫描触发来源。 */
    fun trigger(source: String, detail: String = "") {
        emit("trigger source=$source${detail.appendDetail()}")
    }

    /** 挂载 / 拔出 / 内容变化事件。 */
    fun mount(event: String, path: String, source: String) {
        emit("mount event=$event path=$path source=$source")
    }

    /** 卷枚举结果（系统卷表 + 挂载点兜底）。 */
    fun roots(
        fromStorageManager: Int,
        fromMountDirs: Int,
        external: Int,
        volumes: String
    ) {
        emit(
            "roots storageManager=$fromStorageManager mountDirs=$fromMountDirs " +
                "external=$external volumes=$volumes"
        )
    }

    /** 单条 FS 通道扫描结果（直读 / SAF），含耗时、条目数、失败原因。 */
    fun channel(
        name: String,
        roots: Int,
        entries: Int,
        timeMs: Long,
        error: String? = null
    ) {
        val base = "channel name=$name roots=$roots entries=$entries timeMs=$timeMs"
        if (error.isNullOrBlank()) emit(base) else emit("$base error=$error", level = "WARNING")
    }

    /** 双通道合并去重结果。 */
    fun merged(raw: Int, kept: Int, duplicates: Int, timeMs: Long) {
        emit("merged raw=$raw kept=$kept duplicates=$duplicates timeMs=$timeMs")
    }

    /** MediaStore + 文件系统兜底 + 双通道 FS 的枚举汇总。 */
    fun enumerate(
        mediaStore: Int,
        filesystemFallback: Int,
        fs: Int,
        fsDuplicated: Int,
        merged: Int,
        timeMs: Long
    ) {
        emit(
            "enumerate mediaStore=$mediaStore filesystemFallback=$filesystemFallback " +
                "fs=$fs fsDuplicated=$fsDuplicated merged=$merged timeMs=$timeMs"
        )
    }

    /** Stage1 快速扫描结果。 */
    fun stage1(found: Int, cacheHits: Int, timeMs: Long) {
        emit("stage1 found=$found cacheHits=$cacheHits timeMs=$timeMs")
    }

    /** Stage2 标签补全结果。 */
    fun stage2(total: Int, enriched: Int, cacheHits: Int, failed: Int, timeMs: Long) {
        emit("stage2 total=$total enriched=$enriched cacheHits=$cacheHits failed=$failed timeMs=$timeMs")
    }

    /** 曲库入库结果（快速阶段 / 补全阶段 / 最终）。 */
    fun library(phase: String, songs: Int, generation: Long, detail: String = "") {
        emit("library phase=$phase songs=$songs generation=$generation${detail.appendDetail()}")
    }

    /** 扫描整体完成汇总。 */
    fun complete(total: Int, cacheHits: Int, enriched: Int, timeMs: Long, preserved: Boolean) {
        emit(
            "complete total=$total cacheHits=$cacheHits enriched=$enriched " +
                "timeMs=$timeMs preservedPrevious=$preserved"
        )
    }

    /** 失败与取消（用 WARNING 级，进入关键缓冲，不会被高频日志挤掉）。 */
    fun failed(phase: String, reason: String) {
        emit("failed phase=$phase reason=$reason", level = "WARNING")
    }

    private fun String.appendDetail(): String = if (isBlank()) "" else " detail=$this"
}
