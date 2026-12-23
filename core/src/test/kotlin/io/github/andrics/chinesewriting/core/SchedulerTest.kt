package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.progress.Card
import io.github.andrics.chinesewriting.core.progress.Grade
import io.github.andrics.chinesewriting.core.progress.Grade.Again
import io.github.andrics.chinesewriting.core.progress.Grade.Easy
import io.github.andrics.chinesewriting.core.progress.Grade.Good
import io.github.andrics.chinesewriting.core.progress.Grade.Hard
import io.github.andrics.chinesewriting.core.progress.Progress
import io.github.andrics.chinesewriting.core.progress.Scheduler
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulerTest {
    private class Step(val day: Long, val grade: Grade, val stability: Double, val difficulty: Double)

    /** The expected values come from py-fsrs 6.3.4 without learning steps and without fuzz. */
    private fun assertMatchesReference(vararg steps: Step) {
        var card: Card? = null
        for (step in steps) {
            card = Scheduler.review(card, step.grade, step.day)
            assertEquals("stability on day ${step.day}", step.stability, card.stability, 1e-5)
            assertEquals("difficulty on day ${step.day}", step.difficulty, card.difficulty, 1e-5)
        }
    }

    @Test
    fun `remembering matches the reference implementation`() = assertMatchesReference(
        Step(0, Good, 2.3065, 2.118104),
        Step(2, Good, 10.964332, 2.111214),
        Step(13, Good, 46.280217, 2.104331),
        Step(60, Good, 164.666042, 2.097455),
    )

    @Test
    fun `mixed grades and forgetting match the reference implementation`() = assertMatchesReference(
        Step(0, Hard, 1.2931, 5.112171),
        Step(1, Easy, 7.385512, 3.464114),
        Step(6, Hard, 17.046548, 5.646403),
        Step(20, Again, 1.754475, 8.554231),
        Step(20, Good, 1.776518, 8.540905),
        Step(23, Easy, 7.467608, 8.038571),
    )

    @Test
    fun `failing at first matches the reference implementation`() = assertMatchesReference(
        Step(0, Again, 0.212, 6.4133),
        Step(0, Good, 0.246689, 6.402115),
        Step(1, Good, 2.021477, 6.390941),
        Step(10, Again, 0.650552, 8.798955),
        Step(11, Hard, 1.317728, 9.187919),
        Step(15, Good, 3.762514, 9.173959),
    )

    @Test
    fun `intervals grow when a symbol is remembered`() {
        var card: Card? = null
        var today = 100L
        val intervals = List(5) {
            card = Scheduler.review(card, Good, today)
            assertEquals(today, card.lastDay)
            today = card.dueDay
            card.intervalDays
        }
        assertEquals(listOf(2, 11), intervals.take(2))
        assertEquals(intervals.sorted().distinct(), intervals)
        assertTrue(card!!.isMastered)
    }

    @Test
    fun `forgetting brings a symbol back the same day`() {
        val known = Card(stability = 30.0, difficulty = 5.0, intervalDays = 30, dueDay = 100, streak = 5)
        val card = Scheduler.review(known, Again, 100)
        assertEquals(100, card.dueDay)
        assertEquals(0, card.streak)
        assertEquals(1, card.lapses)
        assertTrue(card.stability < known.stability)
        assertTrue(card.difficulty > known.difficulty)
        val relearned = Scheduler.review(card, Good, 100)
        assertFalse(relearned.isDue(100))
        assertTrue(relearned.intervalDays < 10)
    }

    @Test
    fun `writing a symbol again on the same day does not move the due day`() {
        val card = Scheduler.review(null, Good, 100)
        assertEquals(card.copy(reviews = 2), Scheduler.review(card, Easy, 100))
        // The clock can also go back, for example when travelling.
        assertEquals(card.copy(reviews = 2), Scheduler.review(card, Easy, 99))
        assertEquals(100, Scheduler.review(card, Again, 100).dueDay)
    }

    @Test
    fun `practising early counts less than practising on the due day`() {
        val card = Card(stability = 20.0, difficulty = 5.0, intervalDays = 20, dueDay = 120, streak = 3)
        val early = Scheduler.review(card, Good, 102)
        val onTime = Scheduler.review(card, Good, 120)
        assertTrue(early.stability > card.stability)
        assertTrue(early.stability - card.stability < (onTime.stability - card.stability) / 2)
        assertEquals(102, early.lastDay)
    }

    @Test
    fun `a neat first result does not count as easy`() {
        assertEquals(Scheduler.review(null, Good, 100), Scheduler.review(null, Easy, 100))
    }

    @Test
    fun `values stay within limits`() {
        var card: Card? = null
        repeat(30) { card = Scheduler.review(card, Easy, card?.dueDay ?: 0) }
        assertEquals(365, card!!.intervalDays)
        assertTrue(card.difficulty >= 1)
        repeat(30) { card = Scheduler.review(card, Again, card!!.dueDay + it) }
        assertTrue(card!!.stability > 0)
        assertTrue(card.difficulty <= 10)
    }

    @Test
    fun `progress saved with SM-2 keeps its schedule and is converted at the next review`() {
        val saved = """{"systems":{"zh":{"cards":{
            "人":{"intervalDays":10,"dueDay":110,"streak":3,"reviews":4,"firstDay":90,"bestStars":3},
            "大":{"ease":1.3,"intervalDays":10,"dueDay":110,"streak":3,"reviews":9,"lapses":2},
            "天":{"ease":2.3,"dueDay":100,"reviews":2,"lapses":1}
        }}}}"""
        val cards = Json.decodeFromString(Progress.serializer(), saved)["zh"].cards
        val usual = cards.getValue("人")
        assertFalse(usual.isDue(109))
        assertTrue(usual.isDue(110))

        val next = Scheduler.review(usual, Good, 110)
        assertTrue(next.intervalDays in 15..40)
        assertEquals(5, next.reviews)
        assertEquals(4, next.streak)
        assertEquals(3, next.bestStars)
        assertEquals(90, next.firstDay)

        val hard = Scheduler.review(cards.getValue("大"), Good, 110)
        assertNull(hard.ease)
        assertTrue(hard.difficulty > next.difficulty)
        assertTrue(hard.intervalDays in 11 until next.intervalDays)

        // It was forgotten and not yet relearned, so it starts again.
        val forgotten = Scheduler.review(cards.getValue("天"), Good, 101)
        assertEquals(2, forgotten.intervalDays)
        assertEquals(1, forgotten.lapses)
    }
}
