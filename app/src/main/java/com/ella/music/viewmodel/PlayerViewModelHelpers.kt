package com.ella.music.viewmodel

import com.ella.music.data.SettingsManager
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey

internal fun replayGainPrefetchSongs(
    playlist: List<Song>,
    currentSong: Song,
    count: Int
): List<Song> {
    if (playlist.isEmpty() || count <= 0) return emptyList()
    val currentKey = currentSong.playlistIdentityKey()
    val currentIndex = playlist.indexOfFirst { it.playlistIdentityKey() == currentKey }
    if (currentIndex < 0) return emptyList()
    return (1..count.coerceAtMost(playlist.lastIndex))
        .map { offset -> playlist[(currentIndex + offset) % playlist.size] }
        .filterNot { it.playlistIdentityKey() == currentKey }
        .distinctBy { it.playlistIdentityKey() }
}

internal fun shouldReplayFromPreviousButton(
    manualSeekAfterPreviousButton: Boolean,
    previousButtonAction: Int,
    currentPositionMs: Long
): Boolean =
    !manualSeekAfterPreviousButton &&
        previousButtonAction == SettingsManager.PREVIOUS_BUTTON_REPLAY_CURRENT &&
        currentPositionMs >= SettingsManager.PREVIOUS_REPLAY_THRESHOLD_MS
