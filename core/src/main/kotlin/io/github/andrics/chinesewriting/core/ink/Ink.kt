package io.github.andrics.chinesewriting.core.ink

import io.github.andrics.chinesewriting.core.geometry.Point
import kotlin.math.hypot
import kotlin.math.min

/** A point of drawn ink with the width of the line there. */
data class InkPoint(val x: Float, val y: Float, val width: Float) {
    fun toPoint() = Point(x, y)
}

/**
 * Turns pointer movement into a line that swells and thins like a brush.
 *
 * A pen reports how hard it is pressed. Fingers don't in a useful way, so their speed stands in for
 * pressure: a quick movement leaves a thinner line.
 */
class InkBrush(private val size: Float) {
    private var last: InkPoint? = null
    private var lastTime = 0L

    fun point(x: Float, y: Float, timeMillis: Long, pressure: Float, isPen: Boolean): InkPoint {
        val previous = last
        val force = when {
            isPen -> pressure.coerceIn(0f, 1f)
            previous == null -> 0.6f
            else -> {
                val elapsed = (timeMillis - lastTime).coerceAtLeast(1)
                val speed = hypot(x - previous.x, y - previous.y) / size / elapsed
                (0.85f - speed * 2.5f).coerceIn(0.35f, 0.85f)
            }
        }
        val target = size * (MIN_WIDTH + (MAX_WIDTH - MIN_WIDTH) * force)
        // Follow slowly, because sudden changes of the width look like beads on a string.
        val width = if (previous == null) target else previous.width + (target - previous.width) * SMOOTHING
        return InkPoint(x, y, width).also {
            last = it
            lastTime = timeMillis
        }
    }

    private companion object {
        const val MIN_WIDTH = 0.3f
        const val MAX_WIDTH = 1.5f
        const val SMOOTHING = 0.25f
    }
}

/** Thins the last part of a line, like a brush that is lifted off the paper. */
fun List<InkPoint>.withTaperedEnd(): List<InkPoint> {
    val count = min(TAPER_POINTS, size / 3)
    if (count == 0) return this
    return mapIndexed { index, point ->
        val remaining = size - 1 - index
        if (remaining >= count) point else point.copy(width = point.width * (0.45f + 0.55f * remaining / count))
    }
}

private const val TAPER_POINTS = 8

enum class PenInput {
    /** Fingers can draw, but not while a pen is in use. */
    Auto,

    /** Only a pen can draw. */
    PenOnly,

    /** Pen and fingers can always draw. */
    PenAndFinger,
}

/** Decides which contacts are meant to draw, so that a palm on the screen leaves no ink. */
class PalmGuard(private val mode: PenInput) {
    private var lastPenTime: Long? = null

    /** Call for every pen event, including hovering, which starts before the palm touches down. */
    fun penSeen(timeMillis: Long) {
        lastPenTime = timeMillis
    }

    fun accepts(isPen: Boolean, timeMillis: Long): Boolean = isPen || when (mode) {
        PenInput.PenAndFinger -> true
        PenInput.PenOnly -> false
        PenInput.Auto -> lastPenTime.let { it == null || timeMillis - it > PEN_IN_USE_MILLIS }
    }

    private companion object {
        const val PEN_IN_USE_MILLIS = 5_000L
    }
}
