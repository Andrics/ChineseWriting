package io.github.andrics.chinesewriting.core.practice

import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.model.Glyph

/** How much help the writer gets. */
enum class PracticeMode {
    /** The glyph is visible and the next stroke is marked. */
    Trace,

    /** A faint outline shows where the strokes go, but not their order. */
    Outline,

    /** Nothing is shown until the writer asks or gets stuck. */
    Memory,
}

data class StrokeAttempt(val points: List<Point>, val result: MatchResult)

data class PracticeResult(
    val symbol: String,
    val mode: PracticeMode,
    val strokeCount: Int,
    /** Strokes that needed more than one try or a hint. */
    val missedStrokes: Set<Int>,
    val hints: Int,
    /** Mean closeness of the accepted strokes to the model, from 0 to 1. */
    val neatness: Float,
) {
    /** Share of strokes written correctly at the first try, from 0 to 1. */
    val accuracy: Float = if (strokeCount == 0) 0f else 1f - missedStrokes.size.toFloat() / strokeCount

    /** One to three. */
    val stars: Int = when {
        missedStrokes.isEmpty() -> 3
        accuracy >= 0.7f -> 2
        else -> 1
    }
}

/** An immutable snapshot of a session, so that the UI can observe it. */
data class PracticeState(
    val symbol: String,
    val mode: PracticeMode,
    val strokeCount: Int,
    /** Index of the stroke that is expected next. Equal to [strokeCount] when finished. */
    val nextStroke: Int = 0,
    /** What was drawn for each accepted stroke. */
    val accepted: List<List<Point>> = emptyList(),
    val missesOnStroke: Int = 0,
    val missedStrokes: Set<Int> = emptySet(),
    val hints: Int = 0,
    val lastAttempt: StrokeAttempt? = null,
    /** True while the next stroke should be shown, because it was asked for or missed repeatedly. */
    val showHint: Boolean = false,
    val result: PracticeResult? = null,
) {
    val isFinished get() = result != null
}

/** Walks a writer through one glyph, stroke by stroke. */
class PracticeSession(
    private val glyph: Glyph,
    private val mode: PracticeMode,
    private val matcher: StrokeMatcher = StrokeMatcher(),
    /** Show the next stroke after this many misses in a row. */
    private val missesBeforeHint: Int = 2,
) {
    private val neatness = mutableListOf<Float>()

    var state = start()
        private set

    fun submit(points: List<Point>): MatchResult? {
        if (state.isFinished) return null
        val result = matcher.match(points, glyph, state.nextStroke)
        val attempt = StrokeAttempt(points, result)
        state = if (result is MatchResult.Correct) {
            neatness += result.neatness
            accept(attempt)
        } else {
            val misses = state.missesOnStroke + 1
            state.copy(
                missesOnStroke = misses,
                missedStrokes = state.missedStrokes + state.nextStroke,
                lastAttempt = attempt,
                showHint = state.showHint || misses >= missesBeforeHint,
            )
        }
        return result
    }

    /** Shows the next stroke. In every mode but tracing, the stroke then counts as missed. */
    fun hint() {
        if (state.isFinished || state.showHint) return
        state = state.copy(
            showHint = true,
            hints = state.hints + 1,
            missedStrokes = if (mode == PracticeMode.Trace) state.missedStrokes else state.missedStrokes + state.nextStroke,
        )
    }

    /** Takes back the last accepted stroke. Its misses stay on record. */
    fun undo() {
        if (state.isFinished || state.nextStroke == 0) return
        neatness.removeAt(neatness.lastIndex)
        state = state.copy(
            nextStroke = state.nextStroke - 1,
            accepted = state.accepted.dropLast(1),
            missesOnStroke = 0,
            lastAttempt = null,
            showHint = false,
        )
    }

    fun restart() {
        neatness.clear()
        state = start()
    }

    private fun start() = PracticeState(glyph.symbol, mode, glyph.strokes.size)

    private fun accept(attempt: StrokeAttempt): PracticeState {
        val next = state.nextStroke + 1
        return state.copy(
            nextStroke = next,
            accepted = state.accepted + listOf(attempt.points),
            missesOnStroke = 0,
            lastAttempt = attempt,
            showHint = false,
            result = if (next < glyph.strokes.size) null else PracticeResult(
                symbol = glyph.symbol,
                mode = mode,
                strokeCount = glyph.strokes.size,
                missedStrokes = state.missedStrokes,
                hints = state.hints,
                neatness = neatness.average().toFloat(),
            ),
        )
    }
}
