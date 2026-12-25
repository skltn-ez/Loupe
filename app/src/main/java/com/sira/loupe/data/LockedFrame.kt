package com.sira.loupe.data

import android.content.SharedPreferences
import androidx.core.content.edit

/** Part of a video, as shares of its width and height from 0 to 1. */
data class FrameRect(val x: Float, val y: Float, val width: Float, val height: Float) {
    companion object {
        val Whole = FrameRect(0f, 0f, 1f, 1f)
    }
}

/** Shapes a video's frame can take. [aspect] is null where it depends on the video. */
enum class FrameShape(val label: String, val aspect: Float?) {
    AsSeen("As seen", null),
    Original("Original", null),
    Square("1:1", 1f),
    Portrait("4:5", 4f / 5f),
    Wide("16:9", 16f / 9f),
}

/** The part of one video that Loupe shows when it opens. The file itself never changes. */
data class LockedFrame(
    val rect: FrameRect,
    val shape: FrameShape,
    /** Width over height of what was on screen when the frame was made, for "As seen". */
    val seenAspect: Float,
)

/** Text form of a [LockedFrame]. */
object LockedFrameCodec {

    fun encode(frame: LockedFrame): String = with(frame) {
        listOf(rect.x, rect.y, rect.width, rect.height, shape.name, seenAspect).joinToString(",")
    }

    /** Null for anything that isn't a usable frame. */
    fun decode(text: String): LockedFrame? {
        val parts = text.split(",")
        if (parts.size != 6) return null
        val (x, y, width, height) = parts.take(4).map { it.toFloatOrNull() ?: return null }
        val shape = FrameShape.entries.firstOrNull { it.name == parts[4] } ?: return null
        val seen = parts[5].toFloatOrNull() ?: return null
        val usable = x >= 0f && y >= 0f && width > 0f && height > 0f && seen > 0f &&
            x + width <= 1f + SLACK && y + height <= 1f + SLACK
        return if (usable) LockedFrame(FrameRect(x, y, width, height), shape, seen) else null
    }

    private const val SLACK = 0.001f
}

/** Remembers the locked frame of each video by its [Favorites.keyFor]. */
class FrameStore(private val prefs: SharedPreferences) {

    fun get(key: Long): LockedFrame? =
        prefs.getString(key.toString(), null)?.let(LockedFrameCodec::decode)

    fun set(key: Long, frame: LockedFrame?) = prefs.edit {
        if (frame == null) {
            remove(key.toString())
        } else {
            putString(key.toString(), LockedFrameCodec.encode(frame))
        }
    }
}
