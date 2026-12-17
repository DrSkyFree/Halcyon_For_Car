package com.ella.music.player

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.ella.music.data.model.Song

/**
 * Publishes notification/lock-screen metadata without mutating the wrapped playback position or
 * queue ordering. Bridge 4.0 lyric metadata is written to the real current MediaItem so external
 * clients can read its extras directly.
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

    private var notificationLyric: NotificationLyric? = null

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
        val currentItem = getPlayer().currentMediaItem ?: return state
        val song = currentItem.toSongFromMediaItemExtras() ?: return state
        val songKey = song.playbackStackKey()
        val baseMetadata = state.currentMetadata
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
        return state.buildUpon()
            .setPlaylist(state.timeline, state.currentTracks, presentationMetadata)
            .build()
    }
}