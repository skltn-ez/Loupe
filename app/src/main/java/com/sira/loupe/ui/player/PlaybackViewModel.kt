package com.sira.loupe.ui.player

import android.content.Context
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
    /** Keeps a new long edge of the miniplayer. */
    private val onResized: (Float) -> Unit,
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

    /** Long edge of the miniplayer in dp, inside Loupe and over other apps. */
    var miniEdge by mutableFloatStateOf(settings().miniEdge)

    fun saveMiniEdge() {
        if (miniEdge != settings().miniEdge) onResized(miniEdge)
    }

    /** The loaded video. */
    var current by mutableStateOf<MediaItem?>(null)
        private set

    /** Playing, or about to once it has loaded. */
    var wantsToPlay by mutableStateOf(false)
        private set

    /** In Android's floating window, over other apps. */
    var isFloating by mutableStateOf(false)

    /** On the way there. */
    var isStartingToFloat by mutableStateOf(false)

    /** Where the video is on screen. */
    var place by mutableStateOf<VideoPlace?>(null)

    /** In Loupe's own window over other apps, while Loupe itself is stopped. */
    var isInWindow by mutableStateOf(false)
        private set

    /** Goes up when the video comes back from that window, so that its page shows it again. */
    var returns by mutableIntStateOf(0)
        private set

    /** Another video was picked in that window, and the open viewer is still on the old one. */
    var hasMovedOutside = false
        private set

    /** Shows that window if it may; false leaves the video in Loupe. */
    var onLeave: (() -> Boolean)? = null
    var onReturn: (() -> Unit)? = null

    private var queue by mutableStateOf(VideoQueue())
    val hasNext by derivedStateOf { queue.neighbour(current?.contentUri, 1) != null }
    val hasPrevious by derivedStateOf { queue.neighbour(current?.contentUri, -1) != null }

    /** Set by the open viewer, which moves to the video it is given. */
    var onStep: ((MediaItem) -> Unit)? = null
    private var isStepping = false

    private var loadedSize by mutableStateOf<Size?>(null)
    private var owner: Any? = null
    private var resumeOnStart = false

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@PlaybackViewModel.isPlaying = isPlaying
        }

        override fun onEvents(player: Player, events: Player.Events) {
            wantsToPlay = player.playWhenReady && current != null &&
                player.playbackState != Player.STATE_ENDED &&
                player.playbackState != Player.STATE_IDLE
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

    fun isLoaded(item: MediaItem): Boolean = current?.contentUri == item.contentUri

    /**
     * Shows [item] in the viewer identified by [viewer]. A video coming back from
     * the miniplayer carries on untouched; anything else starts from the beginning.
     */
    fun openInViewer(item: MediaItem, viewer: Any, items: List<MediaItem>) {
        owner = viewer
        queue = VideoQueue.of(items)
        if (hasMovedOutside) {
            hasMovedOutside = false
            if (isLoaded(item)) return
        }
        val fromMini = mini?.item?.contentUri == item.contentUri
        mini = null
        if (fromMini) return
        load(item, play = settings().autoplay || isStepping)
        isStepping = false
    }

    private fun load(item: MediaItem, play: Boolean) {
        // Muting by hand lasts from video to video, so the setting only picks the start.
        if (current == null) applyMute(settings().startMuted)
        // The last video's page keeps its picture, and nothing of this one is drawn there.
        if (!isLoaded(item)) surface.release()
        current = item
        loadedSize = null
        applyLoop()
        player.setMediaItem(ExoMediaItem.fromUri(item.contentUri))
        player.prepare()
        player.playWhenReady = play
    }

    /** Plays the next video of the grid this one came from, or an earlier one with -1. */
    fun step(by: Int) {
        val target = queue.neighbour(current?.contentUri, by) ?: return
        val inMini = mini
        if (inMini != null) {
            load(target, play = true)
            mini = inMini.copy(item = target)
        } else if (isInWindow) {
            load(target, play = true)
            hasMovedOutside = true
        } else {
            val move = onStep ?: return
            isStepping = true
            move(target)
        }
    }

    fun minimize(video: MiniVideo) {
        setBoost(false)
        mini = video
    }

    /** Shape of [video]: the decoder's once known, until then what the library says. */
    fun shownAspect(video: MediaItem): Float {
        val size = displaySize(video)
        return when {
            size != null -> size.width / size.height
            video.width > 0 && video.height > 0 -> video.width.toFloat() / video.height
            else -> 16f / 9f
        }
    }

    /** Closed in the window over other apps. An open viewer keeps the video, paused. */
    fun closeOutside() {
        pause()
        if (mini != null) closeMini()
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
        hasMovedOutside = false
        current = null
        place = null
        wantsToPlay = false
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
        if (player.isPlaying) pause() else play()
    }

    fun play() {
        // Only reachable with looping off: play again from the start.
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.play()
    }

    fun pause() = player.pause()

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
        val player = exoPlayer ?: return
        if (wantsToPlay && onLeave?.invoke() == true) {
            isInWindow = true
            return
        }
        resumeOnStart = player.playWhenReady && current != null
        player.pause()
    }

    fun onAppStart() {
        if (isInWindow) {
            onReturn?.invoke()
            isInWindow = false
            returns++
        }
        if (resumeOnStart) exoPlayer?.play()
        resumeOnStart = false
    }

    override fun onCleared() {
        exoPlayer?.release()
        exoPlayer = null
    }
}
