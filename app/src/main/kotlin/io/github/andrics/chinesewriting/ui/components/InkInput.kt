package io.github.andrics.chinesewriting.ui.components

import android.os.Build
import android.view.InputDevice
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import io.github.andrics.chinesewriting.core.ink.InkBrush
import io.github.andrics.chinesewriting.core.ink.InkPoint
import io.github.andrics.chinesewriting.core.ink.PalmGuard
import io.github.andrics.chinesewriting.core.ink.PenInput
import io.github.andrics.chinesewriting.core.ink.withTaperedEnd

/** The stroke that is being drawn right now, in pixels. */
@Stable
class LiveInk {
    val points = mutableStateListOf<InkPoint>()

    /** Where a hovering pen would touch down. */
    var hover by mutableStateOf<Offset?>(null)
        internal set
}

@Composable
fun rememberLiveInk(): LiveInk {
    // Without this, Android delivers pen events only once per frame, which makes ink lag behind the pen.
    val view = LocalView.current
    DisposableEffect(view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.requestUnbufferedDispatch(InputDevice.SOURCE_STYLUS or InputDevice.SOURCE_TOUCHSCREEN)
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) view.requestUnbufferedDispatch(InputDevice.SOURCE_CLASS_NONE)
        }
    }
    return remember { LiveInk() }
}

/**
 * Turns pen and finger input into ink.
 *
 * Handles pen pressure, hovering, the eraser end and the barrel button of a pen, and ignores the palm.
 *
 * @param brushSize width of a line at medium pressure, in pixels
 * @param onErase called with each position touched by the eraser, or while the barrel button is held
 */
@Composable
fun Modifier.inkInput(
    ink: LiveInk,
    penInput: PenInput,
    brushSize: Float,
    enabled: Boolean = true,
    onStroke: (List<InkPoint>) -> Unit,
    onErase: (position: Offset, isStart: Boolean) -> Unit,
): Modifier {
    val currentOnStroke by rememberUpdatedState(onStroke)
    val currentOnErase by rememberUpdatedState(onErase)
    val currentEnabled by rememberUpdatedState(enabled)
    return pointerInput(ink, penInput, brushSize) {
        val tracker = InkTracker(
            ink = ink,
            guard = PalmGuard(penInput),
            brushSize = brushSize,
            onStroke = { currentOnStroke(it) },
            onErase = { position, isStart -> currentOnErase(position, isStart) },
        )
        awaitPointerEventScope {
            while (true) tracker.handle(awaitPointerEvent(), currentEnabled)
        }
    }
}

private class InkTracker(
    private val ink: LiveInk,
    private val guard: PalmGuard,
    private val brushSize: Float,
    private val onStroke: (List<InkPoint>) -> Unit,
    private val onErase: (Offset, Boolean) -> Unit,
) {
    private var active: PointerId? = null
    private var activeIsPen = false
    private var erasing = false
    private var brush = InkBrush(brushSize)

    fun handle(event: PointerEvent, enabled: Boolean) {
        for (change in event.changes) {
            val isPen = change.type == PointerType.Stylus || change.type == PointerType.Eraser
            if (isPen) guard.penSeen(change.uptimeMillis)
            when {
                change.changedToDownIgnoreConsumed() -> if (enabled) down(event, change, isPen)
                change.id == active -> moveOrUp(change)
                isPen && !change.pressed ->
                    ink.hover = if (event.type == PointerEventType.Exit) null else change.position
            }
        }
    }

    private fun down(event: PointerEvent, change: PointerInputChange, isPen: Boolean) {
        if (!guard.accepts(isPen, change.uptimeMillis)) return
        if (active != null) {
            // The palm often lands just before the pen does. Drop its ink and follow the pen.
            if (!isPen || activeIsPen) return
            ink.points.clear()
        }
        change.consume()
        active = change.id
        activeIsPen = isPen
        ink.hover = null
        val button = change.type == PointerType.Stylus &&
            (event.buttons.isPrimaryPressed || event.buttons.isSecondaryPressed)
        erasing = change.type == PointerType.Eraser || button
        if (erasing) {
            onErase(change.position, true)
        } else {
            brush = InkBrush(brushSize)
            add(change, change.position, change.uptimeMillis)
        }
    }

    private fun moveOrUp(change: PointerInputChange) {
        // The system took the gesture over, for example to go back.
        if (!change.pressed && change.isConsumed) {
            finish()
            return
        }
        if (erasing) {
            if (change.pressed) onErase(change.position, false)
        } else {
            for (past in change.historical) add(change, past.position, past.uptimeMillis)
            if (change.pressed) add(change, change.position, change.uptimeMillis)
        }
        change.consume()
        if (!change.pressed) {
            val points = ink.points.toList()
            val erased = erasing
            finish()
            if (!erased && points.isNotEmpty()) onStroke(points.withTaperedEnd())
        }
    }

    private fun finish() {
        active = null
        erasing = false
        ink.points.clear()
    }

    private fun add(change: PointerInputChange, position: Offset, time: Long) {
        val last = ink.points.lastOrNull()
        if (last != null && last.x == position.x && last.y == position.y) return
        ink.points += brush.point(position.x, position.y, time, change.pressure, activeIsPen)
    }
}
