package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeResult
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressTest {
    private fun result(symbol: String = "十", missed: Set<Int> = emptySet(), mode: PracticeMode = PracticeMode.Memory) =
        PracticeResult(symbol, mode, strokeCount = 2, missedStrokes = missed, hints = 0, neatness = 0.6f)

    @Test
    fun `tracing queues a new symbol without scheduling it`() {
        val traced = SystemProgress().record(result(mode = PracticeMode.Trace), 100)
        assertEquals(listOf("十"), traced.due(100))
        assertEquals(1, traced.today(100).learned)
        val written = traced.record(result(), 100)
        assertEquals(emptyList<String>(), written.due(100))
        assertEquals(1, written.today(100).learned)
        assertEquals(2, written.today(100).written)
        assertEquals(4, written.today(100).strokes)
        assertEquals(written.cards, written.record(result(mode = PracticeMode.Trace), 100).cards)
    }

    @Test
    fun `best stars are kept`() {
        val progress = SystemProgress().record(result(), 100).record(result(missed = setOf(0, 1)), 101)
        assertEquals(3, progress.cards.getValue("十").bestStars)
    }

    @Test
    fun `a streak survives until the end of the next day`() {
        var progress = SystemProgress()
        for (day in listOf(90L, 91, 92, 93, 98, 99)) progress = progress.record(result(), day)
        assertEquals(2, progress.streak(99))
        assertEquals(2, progress.streak(100))
        assertEquals(0, progress.streak(101))
        assertEquals(4, progress.longestStreak())
    }

    @Test
    fun `favorites toggle and keep their order`() {
        val progress = SystemProgress().toggleFavorite("人").toggleFavorite("大").toggleFavorite("天").toggleFavorite("大")
        assertEquals(listOf("人", "天"), progress.favorites)
    }
}
