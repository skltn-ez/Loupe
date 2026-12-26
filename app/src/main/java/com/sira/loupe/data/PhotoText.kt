package com.sira.loupe.data

import java.net.URI
import java.net.URISyntaxException
import kotlin.math.hypot

/** A point in a photo, in pixels. */
data class Spot(val x: Float, val y: Float) {
    fun distanceTo(other: Spot): Float = hypot(x - other.x, y - other.y)
}

/**
 * Four corners around something in a photo, clockwise from the top left as you would read it.
 * On a tilted or turned photo they are tilted or turned too.
 */
data class Quad(val topLeft: Spot, val topRight: Spot, val bottomRight: Spot, val bottomLeft: Spot) {
    val corners: List<Spot> get() = listOf(topLeft, topRight, bottomRight, bottomLeft)

    fun contains(spot: Spot): Boolean {
        val sides = corners.indices.map { i ->
            val a = corners[i]
            val b = corners[(i + 1) % 4]
            (b.x - a.x) * (spot.y - a.y) - (b.y - a.y) * (spot.x - a.x)
        }
        return sides.all { it >= 0f } || sides.all { it <= 0f }
    }

    /** 0 inside, otherwise how far it is to the nearest side. */
    fun distanceTo(spot: Spot): Float {
        if (contains(spot)) return 0f
        return corners.indices.minOf { i -> toLine(spot, corners[i], corners[(i + 1) % 4]) }
    }

    private fun toLine(spot: Spot, a: Spot, b: Spot): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val length = dx * dx + dy * dy
        if (length == 0f) return spot.distanceTo(a)
        val along = (((spot.x - a.x) * dx + (spot.y - a.y) * dy) / length).coerceIn(0f, 1f)
        return spot.distanceTo(Spot(a.x + along * dx, a.y + along * dy))
    }
}

/** A word in a photo. Words with the same [line] number stand on one line. */
data class PhotoWord(val text: String, val quad: Quad, val line: Int)

/** A QR code in a photo and what it says. */
data class PhotoCode(val text: String, val quad: Quad) {
    /** The web address it holds, or null when it holds something else. */
    val link: String? get() = webLink(text)

    /** The Wi-Fi network it lets a phone join, or null when it holds something else. */
    val wifi: WifiLogin? get() = WifiLogin.parse(text)

    companion object {
        /** Only plain web addresses, with nothing hidden in them. */
        fun webLink(text: String): String? {
            val link = text.trim()
            if (link.any { it.isWhitespace() || it.isISOControl() || it.category == CharCategory.FORMAT }) {
                return null
            }
            val scheme = link.substringBefore("://", missingDelimiterValue = "").lowercase()
            if (scheme != "http" && scheme != "https") return null
            val address = scheme + link.substring(scheme.length)
            return try {
                address.takeIf { !URI(it).rawAuthority.isNullOrEmpty() }
            } catch (_: URISyntaxException) {
                null
            }
        }
    }
}

/** What could be read in a photo of [width] by [height] pixels, with its words in reading order. */
class PhotoText(
    val width: Int,
    val height: Int,
    val words: List<PhotoWord>,
    val codes: List<PhotoCode>,
) {
    /** The QR code at [spot], or at most [reach] away from it. */
    fun codeAt(spot: Spot, reach: Float): PhotoCode? =
        codes.minByOrNull { it.quad.distanceTo(spot) }?.takeIf { it.quad.distanceTo(spot) <= reach }

    /** Index of the word at [spot], or at most [reach] away from it. */
    fun wordAt(spot: Spot, reach: Float = Float.MAX_VALUE): Int? =
        words.indices.minByOrNull { words[it].quad.distanceTo(spot) }
            ?.takeIf { words[it].quad.distanceTo(spot) <= reach }

    /** The words in [range], with the photo's own line breaks. */
    fun textOf(range: IntRange): String = buildString {
        for (i in range) {
            if (i > range.first) append(if (words[i].line == words[i - 1].line) ' ' else '\n')
            append(words[i].text)
        }
    }

    /** One shape for each line that [range] touches, from its first chosen word to its last. */
    fun shapesOf(range: IntRange): List<Quad> =
        range.groupBy { words[it].line }.values.map { line ->
            val first = words[line.first()].quad
            val last = words[line.last()].quad
            Quad(first.topLeft, last.topRight, last.bottomRight, first.bottomLeft)
        }

    companion object {
        private val Devanagari = '\u0900'..'\u097F'

        /**
         * Of the same photo read twice, for the Latin and for the Devanagari alphabet. The
         * second also knows Latin letters, but reads them less well.
         */
        fun better(latin: List<PhotoWord>, devanagari: List<PhotoWord>): List<PhotoWord> {
            val letters = devanagari.sumOf { word -> word.text.count { it in Devanagari } }
            return if (latin.isEmpty() || letters >= MIN_LETTERS) devanagari else latin
        }

        /** Fewer are more likely a misread mark than Devanagari. */
        private const val MIN_LETTERS = 3
    }
}
