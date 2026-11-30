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

    fun items(count: Int, locale: Locale = Locale.getDefault()): String =
        countLabel(count, "item", "items", locale)

    fun albums(count: Int, locale: Locale = Locale.getDefault()): String =
        countLabel(count, "album", "albums", locale)

    fun videos(count: Int, locale: Locale = Locale.getDefault()): String =
        countLabel(count, "video", "videos", locale)

    /** Pager position label, e.g. "3 / 2,341". */
    fun counter(current: Int, total: Int, locale: Locale = Locale.getDefault()): String {
        val formatted = NumberFormat.getIntegerInstance(locale)
        return "${formatted.format(current)} / ${formatted.format(total)}"
    }
}
