package com.sira.loupe.ui.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.graphics.Bitmap
import android.net.Uri
import android.util.Size
import androidx.media3.common.C
import androidx.media3.common.Player
import com.sira.loupe.R
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.loadFileFacts
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Android's own media controls in the notification shade, while a video floats over other apps.
 * Android draws them from the session: a seek bar, previous, play and next.
 */
class MediaControls(
    private val context: Context,
    private val playback: PlaybackViewModel,
    private val scope: CoroutineScope,
) {
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private var session: MediaSession? = null
    private var player: Player? = null
    private var described: MediaItem? = null
    private var title: String? = null
    private var picture: Bitmap? = null
    private var describing: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = update()
    }

    fun show() {
        if (session != null) return
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Video playing", NotificationManager.IMPORTANCE_LOW),
        )
        session = MediaSession(context, "Loupe").apply {
            setCallback(callback)
            isActive = true
        }
        player = playback.player.also { it.addListener(listener) }
        update()
    }

    fun hide() {
        val current = session ?: return
        session = null
        player?.removeListener(listener)
        player = null
        describing?.cancel()
        described = null
        title = null
        picture = null
        PlaybackService.hide(context)
        current.release()
    }

    private val callback = object : MediaSession.Callback() {
        override fun onPlay() = playback.play()
        override fun onPause() = playback.pause()
        override fun onStop() = playback.pause()
        override fun onSeekTo(pos: Long) = playback.player.seekTo(pos)
        override fun onSkipToNext() = playback.step(1)
        override fun onSkipToPrevious() = playback.step(-1)
    }

    private fun update() {
        val session = session ?: return
        val video = playback.current
        if (video == null) {
            hide()
            return
        }
        if (video.contentUri != described?.contentUri) describe(video)
        session.setPlaybackState(playbackState())
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title ?: "Video")
                .putBitmap(MediaMetadata.METADATA_KEY_ART, picture)
                .apply {
                    val duration = playback.player.duration
                    if (duration != C.TIME_UNSET) {
                        putLong(MediaMetadata.METADATA_KEY_DURATION, duration)
                    }
                }
                .build(),
        )
        post(session)
    }

    private fun playbackState(): PlaybackState {
        val player = playback.player
        var actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SEEK_TO
        if (playback.hasNext) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
        if (playback.hasPrevious) actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        val state = when {
            !playback.wantsToPlay -> PlaybackState.STATE_PAUSED
            player.playbackState == Player.STATE_BUFFERING -> PlaybackState.STATE_BUFFERING
            else -> PlaybackState.STATE_PLAYING
        }
        return PlaybackState.Builder()
            .setActions(actions)
            .setState(state, player.currentPosition, player.playbackParameters.speed)
            .build()
    }

    /** Name and picture of the video. The controls show without them until they are read. */
    private fun describe(video: MediaItem) {
        described = video
        title = null
        picture = null
        describing?.cancel()
        describing = scope.launch {
            val name = loadFileFacts(context, video.contentUri).name
            val thumbnail = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.loadThumbnail(
                        Uri.parse(video.contentUri), Size(PICTURE_SIDE, PICTURE_SIDE), null,
                    )
                } catch (_: IOException) {
                    null
                } catch (_: RuntimeException) {
                    null
                }
            }
            title = name?.substringBeforeLast('.')
            picture = thumbnail
            update()
        }
    }

    private fun post(session: MediaSession) {
        // The same intent as the launcher's, so that it returns to the open Loupe.
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        PlaybackService.show(
            context,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_play)
                .setContentTitle(title ?: "Video")
                .setContentIntent(open)
                .setOngoing(playback.wantsToPlay)
                .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken))
                .build(),
        )
    }

    private companion object {
        const val CHANNEL = "playback"
        const val PICTURE_SIDE = 512
    }
}
