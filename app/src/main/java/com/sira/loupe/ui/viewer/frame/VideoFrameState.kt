package com.sira.loupe.ui.viewer.frame

import android.graphics.Rect as AndroidRect
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import com.sira.loupe.data.FrameRect
import com.sira.loupe.data.FrameShape
import com.sira.loupe.data.LockedFrame
import com.sira.loupe.ui.player.VideoPlace
import com.sira.loupe.ui.theme.Motion
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomableContentTransformation

/** How one video is being shown. */
enum class FrameView {
    /** No frame is locked. */
    Free,

    /** Only the locked frame. */
    Locked,

    /** The whole video, with the locked frame outlined. */
    Whole,

    /** The frame is being set. */
    Editing,
}

/** One moment of the move between two [FrameView]s. */
@Immutable
internal data class FrameLook(
    val pose: Pose,
    /** 1 hides everything outside the frame. */
    val clip: Float,
    val frame: FrameRect,
    /** Darkness around the frame, and strength of the line on it. */
    val dim: Float,
    val outline: Float,
)

/** Frame lock of the video on one viewer page. [locked] is what was saved for it. */
@Stable
class VideoFrameState(
    locked: LockedFrame?,
    private val onSave: (LockedFrame?) -> Unit,
) {
    var locked by mutableStateOf(locked)
        private set
    var view by mutableStateOf(if (locked != null) FrameView.Locked else FrameView.Free)
        private set

    /** The frame being set, only while [FrameView.Editing]. */
    var draft by mutableStateOf<LockedFrame?>(null)
        private set

    private var aspect by mutableFloatStateOf(1f)
    private var page by mutableStateOf(Box4.Zero)
    private var density by mutableFloatStateOf(1f)

    private var from by mutableStateOf<FrameLook?>(null)
    private var progress by mutableFloatStateOf(1f)
    private var moving: Job? = null

    /** The fitted video on the page. */
    internal val video: Box4 get() = FrameMath.fitted(aspect, page.width, page.height)
    internal val isLaidOut: Boolean get() = page.width > 0f && page.height > 0f

    internal val look: FrameLook
        get() {
            val end = lookOf(view)
            val start = from
            val p = progress
            return if (start == null || p == 1f) end else mix(start, end, p)
        }

    internal fun layout(width: Float, height: Float, aspect: Float, density: Float) {
        page = Box4(0f, 0f, width, height)
        this.aspect = aspect
        this.density = density
    }

    /** Shape of the picture that zooming and panning should keep to. */
    internal val shownAspect: Float
        get() {
            val frame = locked
            return if (view == FrameView.Locked && frame != null) {
                FrameMath.shape(frame.rect, aspect)
            } else {
                aspect
            }
        }

    /** Where the picture is on the page, which fills the screen. */
    internal val placeOnPage: VideoPlace?
        get() {
            if (!isLaidOut) return null
            val box = FrameMath.fitted(shownAspect, page.width, page.height)
            return VideoPlace(
                AndroidRect(
                    box.left.roundToInt(),
                    box.top.roundToInt(),
                    (box.left + box.width).roundToInt(),
                    (box.top + box.height).roundToInt(),
                ),
                shownAspect,
            )
        }

    private fun lookOf(view: FrameView): FrameLook {
        val frame = (if (view == FrameView.Editing) draft else locked)?.rect ?: FrameRect.Whole
        return when (view) {
            FrameView.Free -> FrameLook(Pose.Fitted, clip = 0f, frame, dim = 0f, outline = 0f)
            FrameView.Whole -> FrameLook(Pose.Fitted, clip = 0f, frame, dim = 0f, outline = 0.9f)
            FrameView.Locked -> FrameLook(
                FrameMath.poseFor(frame, video, page), clip = 1f, frame, dim = 0f, outline = 0f,
            )
            FrameView.Editing -> FrameLook(
                FrameMath.poseFor(frame, video, editBox()),
                clip = 0f, frame, dim = EDIT_DIM, outline = 1f,
            )
        }
    }

    /** Room for the frame between the heading and the controls while it is being set. */
    private fun editBox(): Box4 {
        val top = page.height * 0.156f
        return Box4(
            left = page.width * 0.077f,
            top = top,
            width = page.width * 0.846f,
            height = page.height * 0.616f,
        )
    }

    /** Moves to how [change] leaves things, from whatever is on screen now. */
    private fun move(scope: CoroutineScope, change: () -> Unit) {
        val start = look
        moving?.cancel()
        change()
        if (!isLaidOut) return
        from = start
        progress = 0f
        moving = scope.launch {
            animate(0f, 1f, animationSpec = Motion.frame) { value, _ -> progress = value }
            progress = 1f
        }
    }

    /** Back to how the video opens, without a move. */
    internal fun reset() {
        moving?.cancel()
        progress = 1f
        draft = null
        view = if (locked != null) FrameView.Locked else FrameView.Free
    }

    fun toggleWhole(scope: CoroutineScope) = move(scope) {
        view = if (view == FrameView.Locked) FrameView.Whole else FrameView.Locked
    }

    /** Starts with the saved frame, or with [visible], the part that is on screen. */
    fun edit(scope: CoroutineScope, visible: FrameRect) = move(scope) {
        draft = locked
            ?: LockedFrame(visible, FrameShape.AsSeen, FrameMath.shape(visible, aspect))
        view = FrameView.Editing
    }

    fun setShape(scope: CoroutineScope, shape: FrameShape) = move(scope) {
        draft = draft?.let { frame ->
            val target = when (shape) {
                FrameShape.AsSeen -> frame.seenAspect
                FrameShape.Original -> aspect
                else -> shape.aspect ?: aspect
            }
            frame.copy(rect = FrameMath.reshape(frame.rect, target, aspect), shape = shape)
        }
    }

    internal fun drag(pan: Offset, zoom: Float) {
        val frame = draft ?: return
        moving?.cancel()
        progress = 1f
        val shown = FrameMath.posed(video, look.pose)
        val moved = FrameMath.move(frame.rect, pan.x / shown.width, pan.y / shown.height)
        draft = frame.copy(rect = if (zoom == 1f) moved else FrameMath.zoom(moved, zoom))
    }

    fun cancelEdit(scope: CoroutineScope) = move(scope) {
        draft = null
        view = if (locked != null) FrameView.Locked else FrameView.Free
    }

    fun lock(scope: CoroutineScope) = move(scope) {
        locked = draft
        draft = null
        view = FrameView.Locked
        onSave(locked)
    }

    fun unlock(scope: CoroutineScope) = move(scope) {
        locked = null
        view = FrameView.Free
        onSave(null)
    }

    /** The part of the video on the page while [zoom] has moved it further. */
    internal fun visible(zoom: ZoomableContentTransformation?): FrameRect {
        val onPage = FrameMath.visible(shown(zoom), page.width, page.height)
        val frame = locked
        return if (view == FrameView.Locked && frame != null) {
            FrameMath.overlap(onPage, frame.rect)
        } else {
            onPage
        }
    }

    /** Where the whole video is on the page, zoom included. */
    internal fun shown(zoom: ZoomableContentTransformation?): Box4 {
        val posed = FrameMath.posed(video, look.pose)
        if (zoom == null || !zoom.isSpecified) return posed
        val originX = zoom.transformOrigin.pivotFractionX * page.width
        val originY = zoom.transformOrigin.pivotFractionY * page.height
        return Box4(
            left = originX + (posed.left - originX) * zoom.scale.scaleX + zoom.offset.x,
            top = originY + (posed.top - originY) * zoom.scale.scaleY + zoom.offset.y,
            width = posed.width * zoom.scale.scaleX,
            height = posed.height * zoom.scale.scaleY,
        )
    }

    /** Scales and crops the video inside a page-sized box. */
    fun Modifier.framed(): Modifier = this
        .graphicsLayer {
            if (!isLaidOut) return@graphicsLayer
            val pose = look.pose
            scaleX = pose.scale
            scaleY = pose.scale
            translationX = pose.x
            translationY = pose.y
        }
        .drawWithContent {
            val look = look
            if (look.clip <= 0f || !isLaidOut) {
                drawContent()
                return@drawWithContent
            }
            val clip = look.clip.coerceAtMost(1f)
            val part = FrameMath.part(
                FrameRect(
                    x = look.frame.x * clip,
                    y = look.frame.y * clip,
                    width = lerp(1f, look.frame.width, clip),
                    height = lerp(1f, look.frame.height, clip),
                ),
                video,
            )
            clipRect(part.left, part.top, part.left + part.width, part.top + part.height) {
                this@drawWithContent.drawContent()
            }
        }

    /** Darkens what is outside the frame and draws a line on it, in page pixels. */
    internal fun DrawScope.drawFrame(zoom: ZoomableContentTransformation?) {
        if (!isLaidOut) return
        val look = look
        if (look.dim <= 0f && look.outline <= 0f) return
        val box = FrameMath.part(look.frame, shown(zoom))
        val rect = Rect(Offset(box.left, box.top), Size(box.width, box.height))
        if (look.dim > 0f) {
            clipRect(rect.left, rect.top, rect.right, rect.bottom, ClipOp.Difference) {
                drawRect(Color.Black, alpha = look.dim.coerceIn(0f, 1f))
            }
        }
        val line = 2f * density
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(rect.left - line / 2, rect.top - line / 2),
            size = Size(rect.width + line, rect.height + line),
            cornerRadius = CornerRadius(line),
            style = Stroke(line),
            alpha = look.outline.coerceIn(0f, 1f),
        )
    }

    private fun mix(a: FrameLook, b: FrameLook, p: Float) = FrameLook(
        pose = Pose(
            scale = lerp(a.pose.scale, b.pose.scale, p),
            x = lerp(a.pose.x, b.pose.x, p),
            y = lerp(a.pose.y, b.pose.y, p),
        ),
        clip = lerp(a.clip, b.clip, p),
        frame = FrameRect(
            x = lerp(a.frame.x, b.frame.x, p),
            y = lerp(a.frame.y, b.frame.y, p),
            width = lerp(a.frame.width, b.frame.width, p),
            height = lerp(a.frame.height, b.frame.height, p),
        ),
        dim = lerp(a.dim, b.dim, p),
        outline = lerp(a.outline, b.outline, p),
    )

    private companion object {
        const val EDIT_DIM = 0.62f
    }
}
