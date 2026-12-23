package io.github.andrics.chinesewriting.core.model

import io.github.andrics.chinesewriting.core.geometry.Point

/** One drawing command of an outline. The points are in glyph space. */
sealed interface PathCommand {
    data class MoveTo(val to: Point) : PathCommand
    data class LineTo(val to: Point) : PathCommand
    data class QuadTo(val control: Point, val to: Point) : PathCommand
    data class CubicTo(val control1: Point, val control2: Point, val to: Point) : PathCommand
    data object Close : PathCommand
}

/**
 * One stroke of a glyph.
 *
 * @property outline the filled shape of the stroke, as a brush would leave it
 * @property median the centre line, in the direction in which the stroke is written
 */
class Stroke(val outline: List<PathCommand>, val median: List<Point>)

/** The written form of a symbol: its strokes in the order in which they are written. */
class Glyph(val symbol: String, val strokes: List<Stroke>)
