package com.sira.loupe.data

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * What was chosen for one item while cleaning up. [size] and [modifiedAt] tell its file from
 * another one that Android later gives the same id.
 */
data class Decision(val keep: Boolean, val size: Long?, val modifiedAt: Long?)

/** Items split by what was chosen for them, each in the order they came in. */
data class Piles(
    val waiting: List<MediaItem> = emptyList(),
    val toTrash: List<MediaItem> = emptyList(),
    val kept: List<MediaItem> = emptyList(),
)

/** Pure logic of cleaning up: going through items one by one, to keep or to trash. */
object CleanUp {

    fun decision(item: MediaItem, keep: Boolean) =
        Decision(keep, item.file?.size, item.file?.modifiedAt)

    /** [decisions] are by [Favorites.keyFor]. One made for another file, or before an edit, doesn't count. */
    fun split(items: List<MediaItem>, decisions: Map<Long, Decision>): Piles {
        val waiting = mutableListOf<MediaItem>()
        val toTrash = mutableListOf<MediaItem>()
        val kept = mutableListOf<MediaItem>()
        for (item in items) {
            val made = decisions[Favorites.keyFor(item)]
            when {
                made == null || made != decision(item, made.keep) -> waiting += item
                made.keep -> kept += item
                else -> toTrash += item
            }
        }
        return Piles(waiting, toTrash, kept)
    }

    fun encode(decision: Decision): String =
        listOf(if (decision.keep) KEEP else TRASH, decision.size, decision.modifiedAt)
            .joinToString(",") { it?.toString().orEmpty() }

    /** Null for anything that isn't a decision. */
    fun decode(text: String): Decision? {
        val parts = text.split(",")
        if (parts.size != 3 || parts[0] !in setOf(KEEP, TRASH)) return null
        return Decision(parts[0] == KEEP, parts[1].toLongOrNull(), parts[2].toLongOrNull())
    }

    private const val KEEP = "keep"
    private const val TRASH = "trash"
}

/** Remembers the [Decision] for each item, so that cleaning up goes on where it stopped. */
class DecisionStore(private val prefs: SharedPreferences) {

    fun load(): Map<Long, Decision> = buildMap {
        for ((key, value) in prefs.all) {
            put(key.toLongOrNull() ?: continue, (value as? String)?.let(CleanUp::decode) ?: continue)
        }
    }

    fun set(key: Long, decision: Decision) =
        prefs.edit { putString(key.toString(), CleanUp.encode(decision)) }

    fun remove(keys: Collection<Long>) = prefs.edit { keys.forEach { remove(it.toString()) } }
}
