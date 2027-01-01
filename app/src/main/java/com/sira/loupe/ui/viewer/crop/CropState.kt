package com.sira.loupe.ui.viewer.crop

import android.graphics.Bitmap
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import com.sira.loupe.data.CropPreview
import com.sira.loupe.data.PhotoCut
import com.sira.loupe.data.TimedCut
import com.sira.loupe.data.VideoCutter
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.viewer.frame.Box4
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/**
 * One photo or video being cropped, turned and straightened. A video has [durationMs] and can have
 * several crop areas, each from its start on; a photo has none and one area.
 */
@Stable
class CropState(
    preview: CropPreview,
    private val scope: CoroutineScope,
    val durationMs: Long = 0L,
    startMs: Long = 0L,
) {
    var picture by mutableStateOf(preview.picture.asImageBitmap())
        private set
    val photoWidth = preview.width.toFloat()
    val photoHeight = preview.height.toFloat()
    private val math = CropMath(photoWidth, photoHeight)

    val isTimed: Boolean get() = durationMs > 0

    /** Where the video is. */
    var timeMs by mutableLongStateOf(startMs.coerceIn(0L, durationMs.coerceAtLeast(0L)))
        private set

    /** The crop areas, the first from 0. The area being edited is in [goal] until [store]. */
    var areas by mutableStateOf(listOf(CropArea(0L, photoWidth, photoHeight, 0f, 0f)))
        private set

    val startsMs: List<Long> get() = areas.map { it.fromMs }

    /** The area the time is in. */
    val activeIndex: Int get() = VideoCutter.indexAt(startsMs, timeMs)

    /** True where a start is, so that the one area there can be removed. */
    val isOnStart: Boolean get() = startsMs.contains(timeMs)

    val canAddArea: Boolean
        get() = isTimed && !isClosing && CropTimes.canAdd(startsMs, timeMs, durationMs)

    /** Every area shares the shape of the frame being edited. */
    private val aspect: Float get() = goal.width / goal.height

    /** What is on screen now. Null until the screen's size is known. */
    var pose by mutableStateOf<CropPose?>(null)
        private set

    /** Where [pose] is, or is moving to. */
    private var goal by mutableStateOf(CropPose(photoWidth, photoHeight))

    var shape by mutableStateOf(CropShape.Free)
        private set
    var tilt by mutableFloatStateOf(0f)
        private set
    val degrees: Int by derivedStateOf { tilt.roundToInt() }
    val hasChanges: Boolean by derivedStateOf { areas.size > 1 || math.changes(goal) }

    /** Quarter turns to the left. */
    private var quarters by mutableIntStateOf(0)

    /** The size asked for, so that straightening back returns what a tilt had to cut off. */
    private var wanted = photoWidth to photoHeight

    /** How much of the buttons and the darkness around the frame shows. */
    var controls by mutableFloatStateOf(0f)
        private set
    var grid by mutableFloatStateOf(0f)
        private set
    var isClosing = false
        private set

    private var page = Box4.Zero
    private var room = Box4.Zero
    private var moving: Job? = null
    private var gridMoving: Job? = null
    private var controlsMoving: Job? = null

    /** [page] is where the viewer shows the photo; [room] is what the controls leave free. */
    internal fun layout(page: Box4, room: Box4) {
        if (page == this.page && room == this.room) return
        this.page = page
        this.room = room
        if (pose == null) {
            pose = math.whole(page)
        } else if (!isClosing) {
            moving?.cancel()
            show(math.showIn(goal, room))
        }
    }

    /** Takes the photo from its place in the viewer into the frame. */
    fun open() {
        moveTo(math.showIn(goal, room))
        controlsMoving = scope.launch {
            animate(controls, 1f, animationSpec = Motion.cropControls) { value, _ ->
                controls = value.coerceIn(0f, 1f)
            }
        }
    }

    /** Takes the photo back to its place in the viewer. */
    suspend fun close() {
        if (isClosing) return
        isClosing = true
        controlsMoving?.cancel()
        val fullTurns = (goal.angle / 360f).roundToInt() * 360f
        val back = moveTo(math.whole(page, fullTurns), Motion.cropControls)
        val fade = scope.launch {
            animate(controls, 0f, animationSpec = Motion.cropControls) { value, _ ->
                controls = value.coerceIn(0f, 1f)
            }
        }
        joinAll(back, fade)
    }

    fun showPicture(bitmap: Bitmap) {
        picture = bitmap.asImageBitmap()
    }

    fun cut(): PhotoCut = math.cut(goal)

    /** What to cut out of each area of a video, with the time each starts at. */
    fun cuts(): List<TimedCut> {
        store()
        val index = activeIndex
        return areas.mapIndexed { i, area ->
            val pose = if (i == index) goal else math.poseOf(area, aspect, goal.angle)
            TimedCut(area.fromMs, math.cut(pose))
        }
    }

    /** Moves the video to [ms]. Moving into another area shows that area's crop at once. */
    fun seek(ms: Long) {
        if (isClosing) return
        val next = ms.coerceIn(0L, durationMs.coerceAtLeast(0L))
        if (VideoCutter.indexAt(startsMs, next) == activeIndex) {
            timeMs = next
            return
        }
        store()
        timeMs = next
        moving?.cancel()
        val shape = aspect
        val area = areas[activeIndex]
        wanted = math.sizeOf(area, shape)
        show(math.showIn(math.poseOf(area, shape, goal.angle), room))
    }

    /** Starts a new area at the time, from the one the time is in. The frame stays where it is. */
    fun addArea() {
        if (!canAddArea) return
        store()
        val index = activeIndex
        val copy = areas[index].copy(fromMs = timeMs)
        areas = areas.toMutableList().also { it.add(index + 1, copy) }
    }

    /** Removes the area that starts at the time, and turns to the area before it. */
    fun removeArea() {
        if (isClosing) return
        val index = areas.indexOfFirst { it.fromMs == timeMs }
        if (index < 1) return
        areas = areas.toMutableList().also { it.removeAt(index) }
        val before = areas[index - 1]
        wanted = math.sizeOf(before, aspect)
        moveTo(math.showIn(math.poseOf(before, aspect, goal.angle), room))
    }

    /** Writes the area being edited back into [areas]. Call it while the time is still in that area. */
    private fun store() {
        val index = activeIndex
        val edited = CropArea(areas[index].fromMs, wanted.first, wanted.second, goal.x, goal.y)
        areas = areas.toMutableList().also { it[index] = edited }
    }

    /** Ends any move at once, before fingers take over. False if they no longer may. */
    fun grab(): Boolean {
        if (isClosing || pose == null) return false
        moving?.cancel()
        show(goal)
        showGrid(true)
        return true
    }

    fun letGo() {
        showGrid(false)
        if (!isClosing) moveTo(math.showIn(goal, room))
    }

    fun pan(dx: Float, dy: Float) {
        if (!isClosing) show(math.pan(goal, dx, dy))
    }

    fun zoom(factor: Float) {
        if (isClosing) return
        val zoomed = math.zoom(goal, factor)
        wanted = zoomed.width to zoomed.height
        show(math.showIn(zoomed, room))
    }

    /** [start] is the pose when the finger came down, and the distance is from there. */
    fun pullCorner(
        start: CropPose,
        sideX: Int,
        sideY: Int,
        dx: Float,
        dy: Float,
        minSide: Float,
    ) {
        if (isClosing) return
        val aspect = if (shape == CropShape.Free) null else start.width / start.height
        val pulled = math.pullCorner(start, sideX, sideY, dx, dy, aspect, minSide)
        wanted = pulled.width to pulled.height
        show(pulled)
    }

    /** Turns the photo to [degrees] from level. Close to level counts as level. */
    fun straighten(degrees: Float) {
        if (isClosing) return
        moving?.cancel()
        val limited = degrees.coerceIn(-CropMath.MAX_TILT, CropMath.MAX_TILT)
        tilt = if (abs(limited) < LEVEL) 0f else limited
        show(math.showIn(math.fit(sized(wanted)), room))
    }

    fun turnLeft() {
        if (isClosing) return
        quarters++
        val aspect = shape.aspect
        resize(if (aspect == null) wanted.second to wanted.first else math.largest(aspect, isSideways))
    }

    fun choose(shape: CropShape) {
        if (isClosing) return
        this.shape = shape
        // Free keeps the frame as it is and lets each corner go its own way.
        if (shape != CropShape.Free) resize(math.largest(shape.aspect, isSideways))
    }

    fun reset() {
        if (isClosing) return
        quarters = -(goal.angle / 360f).roundToInt() * 4
        tilt = 0f
        shape = CropShape.Free
        wanted = photoWidth to photoHeight
        areas = listOf(CropArea(0L, photoWidth, photoHeight, 0f, 0f))
        moveTo(math.whole(room, quarters * -90f))
    }

    private val isSideways: Boolean get() = quarters % 2 != 0

    private fun resize(size: Pair<Float, Float>) {
        wanted = size
        moveTo(math.showIn(math.fit(sized(size)), room))
    }

    private fun sized(size: Pair<Float, Float>): CropPose =
        goal.copy(width = size.first, height = size.second, angle = quarters * -90f + tilt)

    private fun show(pose: CropPose) {
        goal = pose
        this.pose = pose
    }

    private fun moveTo(target: CropPose, spec: AnimationSpec<Float> = Motion.frame): Job {
        moving?.cancel()
        val start = pose ?: target
        goal = target
        return scope.launch {
            animate(0f, 1f, animationSpec = spec) { share, _ ->
                pose = CropMath.mix(start, target, share)
            }
            pose = target
        }.also { moving = it }
    }

    private fun showGrid(on: Boolean) {
        gridMoving?.cancel()
        gridMoving = scope.launch {
            animate(grid, if (on) 1f else 0f, animationSpec = Motion.cropControls) { value, _ ->
                grid = value.coerceIn(0f, 1f)
            }
        }
    }

    private companion object {
        const val LEVEL = 0.6f
    }
}
