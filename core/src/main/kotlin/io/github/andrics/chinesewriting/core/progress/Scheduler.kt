package io.github.andrics.chinesewriting.core.progress

import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeResult
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

enum class Grade { Again, Hard, Good, Easy }

/** What is remembered about one symbol. Days are counted since 1970-01-01 in the user's time zone. */
@Serializable
data class Card(
    val ease: Float = 2.5f,
    val intervalDays: Int = 0,
    val dueDay: Long = 0,
    /** Successful reviews in a row. */
    val streak: Int = 0,
    val reviews: Int = 0,
    val lapses: Int = 0,
    val firstDay: Long = 0,
    val bestStars: Int = 0,
) {
    fun isDue(today: Long) = dueDay <= today

    val isMastered get() = intervalDays >= MASTERED_DAYS

    companion object {
        const val MASTERED_DAYS = 21
    }
}

/** Decides when a symbol should come back, with the SM-2 family of rules. */
object Scheduler {
    private const val MIN_EASE = 1.3f
    private const val MAX_INTERVAL = 365

    fun grade(result: PracticeResult): Grade = when {
        result.accuracy < 0.6f -> Grade.Again
        result.missedStrokes.isNotEmpty() -> Grade.Hard
        result.mode == PracticeMode.Memory && result.neatness > 0.7f -> Grade.Easy
        else -> Grade.Good
    }

    fun review(card: Card?, grade: Grade, today: Long): Card {
        val old = card ?: Card(firstDay = today)
        // Practising a symbol again before it is due must not push it further away.
        val early = card != null && !card.isDue(today)
        if (early && grade != Grade.Again) return old.copy(reviews = old.reviews + 1)

        val ease = when (grade) {
            Grade.Again -> old.ease - 0.2f
            Grade.Hard -> old.ease - 0.15f
            Grade.Good -> old.ease
            Grade.Easy -> old.ease + 0.1f
        }.coerceIn(MIN_EASE, 3f)

        val interval = when {
            grade == Grade.Again -> 0
            old.streak == 0 -> if (grade == Grade.Easy) 2 else 1
            old.streak == 1 -> if (grade == Grade.Hard) 2 else 4
            grade == Grade.Hard -> (old.intervalDays * 1.2f).roundToInt().coerceAtLeast(old.intervalDays + 1)
            else -> (old.intervalDays * ease).roundToInt()
        }.coerceAtMost(MAX_INTERVAL)

        return old.copy(
            ease = ease,
            intervalDays = interval,
            dueDay = today + interval,
            streak = if (grade == Grade.Again) 0 else old.streak + 1,
            reviews = old.reviews + 1,
            lapses = old.lapses + if (grade == Grade.Again && old.streak > 0) 1 else 0,
        )
    }
}
