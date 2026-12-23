package io.github.andrics.chinesewriting.core.progress

import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeResult
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

enum class Grade { Again, Hard, Good, Easy }

/** What is remembered about one symbol. Days are counted since 1970-01-01 in the user's time zone. */
@Serializable
data class Card(
    /** Days until the chance of remembering falls to 90%. Zero until the first review with FSRS. */
    val stability: Double = 0.0,
    /** How hard the symbol is to remember, from 1 to 10. Zero until the first review with FSRS. */
    val difficulty: Double = 0.0,
    val intervalDays: Int = 0,
    val dueDay: Long = 0,
    /** Successful reviews in a row. */
    val streak: Int = 0,
    val reviews: Int = 0,
    val lapses: Int = 0,
    val firstDay: Long = 0,
    val bestStars: Int = 0,
    /** Only in progress saved before the app used FSRS. The next review converts and removes it. */
    val ease: Float? = null,
) {
    /** The day of the review that set [dueDay]. */
    val lastDay get() = dueDay - intervalDays

    fun isDue(today: Long) = dueDay <= today

    val isMastered get() = intervalDays >= MASTERED_DAYS

    companion object {
        const val MASTERED_DAYS = 21
    }
}

/**
 * Decides when a symbol should come back, with FSRS-6 (Free Spaced Repetition Scheduler).
 *
 * The formulas and default parameters are those of https://github.com/open-spaced-repetition/py-fsrs.
 * Reviews are planned in whole days. A forgotten symbol stays due until it is written correctly.
 */
object Scheduler {
    /** The chance of still remembering a symbol on the day it comes back. */
    private const val DESIRED_RETENTION = 0.9
    private const val MAX_INTERVAL = 365
    private const val MIN_STABILITY = 0.001

    private val W = doubleArrayOf(
        0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001, 1.8722, 0.1666, 0.796,
        1.4835, 0.0614, 0.2629, 1.6483, 0.6014, 1.8729, 0.5425, 0.0912, 0.0658, 0.1542,
    )
    private val DECAY = -W[20]
    private val FACTOR = 0.9.pow(1 / DECAY) - 1

    fun grade(result: PracticeResult): Grade = when {
        result.accuracy < 0.6f -> Grade.Again
        result.missedStrokes.isNotEmpty() -> Grade.Hard
        result.mode == PracticeMode.Memory && result.neatness > 0.7f -> Grade.Easy
        else -> Grade.Good
    }

    fun review(card: Card?, grade: Grade, today: Long): Card {
        val old = (card ?: Card(firstDay = today)).withMemory()
        val elapsed = today - old.lastDay
        // Writing a symbol several times in a row must not push it further away.
        if (old.intervalDays > 0 && elapsed <= 0 && grade != Grade.Again) return old.copy(reviews = old.reviews + 1)

        val isFirst = old.stability == 0.0
        // New symbols are written right after tracing them, so a neat result does not show that they are easy.
        val rating = if (isFirst && grade == Grade.Easy) Grade.Good else grade
        val stability = when {
            isFirst -> W[rating.ordinal]
            elapsed <= 0 -> stabilitySameDay(old.stability, rating)
            rating == Grade.Again -> stabilityAfterForgetting(old, recallChance(old.stability, elapsed))
            else -> stabilityAfterRecall(old, recallChance(old.stability, elapsed), rating)
        }.coerceAtLeast(MIN_STABILITY)
        val interval = if (rating == Grade.Again) 0 else intervalDays(stability)

        return old.copy(
            stability = stability,
            difficulty = if (isFirst) firstDifficulty(rating).coerceIn(1.0, 10.0) else nextDifficulty(old.difficulty, rating),
            intervalDays = interval,
            dueDay = today + interval,
            streak = if (rating == Grade.Again) 0 else old.streak + 1,
            reviews = old.reviews + 1,
            lapses = old.lapses + if (rating == Grade.Again && old.streak > 0) 1 else 0,
        )
    }

    /**
     * Converts a card that was scheduled with SM-2, which aimed for about 90% too, so its interval is the
     * stability. The difficulty is the one with which FSRS would lengthen the interval by the old ease.
     */
    private fun Card.withMemory(): Card {
        if (stability > 0 || intervalDays == 0) return copy(ease = null)
        val interval = intervalDays.toDouble()
        val growth = exp(W[8]) * interval.pow(-W[9]) * (exp(0.1 * W[10]) - 1)
        // Before FSRS, cards with the usual ease of 2.5 were saved without it.
        val oldEase = ease ?: 2.5f
        return copy(stability = interval, difficulty = (11 - (oldEase - 1) / growth).coerceIn(1.0, 10.0), ease = null)
    }

    /** The chance of remembering a symbol [days] after its last review. */
    private fun recallChance(stability: Double, days: Long): Double = (1 + FACTOR * days / stability).pow(DECAY)

    private fun intervalDays(stability: Double): Int =
        (stability / FACTOR * (DESIRED_RETENTION.pow(1 / DECAY) - 1)).roundToInt().coerceIn(1, MAX_INTERVAL)

    private fun stabilitySameDay(stability: Double, grade: Grade): Double {
        val change = exp(W[17] * (grade.ordinal - 2 + W[18])) * stability.pow(-W[19])
        return stability * if (grade == Grade.Again) change else max(change, 1.0)
    }

    private fun stabilityAfterForgetting(card: Card, recallChance: Double): Double = min(
        W[11] * card.difficulty.pow(-W[12]) * ((card.stability + 1).pow(W[13]) - 1) * exp((1 - recallChance) * W[14]),
        card.stability / exp(W[17] * W[18]),
    )

    private fun stabilityAfterRecall(card: Card, recallChance: Double, grade: Grade): Double {
        val bonus = when (grade) {
            Grade.Hard -> W[15]
            Grade.Easy -> W[16]
            else -> 1.0
        }
        val growth = exp(W[8]) * (11 - card.difficulty) * card.stability.pow(-W[9]) * (exp((1 - recallChance) * W[10]) - 1)
        return card.stability * (1 + growth * bonus)
    }

    private fun firstDifficulty(grade: Grade): Double = W[4] - exp(W[5] * grade.ordinal) + 1

    private fun nextDifficulty(difficulty: Double, grade: Grade): Double {
        val change = -W[6] * (grade.ordinal - 2)
        val damped = difficulty + (10 - difficulty) * change / 9
        return (W[7] * firstDifficulty(Grade.Easy) + (1 - W[7]) * damped).coerceIn(1.0, 10.0)
    }
}
