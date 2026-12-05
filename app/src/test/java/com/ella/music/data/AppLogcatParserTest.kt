package com.ella.music.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLogcatParserTest {
    @Test
    fun parsesThreadTimeAndContinuationLines() {
        val dump = """
            08-29 18:15:38.326 12899 12954 D EllaPlaybackTiming: artwork load start
            java.io.IOException: boom
	            at com.ella.music.Foo.bar(Foo.kt:1)
            08-29 18:15:38.400 12899 12954 E PlayerError: Playback failed
        """.trimIndent()

        val entries = AppLogcatParser.parseDump(dump, "12899")
        assertEquals(2, entries.size)
        assertEquals("DEBUG", entries[0].level)
        assertEquals("EllaPlaybackTiming", entries[0].tag)
        assertEquals("artwork load start", entries[0].message)
        assertTrue(entries[0].detail.orEmpty().contains("IOException"))
        assertEquals("ERROR", entries[1].level)
        assertEquals("PlayerError", entries[1].tag)
    }
}
