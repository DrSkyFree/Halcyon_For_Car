package com.ella.music.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 挂载点识别与卷指纹规则测试。
 *
 * 车机 ROM 挂载点命名极不统一，这里逐个固定住识别范围，避免以后被「收紧正则」误伤。
 */
class StorageMountRulesTest {

    @Test
    fun candidateMountNamesAreRecognized() {
        assertTrue(StorageMountRules.isCandidateMountName("1A2B-3C4D"))
        assertTrue(StorageMountRules.isCandidateMountName("1234"))
        assertTrue(StorageMountRules.isCandidateMountName("ABCD"))
        assertTrue(StorageMountRules.isCandidateMountName("12345678"))
        assertTrue(StorageMountRules.isCandidateMountName("usb0"))
        assertTrue(StorageMountRules.isCandidateMountName("udisk0"))
        assertTrue(StorageMountRules.isCandidateMountName("udisk"))
        assertTrue(StorageMountRules.isCandidateMountName("disk1"))
        assertTrue(StorageMountRules.isCandidateMountName("sdcard0"))
        assertTrue(StorageMountRules.isCandidateMountName("sdcard"))
    }

    @Test
    fun nonMountDirectoryNamesAreRejected() {
        assertFalse(StorageMountRules.isCandidateMountName("emulated"))
        assertFalse(StorageMountRules.isCandidateMountName("self"))
        assertFalse(StorageMountRules.isCandidateMountName("Music"))
        assertFalse(StorageMountRules.isCandidateMountName("container"))
        assertFalse(StorageMountRules.isCandidateMountName("usb"))
        assertFalse(StorageMountRules.isCandidateMountName(""))
    }

    @Test
    fun internalMountPathsAreExcluded() {
        assertTrue(StorageMountRules.isInternalMountPath("/storage/emulated/0"))
        assertTrue(StorageMountRules.isInternalMountPath("/storage/emulated/0/Music"))
        assertTrue(StorageMountRules.isInternalMountPath("/storage/self/primary"))
        assertFalse(StorageMountRules.isInternalMountPath("/storage/1A2B-3C4D"))
    }

    @Test
    fun fingerprintChangesWhenChildCountOrMtimeChanges() {
        val base = StorageMountRules.volumeFingerprint(1_000L, 5)
        assertEquals(base, StorageMountRules.volumeFingerprint(1_000L, 5))
        assertTrue(base != StorageMountRules.volumeFingerprint(1_000L, 6))
        assertTrue(base != StorageMountRules.volumeFingerprint(2_000L, 5))
    }

    @Test
    fun combinedFingerprintDependsOnEveryInput() {
        val a = StorageMountRules.combineFingerprints(listOf(1L, 2L))
        val b = StorageMountRules.combineFingerprints(listOf(2L, 1L))
        assertTrue(a != b)
        assertEquals(a, StorageMountRules.combineFingerprints(listOf(1L, 2L)))
    }

    @Test
    fun fingerprintDiffReportsMountedEjectedAndChangedVolumes() {
        val previous = mapOf("/storage/AAA" to 1L, "/storage/BBB" to 2L)
        val current = mapOf("/storage/BBB" to 3L, "/storage/CCC" to 4L)

        val diff = StorageMountRules.diffVolumeFingerprints(previous, current)

        assertEquals(listOf("/storage/CCC"), diff.mounted)
        assertEquals(listOf("/storage/AAA"), diff.ejected)
        assertEquals(listOf("/storage/BBB"), diff.changed)
    }
}
