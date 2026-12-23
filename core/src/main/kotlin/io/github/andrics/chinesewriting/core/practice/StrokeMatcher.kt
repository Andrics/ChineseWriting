package io.github.andrics.chinesewriting.core.practice

import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.geometry.distanceTo
import io.github.andrics.chinesewriting.core.geometry.frechetDistance
import io.github.andrics.chinesewriting.core.geometry.normalizedShape
import io.github.andrics.chinesewriting.core.geometry.pathLength
import io.github.andrics.chinesewriting.core.geometry.resample
import io.github.andrics.chinesewriting.core.model.Glyph
import io.github.andrics.chinesewriting.core.model.Stroke

/** How closely a drawn stroke has to follow the model. Larger factors forgive more. */
enum class Strictness(val tolerance: Float) {
    Relaxed(1.35f),
    Normal(1f),
    Strict(0.7f),
}

sealed interface MatchResult {
    /** @property neatness how close the stroke was to the model, from 0 to 1 */
    data class Correct(val neatness: Float) : MatchResult

    /** The right stroke, drawn from its end to its start. */
    data object Backwards : MatchResult

    /** A stroke that belongs to the glyph, but later on. */
    data class WrongOrder(val strokeIndex: Int) : MatchResult

    /** The start of the right stroke, lifted too early. */
    data object TooShort : MatchResult

    data object Wrong : MatchResult
}

/** Compares drawn strokes with the centre lines of a glyph. */
class StrokeMatcher(private val strictness: Strictness = Strictness.Normal) {

    fun match(drawn: List<Point>, glyph: Glyph, strokeIndex: Int): MatchResult {
        val line = drawn.withoutRepeats()
        if (line.size < 2) return MatchResult.Wrong
        val expected = glyph.strokes[strokeIndex]
        val neatness = fit(line, expected)

        // Neighbouring strokes can be so alike that one drawn slightly off fits both. It is the wrong
        // one only when a later stroke is clearly the better fit.
        val later = (strokeIndex + 1 until glyph.strokes.size)
            .map { it to fit(line, glyph.strokes[it]) }
            .filter { it.second != null }
            .maxByOrNull { it.second!! }
        if (neatness != null) {
            if (later != null && later.second!! > neatness + CLEARLY_BETTER) {
                return MatchResult.WrongOrder(later.first)
            }
            return MatchResult.Correct(neatness)
        }
        if (fit(line.asReversed(), expected) != null) return MatchResult.Backwards
        if (later != null) return MatchResult.WrongOrder(later.first)
        if (isBeginningOf(line, expected)) return MatchResult.TooShort
        return MatchResult.Wrong
    }

    /** How well the line fits the stroke, from 0 to 1, or null if it is not this stroke. */
    private fun fit(line: List<Point>, stroke: Stroke): Float? {
        val tolerance = strictness.tolerance
        val median = stroke.median
        val medianLength = median.pathLength()
        val lineLength = line.pathLength()

        // Dots are hard to draw at an exact length, so short strokes get a constant allowance.
        if (lineLength + LENGTH_ALLOWANCE < medianLength * MIN_LENGTH_RATIO) return null
        if (lineLength > (medianLength + LENGTH_ALLOWANCE) * MAX_LENGTH_RATIO) return null

        val samples = line.resample(SAMPLES)
        val target = median.resample(SAMPLES)
        val position = samples.indices.map { samples[it].distanceTo(target[it]) }.average().toFloat()
        val offLine = samples.map { median.distanceTo(it) }.average().toFloat()
        if (offLine > MAX_OFF_LINE * tolerance || position > MAX_POSITION * tolerance) return null
        if (samples.first().distanceTo(target.first()) > MAX_END_DISTANCE * tolerance) return null
        if (samples.last().distanceTo(target.last()) > MAX_END_DISTANCE * tolerance) return null

        // Within a dot, the hand's jitter is as large as the stroke, so only its overall direction counts.
        val isShort = medianLength <= SHORT_STROKE
        val chord = if (isShort) SAMPLES - 1 else CHORD
        if (directionSimilarity(samples, target, chord) < MIN_DIRECTION / tolerance) return null
        if (!isShort) {
            val shape = frechetDistance(line.normalizedShape(), median.normalizedShape())
            if (shape > MAX_SHAPE * tolerance) return null
        }
        return (1f - position / (MAX_POSITION * 1.35f)).coerceIn(0f, 1f)
    }

    private fun isBeginningOf(line: List<Point>, stroke: Stroke): Boolean {
        val length = line.pathLength()
        return length < stroke.median.pathLength() &&
            line.first().distanceTo(stroke.median.first()) < MAX_END_DISTANCE &&
            line.resample(SAMPLES).all { stroke.median.distanceTo(it) < MAX_OFF_LINE }
    }

    /** Mean cosine between the directions of the lines over [chord] samples at a time, from -1 to 1. */
    private fun directionSimilarity(a: List<Point>, b: List<Point>, chord: Int): Float {
        var sum = 0f
        var count = 0
        for (i in 0 until SAMPLES - chord) {
            val u = a[i + chord] - a[i]
            val v = b[i + chord] - b[i]
            val lengths = u.distanceTo(ORIGIN) * v.distanceTo(ORIGIN)
            if (lengths > 0f) {
                sum += (u.x * v.x + u.y * v.y) / lengths
                count++
            }
        }
        return if (count == 0) 0f else sum / count
    }

    private fun List<Point>.withoutRepeats() = filterIndexed { i, point -> i == 0 || point != this[i - 1] }

    private companion object {
        const val SAMPLES = 20
        const val CHORD = 4
        const val MIN_LENGTH_RATIO = 0.45f
        const val MAX_LENGTH_RATIO = 1.9f
        const val LENGTH_ALLOWANCE = 45f
        const val MAX_OFF_LINE = 105f
        const val MAX_POSITION = 150f
        const val MAX_END_DISTANCE = 210f
        const val MIN_DIRECTION = 0.55f
        const val MAX_SHAPE = 0.95f
        const val SHORT_STROKE = 240f
        const val CLEARLY_BETTER = 0.25f
        val ORIGIN = Point(0f, 0f)
    }
}
