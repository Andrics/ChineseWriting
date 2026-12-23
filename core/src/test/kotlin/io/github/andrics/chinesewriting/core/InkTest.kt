package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.ink.InkBrush
import io.github.andrics.chinesewriting.core.ink.InkPoint
import io.github.andrics.chinesewriting.core.ink.PalmGuard
import io.github.andrics.chinesewriting.core.ink.PenInput
import io.github.andrics.chinesewriting.core.ink.withTaperedEnd
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InkTest {
    private fun finalWidth(pressure: Float, isPen: Boolean, step: Float): Float {
        val brush = InkBrush(20f)
        return List(30) { brush.point(it * step, 0f, it * 8L, pressure, isPen) }.last().width
    }

    @Test
    fun `a harder pressed pen draws a wider line`() {
        assertTrue(finalWidth(0.9f, isPen = true, step = 5f) > finalWidth(0.2f, isPen = true, step = 5f) * 1.5f)
    }

    @Test
    fun `a quicker finger draws a thinner line`() {
        assertTrue(finalWidth(1f, isPen = false, step = 60f) < finalWidth(1f, isPen = false, step = 2f))
    }

    @Test
    fun `only the end is tapered`() {
        val line = List(30) { InkPoint(it.toFloat(), 0f, 10f) }
        val tapered = line.withTaperedEnd()
        assertEquals(10f, tapered[15].width, 0f)
        assertTrue(tapered.last().width < 5f)
        assertEquals(line.take(2), line.take(2).withTaperedEnd())
    }

    @Test
    fun `a palm is ignored while a pen is in use`() {
        val guard = PalmGuard(PenInput.Auto)
        assertTrue(guard.accepts(isPen = false, timeMillis = 0))
        guard.penSeen(1_000)
        assertFalse(guard.accepts(isPen = false, timeMillis = 3_000))
        assertTrue(guard.accepts(isPen = true, timeMillis = 3_000))
        assertTrue(guard.accepts(isPen = false, timeMillis = 7_000))
    }

    @Test
    fun `the other modes do not depend on the pen`() {
        val penOnly = PalmGuard(PenInput.PenOnly)
        assertFalse(penOnly.accepts(isPen = false, timeMillis = 0))
        assertTrue(penOnly.accepts(isPen = true, timeMillis = 0))
        val both = PalmGuard(PenInput.PenAndFinger).apply { penSeen(0) }
        assertTrue(both.accepts(isPen = false, timeMillis = 1))
    }
}
