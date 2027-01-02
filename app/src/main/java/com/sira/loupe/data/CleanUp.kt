package com.sira.loupe.data

import android.content.SharedPreferences
import androidx.core.content.edit

/** What was chosen for one item while cleaning up: keep it, trash it, or move it to an album. */
sealed interface Choice {
    data object Keep : Choice
    data object Trash : Choice
    data class Move(val to: FolderPlace) : Choice
}

/**
 * What was chosen for one item while cleaning up. The rest tells its file from another one that
 * Android later gives the same id, and finds it again under a new one. [name] and [folder] are
 * null in decisions from before Loupe kept them.
 */
data class Decision(
    val choice: Choice,
    val size: Long?,
    val modifiedAt: Long?,
    val name: String? = null,
    val folder: Long? = null,
)

/** Items split by what was chosen for them, each in the order they came in. */
data class Piles(
    val waiting: List<MediaItem> = emptyList(),
    val toTrash: List<MediaItem> = emptyList(),
    val kept: List<MediaItem> = emptyList(),
    val toMove: Map<FolderPlace, List<MediaItem>> = emptyMap(),
)

/** Pure logic of cleaning up: going through items one by one, to keep, trash or move. */
object CleanUp {

    fun decision(item: MediaItem, choice: Choice) =
        Decision(choice, item.file?.size, item.file?.modifiedAt, item.file?.name, item.file?.folder)

    /**
     * [items] in a random order that depends only on [seed] and each item itself. So with the same
     * seed they keep their places when the library is read again, whatever was added or removed.
     */
    fun shuffle(items: List<MediaItem>, seed: Long): List<MediaItem> =
        items.map { it to scramble(Favorites.keyFor(it) xor seed) }
            .sortedBy { (_, rank) -> rank }
            .map { (item, _) -> item }

    /** SplitMix64's last step: spreads numbers that are close together over the whole range. */
    private fun scramble(number: Long): Long {
        var n = number
        n = (n xor (n ushr 30)) * -0x40a7b892e31b1a47L
        n = (n xor (n ushr 27)) * -0x6b2fb644ecceee15L
        return n xor (n ushr 31)
    }

    /**
     * Whether [made] was made for [item], given that the ids are the same. An edited file is still
     * the same one, but one marked for deleting is asked about again when it was edited since.
     */
    private fun holds(made: Decision, item: MediaItem): Boolean {
        val file = item.file ?: return true
        if (made.size == null || made.modifiedAt == null) return true
        if (made.size == file.size && made.modifiedAt == file.modifiedAt) return true
        return made.name == file.name && made.folder == file.folder && made.choice != Choice.Trash
    }

    /**
     * [decisions] brought up to date with [library], which is everything Loupe can see. When Android
     * builds its media list anew, files get new ids; decisions follow files that have the very same
     * size and time. Those that match nothing stay as they are: a memory card may only be out.
     */
    fun follow(decisions: Map<Long, Decision>, library: List<MediaItem>): Map<Long, Decision> {
        val byKey = library.associateBy { Favorites.keyFor(it) }
        val held = HashMap<Long, Decision>()
        val lost = HashMap<Long, Decision>()
        for ((key, made) in decisions) {
            val item = byKey[key]
            if (item != null && holds(made, item)) {
                held[key] = if (item.file == null) made else decision(item, made.choice)
            } else {
                lost[key] = made
            }
        }
        if (lost.isEmpty()) return held

        val free = library.filter { it.file != null && Favorites.keyFor(it) !in held }
            .groupBy { Triple(it.file?.size, it.file?.modifiedAt, it.isVideo) }
        val found = HashMap<Long, Decision>()
        val moved = HashSet<Long>()
        for ((key, made) in lost) {
            val isVideo = key and 1L == 1L
            // Two that look alike are left alone rather than guessed at.
            val item = free[Triple(made.size, made.modifiedAt, isVideo)].orEmpty()
                .filter { made.name == null || made.name == it.file?.name }
                .singleOrNull() ?: continue
            moved += key
            found.putIfAbsent(Favorites.keyFor(item), decision(item, made.choice))
        }
        return (lost - moved) + held + found
    }

    /**
     * [decisions] are by [Favorites.keyFor]. One made for another file doesn't count. A move to the place the item is in already counts as kept.
     */
    fun split(items: List<MediaItem>, decisions: Map<Long, Decision>): Piles {
        val waiting = mutableListOf<MediaItem>()
        val toTrash = mutableListOf<MediaItem>()
        val kept = mutableListOf<MediaItem>()
        val toMove = mutableMapOf<FolderPlace, MutableList<MediaItem>>()
        for (item in items) {
            val made = decisions[Favorites.keyFor(item)]
            when {
                made == null || !holds(made, item) -> waiting += item
                made.choice == Choice.Trash -> toTrash += item
                made.choice is Choice.Move && made.choice.to != item.place ->
                    toMove.getOrPut(made.choice.to) { mutableListOf() } += item
                else -> kept += item
            }
        }
        return Piles(waiting, toTrash, kept, toMove)
    }

    /**
     * Keep and trash as "keep,size,modified"; a move as "move,size,modified,volume,path". A second
     * line has "folder,name", if they are known.
     */
    fun encode(decision: Decision): String {
        val (kind, place) = when (val choice = decision.choice) {
            Choice.Keep -> KEEP to emptyList<String>()
            Choice.Trash -> TRASH to emptyList<String>()
            is Choice.Move -> MOVE to listOf(choice.to.volume, choice.to.path)
        }
        val head = listOf(kind, decision.size?.toString().orEmpty(), decision.modifiedAt?.toString().orEmpty())
        val first = (head + place).joinToString(",")
        val (name, folder) = decision.name to decision.folder
        return if (name == null || folder == null) first else "$first\n$folder,$name"
    }

    /** Null for anything that isn't a decision. The path of a move may contain commas. */
    fun decode(text: String): Decision? {
        val made = decodeChoice(text.substringBefore('\n')) ?: return null
        val file = text.substringAfter('\n', "").split(",", limit = 2)
        val folder = file[0].toLongOrNull()
        return if (folder == null || file.size < 2) made else made.copy(name = file[1], folder = folder)
    }

    private fun decodeChoice(text: String): Decision? {
        val parts = text.split(",", limit = MAX_PARTS)
        if (parts.size < 3) return null
        val size = parts[1].toLongOrNull()
        val modifiedAt = parts[2].toLongOrNull()
        return when (parts[0]) {
            KEEP -> if (parts.size == 3) Decision(Choice.Keep, size, modifiedAt) else null
            TRASH -> if (parts.size == 3) Decision(Choice.Trash, size, modifiedAt) else null
            MOVE -> {
                val volume = parts.getOrNull(3).orEmpty()
                val path = parts.getOrNull(4).orEmpty()
                if (parts.size != MAX_PARTS || volume.isEmpty() || path.isEmpty()) {
                    null
                } else {
                    Decision(Choice.Move(FolderPlace(volume, path)), size, modifiedAt)
                }
            }
            else -> null
        }
    }

    private const val KEEP = "keep"
    private const val TRASH = "trash"
    private const val MOVE = "move"
    private const val MAX_PARTS = 5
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

    /** Makes [now] out of what was [before], writing only what differs. */
    fun update(before: Map<Long, Decision>, now: Map<Long, Decision>) {
        if (before == now) return
        prefs.edit {
            for (key in before.keys - now.keys) remove(key.toString())
            for ((key, made) in now) if (before[key] != made) putString(key.toString(), CleanUp.encode(made))
        }
    }

    fun remove(keys: Collection<Long>) = prefs.edit { keys.forEach { remove(it.toString()) } }
}
