package com.ella.music.player

import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.ella.music.data.model.Song

/**
 * Publishes notification/lock-screen metadata and the audible crossfade item without mutating the
 * wrapped playback position or queue ordering. Bridge 4.0 lyric metadata is written to the real
 * current MediaItem so external clients can read its extras directly.
 *
 * The wrapped player remains the single source of truth for queue, position and duration. This
 * layer changes only the state snapshot observed by MediaSession clients.
 */
@OptIn(UnstableApi::class)
internal class SessionPresentationPlayer(
    player: Player
) : ForwardingSimpleBasePlayer(player) {
    private data class NotificationLyric(
        val songKey: String,
        val title: String,
        val secondaryText: String
    )

    private data class CrossfadePresentation(
        val targetIndex: Int,
        val startPositionMs: Long,
        val startedAtElapsedRealtimeMs: Long,
        val playbackSpeed: Float
    ) {
        fun currentPositionMs(): Long = startPositionMs +
            ((SystemClock.elapsedRealtime() - startedAtElapsedRealtimeMs) * playbackSpeed).toLong()
    }

    private var notificationLyric: NotificationLyric? = null
    private var crossfadePresentation: CrossfadePresentation? = null

    fun presentCrossfadeTarget(targetIndex: Int, positionMs: Long, playbackSpeed: Float) {
        val next = CrossfadePresentation(
            targetIndex = targetIndex,
            startPositionMs = positionMs.coerceAtLeast(0L),
            startedAtElapsedRealtimeMs = SystemClock.elapsedRealtime(),
            playbackSpeed = playbackSpeed.coerceAtLeast(0f)
        )
        crossfadePresentation = next
        invalidateState()
    }

    fun clearCrossfadePresentation() {
        if (crossfadePresentation == null) return
        crossfadePresentation = null
        invalidateState()
    }

    fun setNotificationLyric(songKey: String, title: String?, secondaryText: String?) {
        val next = title?.takeIf(String::isNotBlank)?.let {
            NotificationLyric(
                songKey = songKey,
                title = it,
                secondaryText = secondaryText.orEmpty()
            )
        }
        if (notificationLyric == next) return
        notificationLyric = next
        invalidateState()
    }

    fun clearNotificationLyric() {
        if (notificationLyric == null) return
        notificationLyric = null
        invalidateState()
    }

    override fun getState(): SimpleBasePlayer.State {
        val state = super.getState()
        val crossfade = crossfadePresentation
            ?.takeIf { it.targetIndex in 0 until state.timeline.windowCount }
        val currentItem = if (crossfade != null) {
            getPlayer().getMediaItemAt(crossfade.targetIndex)
        } else {
            getPlayer().currentMediaItem
        } ?: return state
        val song = currentItem.toSongFromMediaItemExtras() ?: return state
        val songKey = song.playbackStackKey()
        val baseMetadata = crossfade?.let { currentItem.mediaMetadata } ?: state.currentMetadata
        val metadataBuilder = baseMetadata.buildUpon()
        val extras = Bundle(baseMetadata.extras ?: currentItem.mediaMetadata.extras ?: Bundle.EMPTY).apply {
            markMetadataOnlyPatch(PATCH_REASON_SESSION_PRESENTATION)
        }

        // ColorOS Bridge treats TITLE/ARTIST/DISPLAY_* changes as track-identity updates.
        // Keep those fields on the real song while lyricInfo is the lock-screen lyric channel.
        notificationLyric
            ?.takeIf { it.songKey == songKey }
            ?.let { lyric ->
                val secondary = lyric.secondaryText.ifBlank { "${song.title} · ${song.artist}" }
                metadataBuilder
                    .setTitle(lyric.title)
                    .setDisplayTitle(lyric.title)
                    .setArtist(secondary)
                    .setSubtitle(secondary)
            }


        val presentationMetadata = metadataBuilder.setExtras(extras).build()
        val stateBuilder = state.buildUpon()
            .setPlaylist(state.timeline, state.currentTracks, presentationMetadata)
        if (crossfade != null) {
            // The incoming player is already the audible song. Present it immediately instead of
            // leaving clients on the outgoing item until the physical player handoff completes.
            stateBuilder
                .setCurrentMediaItemIndex(crossfade.targetIndex)
                .setContentPositionMs(crossfade.currentPositionMs())
                .setPlaybackState(Player.STATE_READY)
                .setIsLoading(false)
        }
        return stateBuilder.build()
    }
}
