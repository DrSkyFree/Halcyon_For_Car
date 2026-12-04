package com.ella.music.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 跨通道去重键测试。
 *
 * 同一个物理文件在 MediaStore / 直读 / SAF 三条通道里的形态完全不同，
 * 只有「卷 id + 卷内相对路径」能稳定地把它们认成同一个文件。
 */
class DedupKeysTest {

    @Test
    fun absolutePathYieldsAbsoluteAndVolumeAlias() {
        val aliases = DedupKeys.aliasesForPath("/storage/emulated/0/Music/a.mp3")

        assertTrue(aliases.contains("abs:/storage/emulated/0/music/a.mp3"))
        assertTrue(aliases.contains("vol:primary:music/a.mp3"))
    }

    @Test
    fun usbAbsolutePathYieldsVolumeAlias() {
        val aliases = DedupKeys.aliasesForPath("/storage/1A2B-3C4D/Music/a.flac")

        assertTrue(aliases.contains("vol:1a2b-3c4d:music/a.flac"))
    }

    @Test
    fun directAndSafChannelsShareTheVolumeAlias() {
        val direct = DedupKeys.aliases(
            volumeIds = listOf("1A2B-3C4D"),
            relativePath = "Music/a.flac",
            path = "/storage/1A2B-3C4D/Music/a.flac"
        )
        val saf = DedupKeys.aliases(
            volumeIds = listOf("1A2B-3C4D"),
            relativePath = "Music/a.flac",
            path = "content://com.android.externalstorage.documents/document/1A2B-3C4D%3AMusic%2Fa.flac"
        )

        assertTrue(direct.intersect(saf).isNotEmpty())
    }

    @Test
    fun contentUriKeepsUriAlias() {
        val aliases = DedupKeys.aliasesForPath("content://provider/document/primary%3AMusic%2Fa.mp3")

        assertTrue(aliases.contains("uri:content://provider/document/primary%3amusic%2fa.mp3"))
    }

    @Test
    fun volumeAndRelativePathAreDerivedFromKnownMounts() {
        assertEquals(
            "primary" to "Music/a.mp3",
            volumeIdAndRelativeFromAbsolutePath("/storage/emulated/0/Music/a.mp3")
        )
        assertEquals(
            "primary" to "Music/a.mp3",
            volumeIdAndRelativeFromAbsolutePath("/storage/self/primary/Music/a.mp3")
        )
        assertEquals(
            "1A2B-3C4D" to "Music/a.flac",
            volumeIdAndRelativeFromAbsolutePath("/storage/1A2B-3C4D/Music/a.flac")
        )
        assertEquals(
            "ABCD" to "Music/a.flac",
            volumeIdAndRelativeFromAbsolutePath("/mnt/media_rw/ABCD/Music/a.flac")
        )
        assertEquals(null, volumeIdAndRelativeFromAbsolutePath("/data/local/tmp/a.flac"))
    }

    @Test
    fun normalizedPathKeyLowerCasesAndUsesForwardSlashes() {
        assertEquals("/storage/emulated/0/music/a.flac", normalizedPathKey("/storage\\emulated\\0\\Music\\A.FLAC"))
    }
}
