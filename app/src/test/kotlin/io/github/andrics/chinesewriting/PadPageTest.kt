package io.github.andrics.chinesewriting

import io.github.andrics.chinesewriting.core.ink.InkPoint
import io.github.andrics.chinesewriting.ui.pad.PadPage
import io.github.andrics.chinesewriting.ui.pad.modelIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PadPageTest {
    private fun stroke(y: Float) = listOf(InkPoint(0f, y, 5f), InkPoint(100f, y, 5f))

    @Test
    fun `undo and redo cover drawing, erasing and clearing`() {
        val page = PadPage()
        page.add(stroke(10f))
        page.add(stroke(50f))
        page.add(stroke(90f))
        page.erase(50f, 52f, 5f, isStart = true)
        page.erase(50f, 90f, 5f, isStart = false)
        assertEquals(listOf(stroke(10f)), page.strokes)
        page.undo()
        assertEquals("one movement of the eraser is one step", 3, page.strokes.size)
        page.redo()
        page.clear()
        page.undo()
        assertEquals(listOf(stroke(10f)), page.strokes)
        page.add(stroke(30f))
        assertFalse(page.canRedo)
    }

    @Test
    fun `erasing nothing leaves no trace`() {
        val page = PadPage()
        page.erase(1f, 1f, 5f, isStart = true)
        assertFalse(page.canUndo)
    }

    @Test
    fun `a short text is repeated and a long one runs on`() {
        fun row(row: Int, count: Int) = List(5) { modelIndex(row, it, 5, count) }
        assertEquals(listOf(0, 1, 0, 1, -1), row(3, 2))
        assertEquals(listOf(5, 6, -1, -1, -1), row(1, 7))
        assertEquals(List(5) { -1 }, row(0, 0))
    }

    @Test
    fun `text to copy is split into whole characters`() {
        val page = PadPage().apply { text = "春 𠀀眠" }
        assertEquals(listOf("春", "𠀀", "眠"), page.symbols)
    }
}
