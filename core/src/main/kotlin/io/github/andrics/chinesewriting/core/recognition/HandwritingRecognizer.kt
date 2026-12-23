package io.github.andrics.chinesewriting.core.recognition

import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.geometry.resample
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Finds the symbols whose centre lines look most like a drawing.
 *
 * People use this to look up symbols that they can't write yet, so the order and the direction of the
 * strokes count only a little, and a stroke more or less is accepted.
 */
class HandwritingRecognizer(templates: Map<String, List<List<Point>>>) {
    private class Shape(val symbol: String, val strokes: Array<FloatArray>)

    private val byStrokeCount: Map<Int, List<Shape>> = templates
        .filterValues { strokes -> strokes.isNotEmpty() && strokes.all { it.isNotEmpty() } }
        .map { (symbol, strokes) -> Shape(symbol, normalize(strokes)) }
        .groupBy { it.strokes.size }

    fun recognize(strokes: List<List<Point>>, limit: Int): List<String> {
        val drawn = strokes.filter { it.isNotEmpty() }
        if (drawn.isEmpty()) return emptyList()
        val shape = normalize(drawn)
        val slack = if (drawn.size <= 3) 1 else 2
        return (drawn.size - slack..drawn.size + slack)
            .flatMap { byStrokeCount[it].orEmpty() }
            .map { it.symbol to cost(shape, it.strokes) }
            .sortedBy { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun cost(drawn: Array<FloatArray>, template: Array<FloatArray>): Float {
        // Pair up the closest strokes first. This is near enough to the best assignment here, and fast
        // enough to try thousands of templates while the user is drawing.
        // Each pair is packed into one number, distance first, so that sorting allocates nothing.
        val pairs = LongArray(drawn.size * template.size)
        for (i in drawn.indices) {
            for (j in template.indices) {
                val outOfOrder = abs(i.toFloat() / drawn.size - j.toFloat() / template.size) * ORDER_WEIGHT
                val distance = strokeDistance(drawn[i], template[j]) + outOfOrder
                pairs[i * template.size + j] =
                    ((distance * DISTANCE_UNITS).toLong() shl 32) or (i.toLong() shl 16) or j.toLong()
            }
        }
        pairs.sort()
        val usedDrawn = BooleanArray(drawn.size)
        val usedTemplate = BooleanArray(template.size)
        var total = 0f
        for (pair in pairs) {
            val i = (pair shr 16).toInt() and 0xFFFF
            val j = pair.toInt() and 0xFFFF
            if (usedDrawn[i] || usedTemplate[j]) continue
            usedDrawn[i] = true
            usedTemplate[j] = true
            total += (pair shr 32) / DISTANCE_UNITS
        }
        val unpaired = abs(drawn.size - template.size)
        return (total + unpaired * UNPAIRED_COST) / max(drawn.size, template.size)
    }

    private fun strokeDistance(a: FloatArray, b: FloatArray): Float {
        var forward = 0f
        var backward = 0f
        for (i in 0 until SAMPLES) {
            val x = a[2 * i]
            val y = a[2 * i + 1]
            forward += length(x - b[2 * i], y - b[2 * i + 1])
            val r = SAMPLES - 1 - i
            backward += length(x - b[2 * r], y - b[2 * r + 1])
        }
        return min(forward, backward + REVERSED_COST * SAMPLES) / SAMPLES
    }

    /** Much faster than hypot, which guards against overflow that can't happen here. */
    private fun length(x: Float, y: Float) = sqrt(x * x + y * y)

    /** Fits the drawing into a unit box, so that it can be drawn at any size and place. */
    private fun normalize(strokes: List<List<Point>>): Array<FloatArray> {
        val left = strokes.minOf { s -> s.minOf { it.x } }
        val top = strokes.minOf { s -> s.minOf { it.y } }
        val width = strokes.maxOf { s -> s.maxOf { it.x } } - left
        val height = strokes.maxOf { s -> s.maxOf { it.y } } - top
        val size = max(max(width, height), 1f)
        // Stretch narrow drawings a little, but keep 一 flat and 丨 thin.
        val scaleX = 1f / max(width, size * MIN_ASPECT)
        val scaleY = 1f / max(height, size * MIN_ASPECT)
        val offsetX = (1f - width * scaleX) / 2
        val offsetY = (1f - height * scaleY) / 2
        return Array(strokes.size) { index ->
            val line = strokes[index].resample(SAMPLES)
            FloatArray(SAMPLES * 2) { i ->
                val point = line[i / 2]
                if (i % 2 == 0) (point.x - left) * scaleX + offsetX else (point.y - top) * scaleY + offsetY
            }
        }
    }

    private companion object {
        const val SAMPLES = 8
        const val MIN_ASPECT = 0.6f
        const val ORDER_WEIGHT = 0.08f
        const val REVERSED_COST = 0.06f
        const val UNPAIRED_COST = 0.35f
        const val DISTANCE_UNITS = 100_000f
    }
}
