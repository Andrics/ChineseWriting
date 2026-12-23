package io.github.andrics.chinesewriting.core.progress

import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeResult
import kotlin.math.max
import kotlinx.serialization.Serializable

@Serializable
data class DayStats(val written: Int = 0, val strokes: Int = 0, val learned: Int = 0, val perfect: Int = 0)

/** Progress in one writing system. */
@Serializable
data class SystemProgress(
    val cards: Map<String, Card> = emptyMap(),
    val days: Map<Long, DayStats> = emptyMap(),
    /** In the order in which they were added. */
    val favorites: List<String> = emptyList(),
    val lastUnitId: String? = null,
) {
    fun record(result: PracticeResult, today: Long): SystemProgress {
        val old = cards[result.symbol]
        val day = days[today] ?: DayStats()
        // Tracing teaches the stroke order but does not show that it was remembered, so it only puts
        // a new symbol into the review queue.
        val card = when {
            result.mode != PracticeMode.Trace -> Scheduler.review(old, Scheduler.grade(result), today)
            old == null -> Card(firstDay = today, dueDay = today)
            else -> old
        }
        return copy(
            cards = cards + (result.symbol to card.copy(bestStars = max(card.bestStars, result.stars))),
            days = days + (
                today to day.copy(
                    written = day.written + 1,
                    strokes = day.strokes + result.strokeCount,
                    learned = day.learned + if (old == null) 1 else 0,
                    perfect = day.perfect + if (result.stars == 3) 1 else 0,
                )
                ),
        )
    }

    fun due(today: Long): List<String> =
        cards.entries.filter { it.value.isDue(today) }.sortedBy { it.value.dueDay }.map { it.key }

    fun today(today: Long): DayStats = days[today] ?: DayStats()

    /** Days in a row with practice. A day that is not over yet does not break the streak. */
    fun streak(today: Long): Int {
        var day = if (days.containsKey(today)) today else today - 1
        var count = 0
        while (days.containsKey(day)) {
            count++
            day--
        }
        return count
    }

    fun longestStreak(): Int {
        var best = 0
        var run = 0
        var previous: Long? = null
        for (day in days.keys.sorted()) {
            run = if (previous == day - 1) run + 1 else 1
            best = max(best, run)
            previous = day
        }
        return best
    }

    val isEmpty get() = cards.isEmpty() && days.isEmpty() && favorites.isEmpty()

    fun toggleFavorite(symbol: String): SystemProgress =
        copy(favorites = if (symbol in favorites) favorites - symbol else favorites + symbol)
}

/** Everything the app saves about learning, for all writing systems. This is also the backup format. */
@Serializable
data class Progress(val version: Int = VERSION, val systems: Map<String, SystemProgress> = emptyMap()) {
    val isEmpty get() = systems.values.all { it.isEmpty }

    operator fun get(systemId: String): SystemProgress = systems[systemId] ?: SystemProgress()

    fun update(systemId: String, change: (SystemProgress) -> SystemProgress): Progress =
        copy(systems = systems + (systemId to change(this[systemId])))

    companion object {
        const val VERSION = 1
    }
}
