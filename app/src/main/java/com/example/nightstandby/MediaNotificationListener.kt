package com.example.nightstandby

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService

class MediaNotificationListener : NotificationListenerService() {

    companion object {
        var activeController: MediaController? = null
        var onMetadataChanged: ((title: String, artist: String, isPlaying: Boolean) -> Unit)? = null
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            notifyState()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            notifyState()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            val mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val component = ComponentName(this, MediaNotificationListener::class.java)

            val controllers = mediaSessionManager.getActiveSessions(component)
            if (controllers.isNotEmpty()) {
                bindController(controllers[0])
            }

            mediaSessionManager.addOnActiveSessionsChangedListener({ activeSessions ->
                if (!activeSessions.isNullOrEmpty()) {
                    bindController(activeSessions[0])
                }
            }, component)
        } catch (_: Exception) {}
    }

    private fun bindController(controller: MediaController) {
        activeController?.unregisterCallback(callback)
        activeController = controller
        activeController?.registerCallback(callback)
        notifyState()
    }

    private fun notifyState() {
        val meta = activeController?.metadata
        val state = activeController?.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Музыка на паузе"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "—"
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING

        onMetadataChanged?.invoke(title, artist, isPlaying)
    }
}
