package io.github.andrics.chinesewriting.core.progress

import kotlin.math.max
import kotlin.math.min

/*
 * Combines the progress of two devices. Neither side is trusted more, and merging the same backup twice
 * changes nothing. That is why counters take the higher value instead of the sum: after the first merge
 * both sides already contain what the other one counted.
 */

fun Progress.merge(other: Progress): Progress =
    copy(systems = (systems.keys + other.systems.keys).associateWith { this[it].merge(other[it]) })

fun SystemProgress.merge(other: SystemProgress) = SystemProgress(
    cards = cards.mergeWith(other.cards, Card::merge),
    days = days.mergeWith(other.days, DayStats::merge),
    favorites = (favorites + other.favorites).distinct(),
    // Continue where the last practice was.
    lastUnitId = if (other.lastDay > lastDay) other.lastUnitId ?: lastUnitId else lastUnitId ?: other.lastUnitId,
)

private val SystemProgress.lastDay get() = days.keys.maxOrNull() ?: Long.MIN_VALUE

private fun <K, V> Map<K, V>.mergeWith(other: Map<K, V>, merge: (V, V) -> V): Map<K, V> {
    val merged = toMutableMap()
    for ((key, value) in other) merged[key] = merged[key]?.let { merge(it, value) } ?: value
    return merged
}

private fun DayStats.merge(other: DayStats) = DayStats(
    written = max(written, other.written),
    strokes = max(strokes, other.strokes),
    learned = max(learned, other.learned),
    perfect = max(perfect, other.perfect),
)

private fun Card.merge(other: Card) = mergeSchedule(this, other).copy(
    reviews = max(reviews, other.reviews),
    lapses = max(lapses, other.lapses),
    firstDay = min(firstDay, other.firstDay),
    bestStars = max(bestStars, other.bestStars),
)

// The interval compares cards from before and after the switch to FSRS, because older ones have no stability yet.
private val byStrength = compareBy<Card>(
    { it.intervalDays }, { it.stability }, { it.dueDay }, { it.streak }, { -it.difficulty }, { it.ease },
)
private val byRecency = compareBy<Card>({ it.lastDay }, { it.lapses }, { it.streak == 0 }).then(byStrength)

/** Picks one of the two, because the fields of a schedule only make sense together. */
private fun mergeSchedule(a: Card, b: Card): Card {
    // A symbol that was only traced says nothing about how well it is remembered.
    if ((a.reviews == 0) != (b.reviews == 0)) return if (a.reviews == 0) b else a

    val (older, newer) = if (byRecency.compare(a, b) <= 0) a to b else b to a
    val wasForgotten = newer.reviews > 0 && newer.streak == 0 || newer.lapses > older.lapses
    if (wasForgotten) return newer
    // It was still known at the last review, so what the other device had built up is still valid.
    return maxOf(a, b, byStrength)
}
