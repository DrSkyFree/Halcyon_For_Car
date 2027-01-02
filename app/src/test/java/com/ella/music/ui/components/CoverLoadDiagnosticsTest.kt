package com.ella.music.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 封面加载埋点。
 *
 * 「封面闪一下」只可能来自 Coil 这条路：交给 Coil 解码时，
 * 解码完成前画面上是没有图的。位图直画则不存在这个空档。
 */
class CoverLoadDiagnosticsTest {

    @Test
    fun coilPathHasBlankWindow() {
        assertTrue(CoverLoadDiagnostics.hasBlankWindow(viaCoil = true))
    }

    @Test
    fun bitmapPathHasNoBlankWindow() {
        assertFalse(CoverLoadDiagnostics.hasBlankWindow(viaCoil = false))
    }

    @Test
    fun requestAndDecodedArePairedWithElapsedCost() {
        val key = "song-a"
        CoverLoadDiagnostics.recordRequest(key = key, viaCoil = true, sizePx = 512)
        CoverLoadDiagnostics.recordDecoded(key = key, viaCoil = true)
        val text = CoverLoadDiagnostics.exportText()
        assertTrue(text.contains("request"))
        assertTrue(text.contains("via=coil"))
        assertTrue(text.contains("decoded"))
        assertTrue(text.contains("cost="))
    }

    @Test
    fun bitmapPathIsRecordedDistinctly() {
        val key = "song-b"
        CoverLoadDiagnostics.recordRequest(key = key, viaCoil = false, sizePx = 512)
        CoverLoadDiagnostics.recordDecoded(key = key, viaCoil = false)
        val text = CoverLoadDiagnostics.exportText()
        assertTrue(text.contains("via=bitmap"))
    }

    @Test
    fun exportStartsWithSummarySoVerdictIsImmediate() {
        CoverLoadDiagnostics.recordRequest(key = "song-c", viaCoil = false, sizePx = 256)
        CoverLoadDiagnostics.recordDecoded(key = "song-c", viaCoil = false)
        CoverLoadDiagnostics.recordFailed(key = "song-d", reason = "decode failed")
        val text = CoverLoadDiagnostics.exportText()
        assertTrue(text, text.startsWith("判定: 汇总:"))
        assertTrue(text.contains("失败=1"))
        assertTrue(text.contains("bitmap="))
    }
}
