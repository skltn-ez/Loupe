package com.sira.loupe.ui.viewer.frame

import androidx.compose.ui.util.lerp
import com.sira.loupe.data.FrameRect
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A rectangle in screen pixels. */
data class Box4(val left: Float, val top: Float, val width: Float, val height: Float) {
    val centerX: Float get() = left + width / 2
    val centerY: Float get() = top + height / 2

    companion object {
        val Zero = Box4(0f, 0f, 0f, 0f)
    }
}

/** How far a fitted, centered video is scaled and moved, measured from the page's center. */
data class Pose(val scale: Float, val x: Float, val y: Float) {
    companion object {
        val Fitted = Pose(1f, 0f, 0f)
    }
}

/** Geometry of the video frame lock. Frames are parts of the video, from 0 to 1. */
object FrameMath {

    /** A frame shows at least this much of the video's width. */
    private const val MIN_SHARE = 1f / 6f

    /** Where a video of shape [aspect] sits when it fits a page. */
    fun fitted(aspect: Float, pageWidth: Float, pageHeight: Float): Box4 {
        val width = min(pageWidth, pageHeight * aspect)
        val height = width / aspect
        return Box4((pageWidth - width) / 2, (pageHeight - height) / 2, width, height)
    }

    /** Where a picture of shape [aspect] sits when it covers [box] all over. */
    fun covering(aspect: Float, box: Box4): Box4 {
        val width = max(box.width, box.height * aspect)
        val height = width / aspect
        return Box4(box.centerX - width / 2, box.centerY - height / 2, width, height)
    }

    fun mix(from: Box4, to: Box4, share: Float) = Box4(
        left = lerp(from.left, to.left, share),
        top = lerp(from.top, to.top, share),
        width = lerp(from.width, to.width, share),
        height = lerp(from.height, to.height, share),
    )

    /** The pose that fits [frame] inside [target]. */
    fun poseFor(frame: FrameRect, video: Box4, target: Box4): Pose {
        val scale = min(
            target.width / (frame.width * video.width),
            target.height / (frame.height * video.height),
        )
        return Pose(
            scale = scale,
            x = target.centerX - video.centerX -
                (frame.x + frame.width / 2 - 0.5f) * video.width * scale,
            y = target.centerY - video.centerY -
                (frame.y + frame.height / 2 - 0.5f) * video.height * scale,
        )
    }

    /** Where the whole video lands on the page. */
    fun posed(video: Box4, pose: Pose): Box4 {
        val width = video.width * pose.scale
        val height = video.height * pose.scale
        return Box4(
            left = video.centerX + pose.x - width / 2,
            top = video.centerY + pose.y - height / 2,
            width = width,
            height = height,
        )
    }

    /** Where [frame] lands when the whole video is at [shown]. */
    fun part(frame: FrameRect, shown: Box4): Box4 = Box4(
        left = shown.left + frame.x * shown.width,
        top = shown.top + frame.y * shown.height,
        width = frame.width * shown.width,
        height = frame.height * shown.height,
    )

    /** The part of a video at [shown] that is on the page. */
    fun visible(shown: Box4, pageWidth: Float, pageHeight: Float): FrameRect {
        if (shown.width <= 0f || shown.height <= 0f) return FrameRect.Whole
        val left = (-shown.left / shown.width).coerceIn(0f, 1f)
        val top = (-shown.top / shown.height).coerceIn(0f, 1f)
        val right = ((pageWidth - shown.left) / shown.width).coerceIn(0f, 1f)
        val bottom = ((pageHeight - shown.top) / shown.height).coerceIn(0f, 1f)
        if (right <= left || bottom <= top) return FrameRect.Whole
        return FrameRect(left, top, right - left, bottom - top)
    }

    fun overlap(a: FrameRect, b: FrameRect): FrameRect {
        val left = maxOf(a.x, b.x)
        val top = maxOf(a.y, b.y)
        val right = minOf(a.x + a.width, b.x + b.width)
        val bottom = minOf(a.y + a.height, b.y + b.height)
        return if (right <= left || bottom <= top) b else FrameRect(left, top, right - left, bottom - top)
    }

    /** Shape of [frame] as seen, in a video of shape [aspect]. */
    fun shape(frame: FrameRect, aspect: Float): Float = frame.width * aspect / frame.height

    /** Same middle and about the same area, in the new [shape]. */
    fun reshape(frame: FrameRect, shape: Float, aspect: Float): FrameRect {
        // The shape in the video's own 0 to 1 units.
        val ratio = shape / aspect
        var width = min(sqrt(frame.width * frame.height * ratio), 1f)
        var height = width / ratio
        if (height > 1f) {
            height = 1f
            width = ratio
        }
        return inside(
            FrameRect(
                x = frame.x + (frame.width - width) / 2,
                y = frame.y + (frame.height - height) / 2,
                width = width,
                height = height,
            ),
        )
    }

    /** Moves the video under the frame by a share of its size, so the frame goes the other way. */
    fun move(frame: FrameRect, dx: Float, dy: Float): FrameRect =
        inside(frame.copy(x = frame.x - dx, y = frame.y - dy))

    /** Zooms the video in the frame by [factor] around its middle. */
    fun zoom(frame: FrameRect, factor: Float): FrameRect {
        val largest = min(1f / frame.width, 1f / frame.height)
        val smallest = min(MIN_SHARE / frame.width, 1f)
        val share = (1f / factor).coerceIn(smallest, largest.coerceAtLeast(smallest))
        val width = frame.width * share
        val height = frame.height * share
        return inside(
            FrameRect(
                x = frame.x + (frame.width - width) / 2,
                y = frame.y + (frame.height - height) / 2,
                width = width,
                height = height,
            ),
        )
    }

    /** Shrinks and shifts [frame] so that it lies within the video. */
    fun inside(frame: FrameRect): FrameRect {
        val shrink = minOf(1f, 1f / frame.width, 1f / frame.height)
        val width = frame.width * shrink
        val height = frame.height * shrink
        return FrameRect(
            x = frame.x.coerceIn(0f, (1f - width).coerceAtLeast(0f)),
            y = frame.y.coerceIn(0f, (1f - height).coerceAtLeast(0f)),
            width = width,
            height = height,
        )
    }
}
