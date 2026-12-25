package com.sira.loupe.ui.player

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.lifecycle.ViewModel
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.sira.loupe.data.MediaItem
import com.sira.loupe.settings.LoupeSettings

/** The video in the miniplayer, and where the viewer should reopen it. */
data class MiniVideo(val item: MediaItem, val source: String)

/**
 * Owns the app's single player. Scoped to the activity rather than the viewer,
 * so a video keeps playing while it moves between the viewer and the miniplayer.
 */
class PlaybackViewModel(
    private val appContext: Context,
    private val settings: () -> LoupeSettings,
) : ViewModel() {

    private var exoPlayer: ExoPlayer? = null
    val player: Player get() = exoPlayer ?: createPlayer().also { exoPlayer = it }

    internal val surface by lazy { VideoSurfaceController(player) }

    var mini by mutableStateOf<MiniVideo?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var muted by mutableStateOf(false)
        private set
    var speed by mutableStateOf(1f)
        private set

    /** True while the video is held for 2x. */
    var boosted by mutableStateOf(false)
        private set

    private var loadedUri by mutableStateOf<String?>(null)
    private var loadedSize by mutableStateOf<Size?>(null)
    private var owner: Any? = null
    private var resumeOnStart = false

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@PlaybackViewModel.isPlaying = isPlaying
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) = updateSize(videoSize)

        // A video as big as the one before it reports no change. Until its first frame is out,
        // the player still answers with the size of the one before.
        override fun onRenderedFirstFrame() {
            if (loadedSize == null) updateSize(player.videoSize)
        }

        override fun onPlayerError(error: PlaybackException) {
            if (mini != null) closeMini()
        }
    }

    private fun updateSize(size: VideoSize) {
        if (size.width > 0 && size.height > 0) {
            loadedSize = Size(size.width * size.pixelWidthHeightRatio, size.height.toFloat())
        }
    }

    private fun createPlayer(): ExoPlayer = ExoPlayer.Builder(appContext).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        setHandleAudioBecomingNoisy(true)
        addListener(listener)
    }

    /**
     * Shown size of [item] as reported by the decoder, rotation applied. Null until
     * known: MediaStore can report portrait videos with width and height swapped.
     */
    fun displaySize(item: MediaItem): Size? = loadedSize.takeIf { isLoaded(item) }

    fun isLoaded(item: MediaItem): Boolean = loadedUri == item.contentUri

    /**
     * Shows [item] in the viewer identified by [viewer]. A video coming back from
     * the miniplayer carries on untouched; anything else starts from the beginning.
     */
    fun openInViewer(item: MediaItem, viewer: Any) {
        owner = viewer
        val fromMini = mini?.item?.contentUri == item.contentUri
        mini = null
        if (fromMini) return
        // Muting by hand lasts from video to video, so the setting only picks the start.
        if (loadedUri == null) applyMute(settings().startMuted)
        // The last video's page keeps its picture, and nothing of this one is drawn there.
        if (!isLoaded(item)) surface.release()
        loadedUri = item.contentUri
        loadedSize = null
        applyLoop()
        player.setMediaItem(ExoMediaItem.fromUri(item.contentUri))
        player.prepare()
        player.playWhenReady = settings().autoplay
    }

    fun minimize(video: MiniVideo) {
        setBoost(false)
        mini = video
    }

    fun closeMini() {
        mini = null
        unload()
    }

    /** Stops playback when its viewer goes away, unless the video moved elsewhere. */
    fun onViewerClosed(viewer: Any) {
        if (owner !== viewer) return
        owner = null
        if (mini == null) unload()
    }

    private fun unload() {
        loadedUri = null
        loadedSize = null
        boosted = false
        speed = 1f
        exoPlayer?.run {
            stop()
            clearMediaItems()
            setPlaybackSpeed(1f)
        }
    }

    fun togglePlay() {
        if (player.isPlaying) {
            player.pause()
        } else {
            // Only reachable with looping off: play again from the start.
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            player.play()
        }
    }

    fun skip(deltaMs: Long) {
        player.seekTo(
            PlaybackMath.skipTarget(player.currentPosition, deltaMs, player.duration),
        )
    }

    fun toggleMute() = applyMute(!muted)

    private fun applyMute(mute: Boolean) {
        muted = mute
        player.volume = if (mute) 0f else 1f
    }

    /** Picks up the loop setting, also for a video already in the miniplayer. */
    fun applyLoop() {
        exoPlayer?.repeatMode =
            if (settings().loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    fun cycleSpeed() {
        speed = PlaybackMath.nextSpeed(speed)
        applySpeed()
    }

    fun setBoost(on: Boolean) {
        if (boosted == on) return
        boosted = on
        applySpeed()
    }

    private fun applySpeed() {
        exoPlayer?.setPlaybackSpeed(if (boosted) PlaybackMath.HOLD_SPEED else speed)
    }

    /** Pause in background, resume where it left off on return. */
    fun onAppStop() {
        val current = exoPlayer ?: return
        resumeOnStart = current.playWhenReady && loadedUri != null
        current.pause()
    }

    fun onAppStart() {
        if (resumeOnStart) exoPlayer?.play()
        resumeOnStart = false
    }

    override fun onCleared() {
        exoPlayer?.release()
        exoPlayer = null
    }
}
