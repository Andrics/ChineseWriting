package io.github.andrics.chinesewriting.chinese

import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.model.Glyph
import io.github.andrics.chinesewriting.core.model.PathCommand
import io.github.andrics.chinesewriting.core.model.Stroke
import java.nio.ByteBuffer

/**
 * Random access to the stroke data that tools/build_chinese_data.py packs.
 *
 * `strokes.idx` is a count followed by (code point, offset) pairs, sorted by code point.
 * `strokes.bin` holds one record per character at these offsets. All its numbers are zigzag varints,
 * and each coordinate is stored as the difference from the one before.
 */
internal class StrokeArchive(index: ByteArray, private val data: ByteArray) {
    private val codePoints: IntArray
    private val offsets: IntArray

    init {
        val buffer = ByteBuffer.wrap(index)
        val count = buffer.int
        codePoints = IntArray(count)
        offsets = IntArray(count)
        for (i in 0 until count) {
            codePoints[i] = buffer.int
            offsets[i] = buffer.int
        }
    }

    fun glyph(symbol: String): Glyph? {
        if (symbol.isEmpty() || symbol.codePointCount(0, symbol.length) != 1) return null
        val position = codePoints.binarySearch(symbol.codePointAt(0))
        if (position < 0) return null
        val reader = Reader(offsets[position])
        return Glyph(symbol, List(reader.int()) { reader.stroke() })
    }

    private inner class Reader(private var position: Int) {
        private var x = 0
        private var y = 0

        fun int(): Int {
            var value = 0
            var shift = 0
            while (true) {
                val byte = data[position++].toInt()
                value = value or ((byte and 0x7F) shl shift)
                if (byte >= 0) break
                shift += 7
            }
            return (value ushr 1) xor -(value and 1)
        }

        fun stroke(): Stroke {
            startLine()
            val outline = List(int()) {
                when (val code = data[position++].toInt()) {
                    0 -> PathCommand.MoveTo(point())
                    1 -> PathCommand.LineTo(point())
                    2 -> PathCommand.QuadTo(point(), point())
                    3 -> PathCommand.CubicTo(point(), point(), point())
                    4 -> PathCommand.Close
                    else -> error("Unknown path command $code")
                }
            }
            startLine()
            return Stroke(outline, List(int()) { point() })
        }

        private fun startLine() {
            x = 0
            y = 0
        }

        private fun point(): Point {
            x += int()
            y += int()
            return Point(x.toFloat(), y.toFloat())
        }
    }
}

/** Reads `medians.bin`: the centre lines of all characters at a quarter of the resolution. */
internal fun readMedians(bytes: ByteArray): Map<String, List<List<Point>>> {
    val buffer = ByteBuffer.wrap(bytes)
    fun byte() = buffer.get().toInt() and 0xFF
    return buildMap {
        repeat(buffer.int) {
            val symbol = String(Character.toChars(buffer.int))
            put(symbol, List(byte()) { List(byte()) { Point(byte() * 4f, byte() * 4f) } })
        }
    }
}
