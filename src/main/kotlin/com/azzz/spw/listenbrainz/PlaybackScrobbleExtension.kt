package com.azzz.spw.listenbrainz

import com.xuncorp.spw.workshop.api.PlaybackExtensionPoint
import org.pf4j.Extension

@Extension
class PlaybackScrobbleExtension : PlaybackExtensionPoint {

    override fun onStateChanged(state: PlaybackExtensionPoint.State) {
        when (state) {
            PlaybackExtensionPoint.State.Ready -> MainPlugin.controller?.onPlay()
            PlaybackExtensionPoint.State.Ended -> MainPlugin.controller?.onTrackEnded()
            else -> Unit
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
            MainPlugin.controller?.onPlay()
        }
    }

    override fun onPositionUpdated(position: Long) {
        MainPlugin.controller?.onPosition(position)
    }
}
