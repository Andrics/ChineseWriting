package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeResult
import io.github.andrics.chinesewriting.core.progress.Card
import io.github.andrics.chinesewriting.core.progress.Grade
import io.github.andrics.chinesewriting.core.progress.Scheduler
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {
    private fun result(symbol: String = "十", missed: Set<Int> = emptySet(), mode: PracticeMode = PracticeMode.Memory) =
        PracticeResult(symbol, mode, strokeCount = 2, missedStrokes = missed, hints = 0, neatness = 0.6f)

    @Test
    fun `intervals grow when a symbol is remembered`() {
        var card: Card? = null
        var today = 100L
        val intervals = List(6) {
            card = Scheduler.review(card, Grade.Good, today)
            today = card.dueDay
            card.intervalDays
        }
        assertEquals(listOf(1, 4, 10, 25, 63, 158), intervals)
        assertTrue(card!!.isMastered)
    }

    @Test
    fun `forgetting brings a symbol back the same day`() {
        val known = Card(intervalDays = 30, dueDay = 100, streak = 5)
        val card = Scheduler.review(known, Grade.Again, 100)
        assertEquals(100, card.dueDay)
        assertEquals(0, card.streak)
        assertEquals(1, card.lapses)
        assertTrue(card.ease < known.ease)
        assertEquals(1, Scheduler.review(card, Grade.Good, 100).intervalDays)
    }

    @Test
    fun `practising early does not move the due day`() {
        val card = Scheduler.review(null, Grade.Good, 100)
        val again = Scheduler.review(card, Grade.Good, 100)
        assertEquals(card.dueDay, again.dueDay)
        assertEquals(card.streak, again.streak)
        assertEquals(2, again.reviews)
    }

    @Test
    fun `ease and interval stay within limits`() {
        var card = Card(ease = 1.4f, streak = 3, intervalDays = 300, dueDay = 0)
        repeat(5) { card = Scheduler.review(card, Grade.Hard, card.dueDay) }
        assertEquals(1.3f, card.ease, 0f)
        assertEquals(365, card.intervalDays)
    }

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
