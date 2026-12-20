package com.ella.music.ui.player

import com.ella.music.data.model.LyricLine

/** Per-row visibility flags shared by the Apple Music lyrics view. */
internal data class MiniLyricLinePresentation(
    val showPrimaryText: Boolean,
    val showTranslation: Boolean,
    val showPronunciation: Boolean,
    val showBackgroundText: Boolean = false
)

internal fun LyricLine.hasMiniLyric(): Boolean {
    return !pronunciation.isNullOrBlank() ||
        text.takeIf { it.isNotBlank() && !it.isMusicSymbolOnly() } != null ||
        !translation.isNullOrBlank() ||
        backgroundText?.takeIf { it.isNotBlank() && !it.isMusicSymbolOnly() } != null ||
        !backgroundTranslation.isNullOrBlank()
}

internal fun String.isMusicSymbolOnly(): Boolean {
    val cleaned = trim()
    if (cleaned.isEmpty()) return true
    return cleaned.all { char ->
        char.isWhitespace() ||
            char in setOf('♪', '♫', '♬', '♩', '♭', '♮', '♯', '☆', '★', '·', '.', '。', '…')
    }
}
