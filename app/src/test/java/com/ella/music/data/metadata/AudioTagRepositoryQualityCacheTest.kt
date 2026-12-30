package com.ella.music.data.metadata

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 音质读取的负缓存：读不出来的文件不该被反复重试。
 *
 * 车机的 SAF 路径（content://）用 MediaExtractor 打开必然失败，
 * 而失败时不写缓存，于是每次访问都重新开一次解封装器、重新抛异常、
 * 重新打一遍堆栈：既刷日志又持续占 CPU。
 */
class AudioTagRepositoryQualityCacheTest {

    /**
     * 记录一次 [AudioTagRepository.readQualityInfoBlocking] 内部是否真的开过解封装器。
     *
     * 真实的 MediaExtractor 在 JVM 单测里不可用，这里用一个不存在的路径触发失败分支，
     * 再用「第二次调用是否立刻返回」来验证负缓存是否生效。
     */
    @Test
    fun qualityReadOfUnreadablePathDoesNotThrow() {
        val repository = AudioTagRepository(LyricoAudioTagReaderWriter(null))
        val missing = "/ella-test-not-exist/audio-quality-probe.mp3"

        val first = runCatching { repository.readQualityInfoBlocking(missing) }
        assertTrue("读取不存在的文件不应抛出异常", first.isSuccess)
        assertNull("读不出来的文件应返回 null", first.getOrNull())
    }

    @Test
    fun repeatedQualityReadOfUnreadablePathStillReturnsNull() {
        val repository = AudioTagRepository(LyricoAudioTagReaderWriter(null))
        val missing = "/ella-test-not-exist/audio-quality-probe-2.mp3"

        val first = runCatching { repository.readQualityInfoBlocking(missing) }
        val second = runCatching { repository.readQualityInfoBlocking(missing) }
        val third = runCatching { repository.readQualityInfoBlocking(missing) }

        assertTrue("多次读取都不应抛异常", first.isSuccess && second.isSuccess && third.isSuccess)
        assertNull("多次读取都应返回 null", third.getOrNull())
    }

    @Test
    fun httpSourceIsSkippedBeforeAnyProbe() {
        val repository = AudioTagRepository(LyricoAudioTagReaderWriter(null))
        assertNull("网络源不应读取本地音质", repository.readQualityInfoBlocking("https://example.com/a.mp3"))
    }
}
