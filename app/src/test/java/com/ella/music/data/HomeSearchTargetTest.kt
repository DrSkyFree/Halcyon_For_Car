package com.ella.music.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 车机版裁剪（D-03/D-04）后，在线搜索（网易云 / 脚本插件）已下线，
 * 首页搜索目标一律回落到本地曲库。
 */
class HomeSearchTargetTest {
    @Test fun everySearchPreferenceFallsBackToTheLocalLibrary() {
        for (preference in listOf("local", "lx", "musicfree", "netease", "unknown", "")) {
            assertEquals("local", resolveHomeSearchTarget("local", preference))
        }
    }

    @Test fun remoteLibrarySourcesAlsoResolveToTheLocalLibrary() {
        for (library in listOf("local", "navidrome", "opensubsonic", "emby", "webdav", "netease")) {
            for (target in listOf("local", "lx", "musicfree", "netease")) {
                assertEquals("local", resolveHomeSearchTarget(library, target))
            }
        }
    }

    @Test fun unsetOrInvalidChoiceFallsBackToLocalLibrary() {
        assertEquals("local", resolveHomeSearchTarget("local", ""))
        assertEquals("local", resolveHomeSearchTarget("emby", "invalid"))
    }
}
