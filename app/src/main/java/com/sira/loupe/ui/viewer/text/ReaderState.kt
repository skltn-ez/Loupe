package com.sira.loupe.ui.viewer.text

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.dp
import com.sira.loupe.data.PhotoCode
import com.sira.loupe.data.PhotoText
import com.sira.loupe.data.Quad
import com.sira.loupe.data.Reading
import com.sira.loupe.data.Spot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What a long press found in the photo on screen: a stretch of words or a QR code. */
@Stable
class ReaderState(
    private val scope: CoroutineScope,
    /** Where the whole photo is on the page, zoomed as it is. */
    private val photoOnPage: () -> Rect?,
    private val read: suspend (uri: String, onDownload: () -> Unit) -> Reading,
    private val onFound: () -> Unit,
    private val onNothing: (String) -> Unit,
) {
    var text by mutableStateOf<PhotoText?>(null)
        private set

    /** Indices of the chosen words. */
    var selection by mutableStateOf<IntRange?>(null)
        private set
    var code by mutableStateOf<PhotoCode?>(null)
        private set

    /** What a long wait is for. */
    var note by mutableStateOf<String?>(null)
        private set

    /** A finger is changing the selection. */
    var isDragging by mutableStateOf(false)
        private set

    val isActive: Boolean get() = selection != null || code != null

    private var textOf: String? = null
    private var job: Job? = null

    // The word that stays chosen while the finger moves the other end.
    private var anchor = 0
    private var start = Offset.Zero
    private var finger = Offset.Zero
    private var shift = Offset.Zero

    /** The finger of the long press is still down. */
    private var isHeld = false

    fun press(uri: String, at: Offset, reach: Float) {
        dismiss()
        val spot = toPhotoShare(at) ?: return
        isHeld = true
        start = at
        finger = at
        shift = Offset.Zero
        job = scope.launch {
            val slow = launch {
                delay(SLOW_MS)
                if (note == null) note = "Looking for text"
            }
            try {
                val known = text?.takeIf { textOf == uri }
                val reading = known?.let { Reading.Done(it) }
                    ?: read(uri) { note = "Getting the text reader, only this once" }
                when (reading) {
                    is Reading.Done -> {
                        text = reading.text
                        textOf = uri.takeIf { reading.isWhole }
                        choose(reading.text, spot, reach)
                    }
                    Reading.NoPhoto -> onNothing("This photo can't be read")
                    Reading.NoReader ->
                        onNothing("The text reader isn't downloaded yet. Try again in a minute")
                    Reading.Failed -> onNothing("Reading this photo didn't work")
                }
            } finally {
                slow.cancel()
                note = null
            }
        }
    }

    private fun choose(text: PhotoText, share: Offset, reach: Float) {
        val spot = Spot(share.x * text.width, share.y * text.height)
        val near = reach * text.width / (photoOnPage()?.width?.takeIf { it > 0f } ?: return)
        // A code often has text right beside it, so being on one counts more than being near.
        val found = text.codeAt(spot, 0f)
        val word = text.wordAt(spot, near)
        when {
            found != null -> code = found
            word != null -> {
                anchor = word
                selection = word..word
                if (isHeld) follow(finger, reach)
            }
            else -> code = text.codeAt(spot, near)
        }
        if (isActive) onFound() else onNothing("No text or QR code here")
    }

    /** True if there was something to put away. */
    fun dismiss(): Boolean {
        val wasBusy = isActive || job?.isActive == true
        job?.cancel()
        job = null
        selection = null
        code = null
        isDragging = false
        isHeld = false
        return wasBusy
    }

    fun selectAll() {
        text?.words?.indices?.let { selection = it }
    }

    val hasAll: Boolean get() = selection == text?.words?.indices

    val selectedText: String get() = selection?.let { text?.textOf(it) }.orEmpty()

    /** Starts moving the end of the selection whose handle is at [at]. */
    private fun grab(at: Offset, reach: Float): Boolean {
        val range = selection ?: return false
        val words = text?.words ?: return false
        val first = words[range.first].quad
        val last = words[range.last].quad
        val firstHandle = toPage(first.bottomLeft) ?: return false
        val lastHandle = toPage(last.bottomRight) ?: return false
        val toFirst = (at - firstHandle).getDistance()
        val toLast = (at - lastHandle).getDistance()
        if (minOf(toFirst, toLast) > reach) return false
        // The handle hangs below its word, and the finger covers it.
        val held = if (toFirst < toLast) {
            anchor = range.last
            middle(first.topLeft, first.bottomLeft)
        } else {
            anchor = range.first
            middle(last.topRight, last.bottomRight)
        }
        shift = (toPage(held) ?: return false) - at
        isDragging = true
        return true
    }

    private fun drag(at: Offset) {
        // Nothing left to change once it was put away.
        val words = text?.takeIf { selection != null } ?: return
        val share = toPhotoShare(at + shift) ?: return
        val word = words.wordAt(Spot(share.x * words.width, share.y * words.height)) ?: return
        selection = minOf(anchor, word)..maxOf(anchor, word)
    }

    /** The finger of the long press moved to [at]. */
    private fun follow(at: Offset, slop: Float) {
        finger = at
        if (selection == null) return
        if (!isDragging && (at - start).getDistance() <= slop) return
        isDragging = true
        drag(at)
    }

    private fun letGo() {
        isHeld = false
        isDragging = false
    }

    private fun middle(a: Spot, b: Spot) = Spot((a.x + b.x) / 2, (a.y + b.y) / 2)

    private fun toPhotoShare(at: Offset): Offset? {
        val photo = photoOnPage()?.takeIf { it.width > 0f && it.height > 0f } ?: return null
        return Offset((at.x - photo.left) / photo.width, (at.y - photo.top) / photo.height)
    }

    fun toPage(spot: Spot): Offset? {
        val photo = photoOnPage() ?: return null
        val size = text ?: return null
        return Offset(
            photo.left + spot.x / size.width * photo.width,
            photo.top + spot.y / size.height * photo.height,
        )
    }

    /** What is chosen, as shapes on the photo. */
    val shapes: List<Quad>
        get() = code?.let { listOf(it.quad) }
            ?: selection?.let { text?.shapesOf(it) }.orEmpty()

    /**
     * Follows the finger of a long press, and the handles. Goes around the zoomable photo, so
     * that it sees fingers first; those it doesn't need still pan, zoom and swipe.
     */
    suspend fun PointerInputScope.followFingers() {
        val reach = HandleReach.toPx()
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val hasHandle = grab(down.position, reach)
            if (hasHandle) down.consume()
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (hasHandle) drag(change.position)
                    if (isHeld) follow(change.position, slop)
                    if (hasHandle || isHeld) event.changes.forEach { it.consume() }
                    if (!change.pressed) break
                }
            } finally {
                letGo()
            }
        }
    }

    private companion object {
        const val SLOW_MS = 400L
        val HandleReach = 28.dp
    }
}
