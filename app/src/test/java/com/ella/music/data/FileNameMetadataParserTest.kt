package com.ella.music.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 文件名解析的纯函数测试：没有内嵌标签的 U 盘歌曲靠它归类。
 */
class FileNameMetadataParserTest {

    @Test
    fun artistFirstSplitsSingerAndTitle() {
        val parsed = FileNameMetadataParser.parse("周华健 - 漂洋过海来看你.mp3", FileNameParseMode.ARTIST_FIRST)
        assertEquals("周华健", parsed.artist)
        assertEquals("漂洋过海来看你", parsed.title)
    }

    @Test
    fun titleFirstSwapsSingerAndTitle() {
        val parsed = FileNameMetadataParser.parse("满江红 - 赫童.mp3", FileNameParseMode.TITLE_FIRST)
        assertEquals("赫童", parsed.artist)
        assertEquals("满江红", parsed.title)
    }

    @Test
    fun offModeKeepsWholeFileNameAsTitle() {
        val parsed = FileNameMetadataParser.parse("周华健 - 漂洋过海来看你.mp3", FileNameParseMode.OFF)
        assertEquals("", parsed.artist)
        assertEquals("周华健 - 漂洋过海来看你", parsed.title)
    }

    @Test
    fun fileNameWithoutSeparatorHasNoArtist() {
        val parsed = FileNameMetadataParser.parse("稻香.flac", FileNameParseMode.ARTIST_FIRST)
        assertEquals("", parsed.artist)
        assertEquals("稻香", parsed.title)
    }

    @Test
    fun trackNumberSideIsNotTreatedAsArtist() {
        val parsed = FileNameMetadataParser.parse("01 - 稻香.mp3", FileNameParseMode.ARTIST_FIRST)
        assertEquals("", parsed.artist)
        assertEquals("01 - 稻香", parsed.title)
    }

    @Test
    fun extensionIsStrippedOnlyOnce() {
        val parsed = FileNameMetadataParser.parse("A - B.C.D.mp3", FileNameParseMode.ARTIST_FIRST)
        assertEquals("A", parsed.artist)
        assertEquals("B.C.D", parsed.title)
    }

    @Test
    fun blankFileNameYieldsBlankTitle() {
        val parsed = FileNameMetadataParser.parse("   ", FileNameParseMode.ARTIST_FIRST)
        assertEquals("", parsed.artist)
        assertEquals("", parsed.title)
    }

    @Test
    fun unknownOrdinalFallsBackToArtistFirst() {
        assertEquals(FileNameParseMode.ARTIST_FIRST, FileNameParseMode.fromOrdinal(99))
        assertEquals(FileNameParseMode.OFF, FileNameParseMode.fromOrdinal(0))
        assertEquals(FileNameParseMode.TITLE_FIRST, FileNameParseMode.fromOrdinal(2))
    }

    @Test
    fun variantsExposeBothParseOrders() {
        val variants = FileNameMetadataParser.variants("周华健 - 漂洋过海来看你.mp3")
        assertEquals("周华健", variants.artistByMode[FileNameParseMode.ARTIST_FIRST])
        assertEquals("漂洋过海来看你", variants.artistByMode[FileNameParseMode.TITLE_FIRST])
        assertEquals("漂洋过海来看你", variants.titleByMode[FileNameParseMode.ARTIST_FIRST])
        assertEquals("周华健", variants.titleByMode[FileNameParseMode.TITLE_FIRST])
        assertEquals("", variants.artistByMode[FileNameParseMode.OFF])
    }

    @Test
    fun valueFromAnotherOrderIsStale() {
        val variants = FileNameMetadataParser.variants("周华健 - 漂洋过海来看你.mp3")
        assertTrue(
            FileNameMetadataParser.isStaleDerivedValue(
                "周华健",
                FileNameParseMode.TITLE_FIRST,
                variants.artistByMode
            )
        )
        assertFalse(
            FileNameMetadataParser.isStaleDerivedValue(
                "周华健",
                FileNameParseMode.ARTIST_FIRST,
                variants.artistByMode
            )
        )
        assertFalse(
            FileNameMetadataParser.isStaleDerivedValue(
                "Unknown Artist",
                FileNameParseMode.TITLE_FIRST,
                variants.artistByMode
            )
        )
        assertFalse(
            FileNameMetadataParser.isStaleDerivedValue(
                "",
                FileNameParseMode.TITLE_FIRST,
                variants.artistByMode
            )
        )
    }

    @Test
    fun switchingToOffInvalidatesParsedValues() {
        val variants = FileNameMetadataParser.variants("周华健 - 漂洋过海来看你.mp3")
        assertTrue(
            FileNameMetadataParser.isStaleDerivedValue("周华健", FileNameParseMode.OFF, variants.artistByMode)
        )
        assertTrue(
            FileNameMetadataParser.isStaleDerivedValue("漂洋过海来看你", FileNameParseMode.OFF, variants.artistByMode)
        )
        assertTrue(
            FileNameMetadataParser.isStaleDerivedValue("周华健", FileNameParseMode.OFF, variants.titleByMode)
        )
        assertTrue(
            FileNameMetadataParser.isStaleDerivedValue("漂洋过海来看你", FileNameParseMode.OFF, variants.titleByMode)
        )
    }

    @Test
    fun fileNameWithoutSeparatorHasNoStaleValue() {
        val variants = FileNameMetadataParser.variants("稻香.flac")
        assertFalse(
            FileNameMetadataParser.isStaleDerivedValue("稻香", FileNameParseMode.TITLE_FIRST, variants.artistByMode)
        )
    }
}
