package com.ella.music.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 扩展名 / MIME 判定规则测试。
 *
 * 重点覆盖 U 盘场景：大量无损文件被 ROM 报成 application/octet-stream，
 * 必须靠扩展名二次确认才能入库。
 */
class AudioMimeTest {

    @Test
    fun extensionIsLowerCasedAndDotless() {
        assertEquals("flac", AudioMime.extensionOf("Song.FLAC"))
        assertEquals("", AudioMime.extensionOf("no-extension"))
        assertEquals("mp3", AudioMime.extensionOf("a.b.c.mp3"))
    }

    @Test
    fun knownExtensionsMapToMime() {
        assertEquals("audio/flac", AudioMime.of("a.flac"))
        assertEquals("audio/mpeg", AudioMime.of("a.mp3"))
        assertEquals("audio/mp4", AudioMime.of("a.m4a"))
        assertEquals(AudioMime.OCTET_STREAM, AudioMime.of("a.txt"))
    }

    @Test
    fun losslessIsDecidedByExtensionNotMime() {
        // audio/mp4 同时承载 AAC（有损）与 ALAC（无损）
        assertFalse(AudioMime.isLossless("audio/mp4", "song.m4a"))
        assertTrue(AudioMime.isLossless("audio/mp4", "song.alac"))
        assertTrue(AudioMime.isLossless("audio/flac", "song.flac"))
        assertTrue(AudioMime.isLossless("application/octet-stream", "song.ape"))
        assertFalse(AudioMime.isLossless("audio/mpeg", "song.mp3"))
    }

    @Test
    fun videoIsDetectedByMimePrefixOrExtension() {
        assertTrue(AudioMime.isVideo("video/mp4", "clip.mp4"))
        assertFalse(AudioMime.isVideo("audio/mp4", "song.m4a"))
        assertTrue(AudioMime.isVideo("application/octet-stream", "clip.mkv"))
        assertFalse(AudioMime.isVideo("audio/flac", "song.flac"))
    }

    @Test
    fun octetStreamFallsBackToExtensionCheck() {
        // U 盘上的 flac / ape 大量被报成 octet-stream，不能因此丢掉整张无损专辑
        assertTrue(AudioMime.isAudioCandidate("application/octet-stream", "song.flac"))
        assertTrue(AudioMime.isAudioCandidate("application/octet-stream", "song.dsf"))
        assertFalse(AudioMime.isAudioCandidate("application/octet-stream", "cover.jpg"))
        assertTrue(AudioMime.isAudioCandidate("audio/flac", "song.flac"))
        assertFalse(AudioMime.isAudioCandidate("video/mp4", "clip.mp4"))
    }

    @Test
    fun audioExtensionsCoverCommonLosslessFormats() {
        assertTrue(AudioMime.audioExtensions.containsAll(listOf("flac", "ape", "wav", "dsf", "dff", "wv")))
        assertFalse(AudioMime.audioExtensions.contains("txt"))
    }
}
