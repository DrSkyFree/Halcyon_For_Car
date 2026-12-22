package com.ella.music.data

import org.junit.Assert.assertFalse
import org.junit.Test

/** 车机默认关闭自动扫描，避免后台扫描把 CPU 与滑动流畅度一起拖垮。 */
class LibraryAutoScanDefaultsTest {
    @Test fun automaticScanningIsOffByDefault() {
        assertFalse(SettingsManager.DEFAULT_COLD_START_AUTO_SCAN)
        assertFalse(SettingsManager.DEFAULT_LIBRARY_PULL_REFRESH_SCAN)
        assertFalse(SettingsManager.DEFAULT_LIBRARY_USB_MOUNT_AUTO_SCAN)
    }
}
