package io.github.andrics.chinesewriting.ui.pad

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.geometry.distanceTo
import io.github.andrics.chinesewriting.core.ink.InkPoint

/** The strokes on a page, with undo for everything including erasing. */
@Stable
class PadPage {
    private val past = mutableStateListOf<List<List<InkPoint>>>()
    private var eraseIsRecorded = false
    private val future = mutableStateListOf<List<List<InkPoint>>>()

    var strokes by mutableStateOf<List<List<InkPoint>>>(emptyList())
        private set
    var cellSize by mutableStateOf(CellSize.Medium)

    /** A text to write over. */
    var text by mutableStateOf("")

    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    /** The characters of [text], keeping those outside the basic plane whole. */
    val symbols: List<String>
        get() = text.codePoints().toArray().map { String(Character.toChars(it)) }.filter { it.isNotBlank() }

    fun add(stroke: List<InkPoint>) = change(strokes + listOf(stroke))

    fun clear() = change(emptyList())

    /** Removes the strokes near a position. One movement of the eraser is one step to undo. */
    fun erase(x: Float, y: Float, radius: Float, isStart: Boolean) {
        if (isStart) eraseIsRecorded = false
        val position = Point(x, y)
        val kept = strokes.filterNot { stroke -> stroke.map { it.toPoint() }.distanceTo(position) < radius }
        if (kept.size == strokes.size) return
        if (eraseIsRecorded) strokes = kept else change(kept)
        eraseIsRecorded = true
    }

    fun undo() {
        if (past.isEmpty()) return
        future.add(strokes)
        strokes = past.removeAt(past.lastIndex)
    }

    fun redo() {
        if (future.isEmpty()) return
        past.add(strokes)
        strokes = future.removeAt(future.lastIndex)
    }

    private fun change(new: List<List<InkPoint>>) {
        past.add(strokes)
        if (past.size > MAX_UNDO) past.removeAt(0)
        future.clear()
        strokes = new
    }

    private companion object {
        const val MAX_UNDO = 100
    }
}
