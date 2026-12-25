package com.sira.loupe.ui.viewer

/** Rotation lock cycle for the viewer: Auto -> Portrait -> Landscape -> Auto. */
enum class ViewerRotation(val label: String, /** Said when it is chosen. */ val note: String) {
    Auto("Auto", "Turns with the phone"),
    Portrait("Portrait", "Stays upright"),
    Landscape("Landscape", "Stays sideways");

    fun next(): ViewerRotation = entries[(ordinal + 1) % entries.size]
}
