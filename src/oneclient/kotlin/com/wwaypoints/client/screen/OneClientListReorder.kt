package com.wwaypoints.client.screen

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.UiSound
import org.polyfrost.design.ui.components.playUiSound
import kotlin.math.roundToInt

/**
 * Drag reordering for the Preset Library and Template Editor lists, whose rows share one height.
 *
 * The list keeps its layout while a row is dragged: the row follows the pointer, the rows it
 * passes slide aside by one row, and the move is committed once on release. design-ui's
 * `ReorderState` reorders the real list mid-drag and re-checks the target before every row has
 * been laid out again, so dragging a row up over its neighbour flipped the order back and the
 * row dropped into its old slot.
 */
internal class ListReorder(private val spacingPx: Float) {
    var draggingKey by mutableStateOf<Any?>(null)
        private set
    private var from by mutableIntStateOf(-1)
    private var pointer by mutableStateOf(Offset.Zero)
    /** The dragged row's window position, so scrolling under a still pointer moves it too. */
    private var rowTop by mutableFloatStateOf(0f)
    private var rowHeight = 0f
    private var grab = 0f
    private var row: LayoutCoordinates? = null

    /** The last index a row may be dropped at (the Preset Library keeps Block Only last). */
    var lastIndex = Int.MAX_VALUE
    internal var onDrop: (Int, Int) -> Unit = { _, _ -> }
    internal var sound: UiSound? = null
    /** A drag handle saw the current press; rows that drag only from handles check it. */
    internal var armedKey: Any? = null

    val isDragging: Boolean get() = draggingKey != null

    /** How far the dragged row sits from its slot, in its own layout units. */
    internal fun dragOffset(): Float {
        rowTop
        val coordinates = row?.takeIf { it.isAttached } ?: return 0f
        return coordinates.windowToLocal(pointer).y - grab
    }

    private val pitch: Float get() = rowHeight + spacingPx

    /** The slot the dragged row would drop into now. */
    internal fun target(): Int {
        val start = from
        if (start < 0 || pitch <= 0f) return start
        return (start + (dragOffset() / pitch).roundToInt()).coerceIn(0, maxOf(start, lastIndex))
    }

    /** How far a row that is not being dragged slides aside to open the target slot. */
    internal fun shiftOf(index: Int): Float {
        val start = from
        if (draggingKey == null || start < 0) return 0f
        val end = target()
        return when {
            start < end && index in (start + 1)..end -> -pitch
            start > end && index in end until start -> pitch
            else -> 0f
        }
    }

    internal fun start(key: Any, index: Int, coordinates: LayoutCoordinates, grabY: Float, at: Offset) {
        row = coordinates
        rowHeight = coordinates.size.height.toFloat()
        grab = grabY
        from = index
        rowTop = coordinates.localToWindow(Offset.Zero).y
        pointer = coordinates.localToWindow(at)
        draggingKey = key
    }

    internal fun moveTo(coordinates: LayoutCoordinates, at: Offset) {
        val before = target()
        pointer = coordinates.localToWindow(at)
        if (target() != before) sound?.let(::playUiSound)
    }

    internal fun placed(coordinates: LayoutCoordinates) {
        rowTop = coordinates.localToWindow(Offset.Zero).y
    }

    internal fun end() {
        val start = from
        val end = target()
        draggingKey = null
        from = -1
        row = null
        if (start >= 0 && end >= 0 && end != start) onDrop(start, end)
    }
}

@Composable
internal fun rememberListReorder(spacing: Dp, sound: UiSound?, onDrop: (from: Int, to: Int) -> Unit): ListReorder {
    val spacingPx = with(LocalDensity.current) { spacing.toPx() }
    val state = remember(spacingPx) { ListReorder(spacingPx) }
    val drop by rememberUpdatedState(onDrop)
    state.onDrop = { from, to -> drop(from, to) }
    state.sound = sound
    return state
}

/**
 * Makes a list row draggable. With [handleOnly] a drag starts only from a [listReorderHandle]
 * inside the row, even when the row itself handles clicks; otherwise it starts anywhere a child
 * has not already taken the press.
 */
internal fun Modifier.listReorderItem(state: ListReorder, key: Any, index: Int, enabled: Boolean, handleOnly: Boolean = false): Modifier = composed {
    val currentIndex by rememberUpdatedState(index)
    val holder = remember { RowCoordinates() }
    val dragging = state.draggingKey == key
    val shift by Motion.animateFloatAsState(state.shiftOf(index), Motion.tweenSpec(Motion.standard), "listReorderShift")
    this
        .onGloballyPositioned {
            holder.coordinates = it
            if (state.draggingKey == key) state.placed(it)
        }
        .then(if (!enabled) Modifier else Modifier.pointerInput(state, key) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val armed = state.armedKey == key
                state.armedKey = null
                if (if (handleOnly) !armed else down.isConsumed) return@awaitEachGesture
                var crossed: Offset? = null
                while (crossed == null) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                    if (event.type == PointerEventType.Scroll) continue
                    if (!change.pressed || change.isConsumed) return@awaitEachGesture
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        change.consume()
                        crossed = change.position
                    }
                }
                val coordinates = holder.coordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                state.start(key, currentIndex, coordinates, down.position.y, crossed)
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (event.type == PointerEventType.Scroll) continue
                        if (!change.pressed) break
                        change.consume()
                        holder.coordinates?.takeIf { it.isAttached }?.let { state.moveTo(it, change.position) }
                    }
                } finally {
                    state.end()
                }
            }
        })
        .zIndex(if (dragging) 1f else 0f)
        .graphicsLayer { translationY = if (state.draggingKey == key) state.dragOffset() else if (state.isDragging) shift else 0f }
}

/** Marks where a [listReorderItem] with `handleOnly` may start a drag; presses pass through. */
internal fun Modifier.listReorderHandle(state: ListReorder, key: Any, enabled: Boolean = true): Modifier = if (!enabled) this else pointerInput(state, key) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        state.armedKey = key
    }
}

private class RowCoordinates {
    var coordinates: LayoutCoordinates? = null
}
