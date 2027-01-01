package com.sira.loupe.data

/** Rules for the name of a new album, and the place it is kept in. */
object AlbumName {

    const val MAX_LENGTH = 60

    private const val FORBIDDEN = "/\\:*?\"<>|"

    /** Null when [name] is a valid album name. "" when it is empty after trimming. */
    fun problem(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> ""
            trimmed.length > MAX_LENGTH -> "Use $MAX_LENGTH characters or fewer."
            trimmed.startsWith(".") -> "A name can't start with a dot."
            trimmed.any { it in FORBIDDEN || it.isISOControl() } ->
                "A name can't contain / \\ : * ? \" < > | or control characters."
            else -> null
        }
    }

    /** The place of a new album called [name] on [volume]: "Pictures/<name>/". */
    fun place(volume: String, name: String) = FolderPlace(volume, "Pictures/${name.trim()}/")

    /** The last folder of [place], as its name: "DCIM/Camera/" gives "Camera". */
    fun label(place: FolderPlace): String = place.path.trimEnd('/').substringAfterLast('/')
}
