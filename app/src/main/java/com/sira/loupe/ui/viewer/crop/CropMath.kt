package com.sira.loupe.ui.viewer.crop

import androidx.compose.ui.util.lerp
import com.sira.loupe.data.PhotoCut
import com.sira.loupe.ui.viewer.frame.Box4
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Shapes a photo can be cropped to. [aspect] is null where it isn't fixed. */
enum class CropShape(val label: String, val aspect: Float?) {
    Free("Free", null),
    Original("Original", null),
    Square("1:1", 1f),
    Portrait("4:5", 4f / 5f),
    Wide("16:9", 16f / 9f),
}

/**
 * A crop and where it shows. The frame stays upright and the photo turns under it.
 *
 * [width] and [height] are the frame's size in photo pixels, as seen on screen. [x] and [y] are
 * its middle, from the photo's middle, along the photo's own sides. [angle] is how far the
 * photo is turned, clockwise. The frame's middle is at [screenX], [screenY], and [scale] is
 * screen pixels to a photo pixel.
 */
data class CropPose(
    val width: Float,
    val height: Float,
    val x: Float = 0f,
    val y: Float = 0f,
    val angle: Float = 0f,
    val screenX: Float = 0f,
    val screenY: Float = 0f,
    val scale: Float = 1f,
) {
    /** The frame on screen. */
    val frame: Box4
        get() = Box4(
            left = screenX - width * scale / 2,
            top = screenY - height * scale / 2,
            width = width * scale,
            height = height * scale,
        )
}

/** Geometry of cropping a photo of [photoWidth] by [photoHeight] pixels. */
class CropMath(private val photoWidth: Float, private val photoHeight: Float) {

    /** No side of a crop gets shorter than this, unless the photo is that small itself. */
    private val shortest = min(photoWidth, photoHeight) * MIN_SHARE

    /** Shrinks and moves the frame so that it has only photo in it. */
    fun fit(pose: CropPose): CropPose {
        val radians = pose.angle * PI / 180
        val cos = abs(cos(radians)).toFloat()
        val sin = abs(sin(radians)).toFloat()
        // Half the room the frame takes along each side of the photo.
        val reachX = (cos * pose.width + sin * pose.height) / 2
        val reachY = (sin * pose.width + cos * pose.height) / 2
        val shrink = minOf(1f, photoWidth / 2 / reachX, photoHeight / 2 / reachY)
        val freeX = max(0f, photoWidth / 2 - reachX * shrink)
        val freeY = max(0f, photoHeight / 2 - reachY * shrink)
        return pose.copy(
            width = pose.width * shrink,
            height = pose.height * shrink,
            x = pose.x.coerceIn(-freeX, freeX),
            y = pose.y.coerceIn(-freeY, freeY),
        )
    }

    /** The whole photo, fitted into [box]. */
    fun whole(box: Box4, angle: Float = 0f): CropPose =
        showIn(CropPose(photoWidth, photoHeight, angle = angle), box)

    /** The same crop, as large as it goes in the middle of [box]. */
    fun showIn(pose: CropPose, box: Box4): CropPose = pose.copy(
        screenX = box.centerX,
        screenY = box.centerY,
        scale = min(box.width / pose.width, box.height / pose.height),
    )

    /** Width and height of the largest frame of [aspect], or of the photo's own shape. */
    fun largest(aspect: Float?, sideways: Boolean): Pair<Float, Float> {
        val width = if (sideways) photoHeight else photoWidth
        val height = if (sideways) photoWidth else photoHeight
        return when {
            aspect == null -> width to height
            width / height > aspect -> height * aspect to height
            else -> width to width / aspect
        }
    }

    /** Width and height of [area] at [aspect], before it is fitted to the photo. */
    fun sizeOf(area: CropArea, aspect: Float): Pair<Float, Float> {
        val width = sqrt(area.width * area.height * aspect)
        return width to width / aspect
    }

    /** [area] at [aspect] and [angle], as large as it keeps its size and still fits the photo. */
    fun poseOf(area: CropArea, aspect: Float, angle: Float): CropPose {
        val (width, height) = sizeOf(area, aspect)
        return fit(CropPose(width = width, height = height, x = area.x, y = area.y, angle = angle))
    }

    /** Drags the photo under the frame by a distance on screen. */
    fun pan(pose: CropPose, dx: Float, dy: Float): CropPose {
        val (x, y) = alongPhoto(pose, dx, dy)
        return fit(pose.copy(x = pose.x - x, y = pose.y - y))
    }

    /** Zooms the photo by [factor] in the frame, around its middle. */
    fun zoom(pose: CropPose, factor: Float): CropPose {
        val smallest = min(1f, shortest / min(pose.width, pose.height))
        val share = max(1f / factor, smallest)
        return fit(pose.copy(width = pose.width * share, height = pose.height * share))
    }

    /**
     * Pulls a corner of [start] by a distance on screen while the photo and the opposite corner
     * stay put. [sideX] and [sideY] are -1 or 1 and say which corner. Stops at the photo's edge
     * and at [minSide] screen pixels. Keeps [aspect] if there is one.
     */
    fun pullCorner(
        start: CropPose,
        sideX: Int,
        sideY: Int,
        dx: Float,
        dy: Float,
        aspect: Float?,
        minSide: Float,
    ): CropPose {
        val least = max(minSide / start.scale, shortest)
        var width = max(min(least, start.width), start.width + sideX * dx / start.scale)
        var height = max(min(least, start.height), start.height + sideY * dy / start.scale)
        if (aspect != null) {
            width = max(width, height * aspect)
            height = width / aspect
        }
        fun pulled(share: Float): CropPose {
            val newWidth = lerp(start.width, width, share)
            val newHeight = lerp(start.height, height, share)
            val moveX = sideX * (newWidth - start.width) * start.scale / 2
            val moveY = sideY * (newHeight - start.height) * start.scale / 2
            val (x, y) = alongPhoto(start, moveX, moveY)
            return start.copy(
                width = newWidth,
                height = newHeight,
                x = start.x + x,
                y = start.y + y,
                screenX = start.screenX + moveX,
                screenY = start.screenY + moveY,
            )
        }
        val wanted = pulled(1f)
        if (isInside(wanted)) return wanted
        var inside = 0f
        var outside = 1f
        repeat(16) {
            val middle = (inside + outside) / 2
            if (isInside(pulled(middle))) inside = middle else outside = middle
        }
        return pulled(inside)
    }

    private fun isInside(pose: CropPose): Boolean {
        val fitted = fit(pose)
        val slack = SLACK * max(photoWidth, photoHeight)
        return abs(fitted.width - pose.width) < slack &&
            abs(fitted.height - pose.height) < slack &&
            abs(fitted.x - pose.x) < slack &&
            abs(fitted.y - pose.y) < slack
    }

    /** A distance on screen, in photo pixels along the photo's own sides. */
    private fun alongPhoto(pose: CropPose, dx: Float, dy: Float): Pair<Float, Float> {
        val radians = -pose.angle * PI / 180
        val cos = cos(radians).toFloat()
        val sin = sin(radians).toFloat()
        return (dx * cos - dy * sin) / pose.scale to (dx * sin + dy * cos) / pose.scale
    }

    /** True if saving would give more than the same photo again. */
    fun changes(pose: CropPose): Boolean =
        pose.angle % 360f != 0f ||
            pose.width < photoWidth * (1 - SLACK) ||
            pose.height < photoHeight * (1 - SLACK)

    /** What to cut out of the photo. Without a tilt it is whole pixels, so nothing gets softer. */
    fun cut(pose: CropPose): PhotoCut {
        if (pose.angle % 90f != 0f) {
            return PhotoCut(
                width = pose.width.toInt().coerceAtLeast(1),
                height = pose.height.toInt().coerceAtLeast(1),
                centerX = photoWidth / 2 + pose.x,
                centerY = photoHeight / 2 + pose.y,
                angle = pose.angle,
            )
        }
        val sideways = (pose.angle / 90f).roundToInt() % 2 != 0
        // Sizes along the photo's own sides.
        val width = wholePixels(if (sideways) pose.height else pose.width, photoWidth)
        val height = wholePixels(if (sideways) pose.width else pose.height, photoHeight)
        return PhotoCut(
            width = if (sideways) height else width,
            height = if (sideways) width else height,
            centerX = start(photoWidth / 2 + pose.x, width, photoWidth) + width / 2f,
            centerY = start(photoHeight / 2 + pose.y, height, photoHeight) + height / 2f,
            angle = pose.angle,
        )
    }

    private fun wholePixels(size: Float, whole: Float): Int =
        size.roundToInt().coerceIn(1, whole.toInt())

    private fun start(center: Float, size: Int, whole: Float): Int =
        (center - size / 2f).roundToInt().coerceIn(0, whole.toInt() - size)

    companion object {
        const val MAX_TILT = 45f

        private const val MIN_SHARE = 0.05f
        private const val SLACK = 0.0005f

        fun mix(from: CropPose, to: CropPose, share: Float) = CropPose(
            width = lerp(from.width, to.width, share),
            height = lerp(from.height, to.height, share),
            x = lerp(from.x, to.x, share),
            y = lerp(from.y, to.y, share),
            angle = lerp(from.angle, to.angle, share),
            screenX = lerp(from.screenX, to.screenX, share),
            screenY = lerp(from.screenY, to.screenY, share),
            scale = lerp(from.scale, to.scale, share),
        )
    }
}
