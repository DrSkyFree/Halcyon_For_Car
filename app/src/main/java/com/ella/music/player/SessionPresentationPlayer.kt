package com.ella.music.player

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi

/**
 * Publishes metadata-only patches without mutating the wrapped playback position or queue
 * ordering.
 *
 * The wrapped player remains the single source of truth for queue, position and duration. This
 * layer changes only the state snapshot observed by MediaSession clients.
 */
@OptIn(UnstableApi::class)
internal class SessionPresentationPlayer(
    player: Player
) : ForwardingSimpleBasePlayer(player) {

    override fun getState(): SimpleBasePlayer.State {
        val state = super.getState()
        val currentItem = getPlayer().currentMediaItem ?: return state
        val baseMetadata = state.currentMetadata
        val metadataBuilder = baseMetadata.buildUpon()
        val extras = Bundle(baseMetadata.extras ?: currentItem.mediaMetadata.extras ?: Bundle.EMPTY).apply {
            markMetadataOnlyPatch(PATCH_REASON_SESSION_PRESENTATION)
        }

        val presentationMetadata = metadataBuilder.setExtras(extras).build()
        return state.buildUpon()
            .setPlaylist(state.timeline, state.currentTracks, presentationMetadata)
            .build()
    }
}
