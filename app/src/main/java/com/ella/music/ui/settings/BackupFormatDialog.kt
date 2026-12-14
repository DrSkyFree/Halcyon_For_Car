package com.ella.music.ui.settings

import com.ella.music.data.PlaybackHistoryTransferFormat

internal enum class PlaybackExportFormat {
    Halcyon,
    PrismMusic,
    ConeMusic,
    LunaBeat,
    RawsMusic;

    fun transferFormat(): PlaybackHistoryTransferFormat = when (this) {
        Halcyon -> PlaybackHistoryTransferFormat.HALCYON
        PrismMusic -> PlaybackHistoryTransferFormat.PRISM_MUSIC
        ConeMusic -> PlaybackHistoryTransferFormat.CONE_MUSIC
        LunaBeat -> PlaybackHistoryTransferFormat.LUNA_BEAT
        RawsMusic -> PlaybackHistoryTransferFormat.RAWS_MUSIC
    }

    fun suggestedFileName(timestamp: Long = System.currentTimeMillis()): String = when (this) {
        Halcyon -> "halcyon-listening-history_$timestamp.json"
        PrismMusic -> "prism-listening-sessions_$timestamp.json"
        ConeMusic -> "cone-history_$timestamp.zip"
        LunaBeat -> "LunaBeat_$timestamp.zip"
        RawsMusic -> "rawsmusic_backup_$timestamp.json"
    }
}
