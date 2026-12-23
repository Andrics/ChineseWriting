package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.progress.Card
import io.github.andrics.chinesewriting.core.progress.DayStats
import io.github.andrics.chinesewriting.core.progress.Grade
import io.github.andrics.chinesewriting.core.progress.Progress
import io.github.andrics.chinesewriting.core.progress.Scheduler
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import io.github.andrics.chinesewriting.core.progress.merge
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class MergeTest {
    private fun merge(a: Card, b: Card): Card {
        val merged = SystemProgress(mapOf("人" to a)).merge(SystemProgress(mapOf("人" to b))).cards.getValue("人")
        val reversed = SystemProgress(mapOf("人" to b)).merge(SystemProgress(mapOf("人" to a))).cards.getValue("人")
        assertEquals(merged, reversed)
        return merged
    }

    private fun review(start: Card?, vararg reviews: Pair<Long, Grade>): Card =
        reviews.fold(start) { card, (day, grade) -> Scheduler.review(card, grade, day) }!!

    @Test
    fun `nothing from either device is lost`() {
        val phone = Progress().update("zh") {
            SystemProgress(mapOf("人" to Card()), mapOf(1L to DayStats(3, 9, 2, 1)), listOf("人", "大"), "phone-unit")
        }
        val tablet = Progress().update("zh") {
            SystemProgress(
                mapOf("大" to Card()),
                mapOf(1L to DayStats(2, 12, 1, 2), 2L to DayStats(5, 5, 5, 5)),
                listOf("天", "人"),
                "tablet-unit",
            )
        }.update("ja") { SystemProgress(favorites = listOf("あ")) }
        val merged = phone.merge(tablet)
        assertEquals(setOf("人", "大"), merged["zh"].cards.keys)
        assertEquals(mapOf(1L to DayStats(3, 12, 2, 2), 2L to DayStats(5, 5, 5, 5)), merged["zh"].days)
        assertEquals(listOf("人", "大", "天"), merged["zh"].favorites)
        assertEquals("tablet-unit", merged["zh"].lastUnitId)
        assertEquals(listOf("あ"), merged["ja"].favorites)
        assertEquals("tablet-unit", tablet.merge(phone)["zh"].lastUnitId)
    }

    @Test
    fun `a character practised on one device later keeps that schedule`() {
        val before = review(null, 100L to Grade.Good, 101L to Grade.Good)
        val later = review(before, 105L to Grade.Good)
        assertEquals(later, merge(before, later))
    }

    @Test
    fun `a character forgotten on one device comes back soon`() {
        val before = Card(intervalDays = 60, dueDay = 160, streak = 6, reviews = 6)
        val forgotten = review(before, 160L to Grade.Again)
        assertEquals(forgotten, merge(before, forgotten))
        val relearned = review(forgotten, 160L to Grade.Good)
        assertEquals(relearned, merge(before, relearned))
    }

    @Test
    fun `starting again on a new device does not lose a long interval`() {
        val known = Card(ease = 2.6f, intervalDays = 60, dueDay = 160, streak = 6, reviews = 6, firstDay = 10, bestStars = 3)
        val traced = Card(firstDay = 120, dueDay = 120, bestStars = 2)
        assertEquals(known, merge(known, traced))
        val writtenOnce = review(null, 120L to Grade.Good)
        assertEquals(known, merge(known, writtenOnce))
    }

    @Test
    fun `a card from before FSRS merges with a converted one`() {
        val old = Card(ease = 2.3f, intervalDays = 30, dueDay = 130, streak = 4, reviews = 4)
        val converted = review(old, 130L to Grade.Good)
        assertEquals(converted, merge(old, converted))
        // The other device started later and knows less, so the old schedule stays complete.
        val fresh = review(null, 110L to Grade.Good)
        assertEquals(old, merge(old, fresh))
    }

    @Test
    fun `merging back and forth ends with the same progress on both devices`() {
        val random = Random(1)
        fun practise(start: Card?, from: Long, times: Int): Card {
            var day = from
            var card = start
            repeat(times) {
                card = Scheduler.review(card, Grade.entries.random(random), day)
                day += random.nextInt(0, 12)
            }
            return card ?: Card(firstDay = from, dueDay = from)
        }
        repeat(20_000) {
            val shared = when (random.nextInt(3)) {
                0 -> null
                1 -> practise(null, 50, random.nextInt(4))
                else -> Card(ease = 2.3f, intervalDays = 30, dueDay = 90, streak = 4, reviews = 4)
            }
            val a = practise(shared, 100L + random.nextInt(20), random.nextInt(5))
            val b = practise(shared, 100L + random.nextInt(20), random.nextInt(5))
            val merged = merge(a, b)
            assertEquals("$a and $b", merged, merge(merged, a))
            assertEquals("$a and $b", merged, merge(merged, b))
            assertEquals(merged, merge(merged, merged))
        }
    }
}
