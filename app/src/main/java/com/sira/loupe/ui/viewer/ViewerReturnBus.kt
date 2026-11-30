package com.sira.loupe.ui.viewer

/** One-shot handoff: the viewer posts the last viewed index so the source
 *  grid can scroll it back into view on return. Keyed by [ViewerSource.encode]. */
object ViewerReturnBus {
    private var pending: Pair<String, Int>? = null

    fun post(key: String, index: Int) {
        pending = key to index
    }

    fun peek(key: String): Int? = pending?.takeIf { it.first == key }?.second

    fun clear(key: String) {
        if (pending?.first == key) pending = null
    }
}
