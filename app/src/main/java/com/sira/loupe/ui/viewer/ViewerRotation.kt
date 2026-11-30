package com.sira.loupe.ui.viewer

/** Rotation lock cycle for the viewer: Auto -> Portrait -> Landscape -> Auto. */
enum class ViewerRotation(val label: String) {
    Auto("Auto"),
    Portrait("Portrait"),
    Landscape("Landscape");

    fun next(): ViewerRotation = entries[(ordinal + 1) % entries.size]
}
