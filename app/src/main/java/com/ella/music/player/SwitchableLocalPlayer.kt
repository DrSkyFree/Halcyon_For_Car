package com.ella.music.player

import androidx.annotation.OptIn
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

/**
 * Stable local-player identity so MediaSession, CastPlayer replacement and existing
 * MediaControllers never need to reconnect when the service rebuilds its player.
 */
@OptIn(UnstableApi::class)
internal class SwitchableLocalPlayer(initialPlayer: ExoPlayer) :
    ForwardingSimpleBasePlayer(initialPlayer) {

    val activePlayer: ExoPlayer
        get() = getPlayer() as ExoPlayer
}