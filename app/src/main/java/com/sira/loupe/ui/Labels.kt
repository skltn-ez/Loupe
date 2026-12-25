package com.sira.loupe.ui

import java.text.NumberFormat
import java.util.Locale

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

    /** Header while picking items, e.g. "3 selected". */
    fun selected(count: Int, locale: Locale = Locale.getDefault()): String =
        "${count(count, locale)} selected"

    /** Time left in the trash, e.g. "12 days"; "Today" on the last one. */
    fun daysLeft(days: Int, locale: Locale = Locale.getDefault()): String =
        if (days <= 0) "Today" else countLabel(days, "day", "days", locale)

    fun albums(count: Int, locale: Locale = Locale.getDefault()): String =
        countLabel(count, "album", "albums", locale)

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
}
