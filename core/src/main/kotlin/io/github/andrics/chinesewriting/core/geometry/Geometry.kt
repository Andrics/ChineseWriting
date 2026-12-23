package io.github.andrics.chinesewriting.core.geometry

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A point in glyph space: a [GLYPH_SIZE] square with the origin at the top left and y pointing down. */
data class Point(val x: Float, val y: Float) {
    operator fun plus(other: Point) = Point(x + other.x, y + other.y)
    operator fun minus(other: Point) = Point(x - other.x, y - other.y)
    operator fun times(factor: Float) = Point(x * factor, y * factor)

    fun distanceTo(other: Point): Float = sqrt((x - other.x) * (x - other.x) + (y - other.y) * (y - other.y))
}

/** Side of the square that every glyph is defined in. */
const val GLYPH_SIZE = 1024f

data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
}

fun List<Point>.bounds(): Bounds {
    require(isNotEmpty()) { "An empty list has no bounds" }
    var left = Float.MAX_VALUE
    var top = Float.MAX_VALUE
    var right = -Float.MAX_VALUE
    var bottom = -Float.MAX_VALUE
    for (point in this) {
        left = min(left, point.x)
        top = min(top, point.y)
        right = max(right, point.x)
        bottom = max(bottom, point.y)
    }
    return Bounds(left, top, right, bottom)
}

fun List<Point>.pathLength(): Float {
    var length = 0f
    for (i in 1 until size) length += this[i - 1].distanceTo(this[i])
    return length
}

/** Returns [count] points spaced evenly along the polyline, keeping both ends. */
fun List<Point>.resample(count: Int): List<Point> {
    require(count >= 2) { "Need at least two samples" }
    require(isNotEmpty()) { "Cannot resample an empty line" }
    val total = pathLength()
    if (total == 0f) return List(count) { first() }

    val result = ArrayList<Point>(count)
    var segment = 0
    var walked = 0f
    for (i in 0 until count - 1) {
        val target = total * i / (count - 1)
        var length = this[segment].distanceTo(this[segment + 1])
        while (walked + length < target && segment < size - 2) {
            walked += length
            segment++
            length = this[segment].distanceTo(this[segment + 1])
        }
        val t = if (length == 0f) 0f else ((target - walked) / length).coerceIn(0f, 1f)
        result += this[segment] + (this[segment + 1] - this[segment]) * t
    }
    result += last()
    return result
}

/** The part of the polyline up to [fraction] of its length. */
fun List<Point>.takeFraction(fraction: Float): List<Point> {
    if (size < 2 || fraction >= 1f) return this
    if (fraction <= 0f) return take(1)
    var remaining = pathLength() * fraction
    val result = arrayListOf(first())
    for (i in 1 until size) {
        val length = this[i - 1].distanceTo(this[i])
        if (length >= remaining) {
            val t = if (length == 0f) 0f else remaining / length
            result += this[i - 1] + (this[i] - this[i - 1]) * t
            return result
        }
        remaining -= length
        result += this[i]
    }
    return result
}

fun distanceToSegment(point: Point, start: Point, end: Point): Float {
    val direction = end - start
    val lengthSquared = direction.x * direction.x + direction.y * direction.y
    if (lengthSquared == 0f) return point.distanceTo(start)
    val offset = point - start
    val t = ((offset.x * direction.x + offset.y * direction.y) / lengthSquared).coerceIn(0f, 1f)
    return point.distanceTo(start + direction * t)
}

fun List<Point>.distanceTo(point: Point): Float {
    if (size == 1) return first().distanceTo(point)
    var best = Float.MAX_VALUE
    for (i in 1 until size) best = min(best, distanceToSegment(point, this[i - 1], this[i]))
    return best
}

/**
 * Discrete Fréchet distance: the shortest leash that lets two walkers follow both lines without going
 * back. Unlike an average of distances, it respects the order in which the points were drawn.
 */
fun frechetDistance(a: List<Point>, b: List<Point>): Float {
    val previous = FloatArray(b.size)
    val current = FloatArray(b.size)
    for (i in a.indices) {
        for (j in b.indices) {
            val distance = a[i].distanceTo(b[j])
            current[j] = when {
                i == 0 && j == 0 -> distance
                i == 0 -> max(current[j - 1], distance)
                j == 0 -> max(previous[0], distance)
                else -> max(min(min(previous[j], previous[j - 1]), current[j - 1]), distance)
            }
        }
        current.copyInto(previous)
    }
    return previous.last()
}

/** Moves the line to its centre and scales it to unit size, so that only its shape remains. */
fun List<Point>.normalizedShape(samples: Int = 24): List<Point> {
    val line = resample(samples)
    val center = line.reduce(Point::plus) * (1f / line.size)
    val spread = line.map { it.distanceTo(center) }.average().toFloat()
    if (spread == 0f) return line.map { Point(0f, 0f) }
    return line.map { (it - center) * (1f / spread) }
}
