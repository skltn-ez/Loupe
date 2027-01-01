package com.sira.loupe.ui

import com.sira.loupe.data.MediaItem
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** Locale-aware count labels, e.g. "1 item", "0 videos", "2,341 items". */
object Labels {

    fun countLabel(
        count: Int,
        singular: String,
        plural: String,
        locale: Locale = Locale.getDefault(),
    ): String {
        val formatted = NumberFormat.getIntegerInstance(locale).format(count)
        return "$formatted ${if (count == 1) singular else plural}"
    }

    /** Bare count, e.g. "2,341". */
    fun count(count: Int, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getIntegerInstance(locale).format(count)

    fun items(count: Int, locale: Locale = Locale.getDefault()): String =
        countLabel(count, "item", "items", locale)

    fun photos(count: Int, locale: Locale = Locale.getDefault()): String =
        countLabel(count, "photo", "photos", locale)

    /** What a grid holds, e.g. "12 photos, 1 video". */
    fun summary(items: List<MediaItem>, locale: Locale = Locale.getDefault()): String {
        val videos = items.count { it.isVideo }
        val photos = items.size - videos
        return listOfNotNull(
            photos(photos, locale).takeIf { photos > 0 || videos == 0 },
            videos(videos, locale).takeIf { videos > 0 },
        ).joinToString(", ")
    }

    /** Header while picking items, e.g. "3 selected". */
    fun selected(count: Int, locale: Locale = Locale.getDefault()): String =
        "${count(count, locale)} selected"

    /** Result of a merge, e.g. "118 items moved to Camera, 2 couldn't be moved". */
    fun moved(
        moved: Int,
        failed: Int,
        album: String,
        locale: Locale = Locale.getDefault(),
    ): String = when {
        moved == 0 -> "Couldn't move anything"
        failed == 0 -> "${items(moved, locale)} moved to $album"
        else -> "${items(moved, locale)} moved to $album, ${count(failed, locale)} couldn't be moved"
    }

    /** Merge confirmation, e.g. "120 items move into Camera. The other albums disappear. This can't be undone." */
    fun mergeNote(
        count: Int,
        album: String,
        albums: Int,
        locale: Locale = Locale.getDefault(),
    ): String {
        val verb = if (count == 1) "moves" else "move"
        val other = if (albums == 2) "The other album disappears." else "The other albums disappear."
        return "${items(count, locale)} $verb into $album. $other This can't be undone."
    }

    /** Time left in the trash, e.g. "12 days"; "Today" once it is due. */
    fun daysLeft(days: Int, locale: Locale = Locale.getDefault()): String =
        if (days <= 0) "Today" else countLabel(days, "day", "days", locale)

    fun albums(count: Int, locale: Locale = Locale.getDefault()): String =
        countLabel(count, "album", "albums", locale)

    /** What is left out of Pictures and Videos, e.g. "3 hidden from Pictures and Videos". */
    fun hiddenAlbums(count: Int, locale: Locale = Locale.getDefault()): String =
        if (count == 0) "All show in Pictures and Videos" else "${count(count, locale)} hidden from Pictures and Videos"

    fun videos(count: Int, locale: Locale = Locale.getDefault()): String =
        countLabel(count, "video", "videos", locale)

    /** Pager position label, e.g. "3 / 2,341". */
    fun counter(current: Int, total: Int, locale: Locale = Locale.getDefault()): String {
        val formatted = NumberFormat.getIntegerInstance(locale)
        return "${formatted.format(current)} / ${formatted.format(total)}"
    }

    /** Zoom badge, e.g. "2.5×"; null at ~1x so the badge stays hidden. */
    fun zoomBadge(scale: Float): String? {
        if (scale <= 1.01f) return null
        val rounded = kotlin.math.round(scale * 10f) / 10f
        val isWhole = kotlin.math.abs(rounded - rounded.toInt()) < 0.05f
        val number = if (isWhole) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
        return "$number×"
    }

    /** Picture size in pixels, e.g. "4032 × 3024". */
    fun pixels(width: Int, height: Int): String = "$width × $height"

    /** File size the way the phone's own apps count it, e.g. "3.1 MB", "840 KB". */
    fun fileSize(bytes: Long, locale: Locale = Locale.getDefault()): String {
        val units = listOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 999.5 && unit < units.lastIndex) {
            value /= 1000
            unit++
        }
        val number = if (unit >= 2 && value < 99.95) {
            String.format(locale, "%.1f", value)
        } else {
            String.format(locale, "%.0f", value)
        }
        return "$number ${units[unit]}"
    }
}
