package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.geometry.frechetDistance
import io.github.andrics.chinesewriting.core.geometry.pathLength
import io.github.andrics.chinesewriting.core.geometry.resample
import io.github.andrics.chinesewriting.core.geometry.takeFraction
import org.junit.Assert.assertEquals
import org.junit.Test

class GeometryTest {
    private val corner = listOf(Point(0f, 0f), Point(100f, 0f), Point(100f, 100f))

    @Test
    fun `resample keeps the ends and spaces points evenly`() {
        assertEquals(
            listOf(Point(0f, 0f), Point(50f, 0f), Point(100f, 0f), Point(100f, 50f), Point(100f, 100f)),
            corner.resample(5),
        )
    }

    @Test
    fun `resample copes with a dot and with repeated points`() {
        val dot = Point(5f, 5f)
        assertEquals(List(4) { dot }, listOf(dot).resample(4))
        assertEquals(List(4) { dot }, listOf(dot, dot, dot).resample(4))
        assertEquals(3, listOf(dot, dot, Point(9f, 5f)).resample(3).size)
    }

    @Test
    fun `takeFraction cuts inside a segment`() {
        assertEquals(listOf(Point(0f, 0f), Point(100f, 0f), Point(100f, 50f)), corner.takeFraction(0.75f))
        assertEquals(corner, corner.takeFraction(1f))
        assertEquals(0f, corner.takeFraction(0f).pathLength(), 0f)
    }

    @Test
    fun `frechet distance notices the drawing direction`() {
        val line = corner.resample(10)
        assertEquals(0f, frechetDistance(line, line), 0f)
        assertEquals(141.4f, frechetDistance(line, line.reversed()), 0.1f)
    }
}
