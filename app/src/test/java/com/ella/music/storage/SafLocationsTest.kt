package com.ella.music.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SAF 授权有效性校验的纯逻辑测试。
 *
 * 覆盖三件事：
 * - 授权是否覆盖目标 URI（决定「授权已失效」的判定）；
 * - documentId 解析（决定列表里显示的目录名）；
 * - 目录去重键（决定重新授权后会不会留下两条同一目录的记录）。
 */
class SafLocationsTest {

    private val usbTree =
        "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3AMusic"
    private val usbDocument =
        "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3AMusic/document/1A2B-3C4D%3AMusic%2Fa.mp3"

    @Test
    fun identicalUriMatches() {
        assertTrue(SafUriMatcher.matches(usbTree, usbTree))
    }

    @Test
    fun grantedTreeCoversDocumentUnderIt() {
        assertTrue(SafUriMatcher.matches(usbTree, usbDocument))
    }

    @Test
    fun otherTreeDoesNotMatch() {
        val otherTree =
            "content://com.android.externalstorage.documents/tree/9F8E-7D6C%3AMusic"
        assertFalse(SafUriMatcher.matches(otherTree, usbTree))
    }

    @Test
    fun similarPrefixIsNotTreatedAsAuthorized() {
        // 只是前缀相同、并非 tree 授权，不能算已授权。
        assertFalse(
            SafUriMatcher.matches(
                "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3AMusic",
                "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3AMusic2"
            )
        )
    }

    @Test
    fun documentGrantDoesNotCoverAnotherDocument() {
        assertFalse(SafUriMatcher.matches(usbDocument, usbTree))
    }

    @Test
    fun treeUriDetection() {
        assertTrue(SafUriMatcher.isTreeUri(usbTree))
        assertFalse(SafUriMatcher.isTreeUri(usbDocument))
        assertFalse(SafUriMatcher.isTreeUri("content://media/external/audio/media/12"))
    }

    @Test
    fun documentIdIsDecodedForTreeAndDocument() {
        assertEquals("1A2B-3C4D:Music", SafUriMatcher.documentIdOf(usbTree))
        assertEquals("1A2B-3C4D:Music", SafUriMatcher.documentIdOf(usbDocument))
        assertNull(SafUriMatcher.documentIdOf("content://media/external/audio/media/12"))
    }

    @Test
    fun percentDecodingKeepsPlainText() {
        assertEquals("primary:Music", SafUriMatcher.percentDecode("primary%3AMusic"))
        assertEquals("plain", SafUriMatcher.percentDecode("plain"))
        assertEquals("100%", SafUriMatcher.percentDecode("100%"))
    }

    @Test
    fun folderKeyIgnoresVolumeUuid() {
        // 换 U 盘后卷 UUID 会变，但同一个目录的卷内路径不变。
        val otherVolume =
            "content://com.android.externalstorage.documents/tree/9F8E-7D6C%3AMusic"
        assertEquals(
            SafUriMatcher.folderKey(usbTree),
            SafUriMatcher.folderKey(otherVolume)
        )
    }

    @Test
    fun folderKeyDistinguishesDifferentFolders() {
        val otherFolder =
            "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3APodcast"
        assertEquals("music", SafUriMatcher.folderKey(usbTree))
        assertEquals("podcast", SafUriMatcher.folderKey(otherFolder))
    }

    @Test
    fun folderKeyIsNullForNonSafUri() {
        assertNull(SafUriMatcher.folderKey("content://media/external/audio/media/12"))
    }

    @Test
    fun dedupeKeepsLatestAuthorizationOfSameFolder() {
        val otherVolume =
            "content://com.android.externalstorage.documents/tree/9F8E-7D6C%3AMusic"
        val merged = SafUriMatcher.dedupeByFolder(listOf(usbTree, otherVolume))

        assertEquals(listOf(otherVolume), merged)
    }

    @Test
    fun dedupeKeepsDifferentFolders() {
        val otherFolder =
            "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3APodcast"
        val merged = SafUriMatcher.dedupeByFolder(listOf(usbTree, otherFolder))

        assertEquals(listOf(usbTree, otherFolder), merged)
    }

    @Test
    fun dedupeKeepsNonSafUris() {
        val plain = "content://media/external/audio/media/12"
        val merged = SafUriMatcher.dedupeByFolder(listOf(usbTree, plain, plain))

        assertEquals(listOf(usbTree, plain, plain), merged)
    }
}
