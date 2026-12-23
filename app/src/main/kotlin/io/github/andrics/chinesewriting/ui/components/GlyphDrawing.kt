package io.github.andrics.chinesewriting.ui.components

import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.core.geometry.GLYPH_SIZE
import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.geometry.takeFraction
import io.github.andrics.chinesewriting.core.ink.InkPoint
import io.github.andrics.chinesewriting.core.model.Glyph
import io.github.andrics.chinesewriting.core.model.PathCommand
import io.github.andrics.chinesewriting.core.model.WritingSystem
import io.github.andrics.chinesewriting.settings.GridStyle
import io.github.andrics.chinesewriting.ui.LocalServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A glyph with its outlines converted for drawing. */
class DrawableGlyph(val glyph: Glyph) {
    val outlines: List<Path> = glyph.strokes.map { it.outline.toPath() }

    private fun List<PathCommand>.toPath() = Path().also { path ->
        for (command in this) {
            when (command) {
                is PathCommand.MoveTo -> path.moveTo(command.to.x, command.to.y)
                is PathCommand.LineTo -> path.lineTo(command.to.x, command.to.y)
                is PathCommand.QuadTo ->
                    path.quadraticTo(command.control.x, command.control.y, command.to.x, command.to.y)
                is PathCommand.CubicTo -> path.cubicTo(
                    command.control1.x, command.control1.y,
                    command.control2.x, command.control2.y,
                    command.to.x, command.to.y,
                )
                PathCommand.Close -> path.close()
            }
        }
    }
}

/** Loads glyphs off the main thread and keeps the recent ones. */
class GlyphCache(private val system: WritingSystem) {
    private val cache = LruCache<String, DrawableGlyph>(600)

    fun cached(symbol: String): DrawableGlyph? = cache[symbol]

    suspend fun load(symbol: String): DrawableGlyph? = cached(symbol) ?: withContext(Dispatchers.IO) {
        system.glyph(symbol)?.let(::DrawableGlyph)?.also { cache.put(symbol, it) }
    }
}

@Composable
fun rememberGlyph(symbol: String): State<DrawableGlyph?> {
    val glyphs = LocalServices.current.glyphs
    return produceState(glyphs.cached(symbol), symbol) { value = glyphs.load(symbol) }
}

/** Draws a whole symbol from its stroke data, in the hand the user is learning. */
@Composable
fun GlyphImage(symbol: String, color: Color, modifier: Modifier = Modifier) {
    val glyph by rememberGlyph(symbol)
    Canvas(modifier.aspectRatio(1f)) {
        glyph?.let { drawStrokes(it, it.outlines.indices, color) }
    }
}

/** Runs [draw] in glyph space, scaled to fill this square. */
inline fun DrawScope.inGlyphSpace(crossinline draw: DrawScope.() -> Unit) {
    val scale = size.minDimension / GLYPH_SIZE
    withTransform({ scale(scale, scale, Offset.Zero) }) { draw() }
}

fun DrawScope.drawStrokes(glyph: DrawableGlyph, strokes: IntRange, color: Color) = inGlyphSpace {
    for (index in strokes) drawPath(glyph.outlines[index], color)
}

/** Draws the first [fraction] of a stroke, as if a brush were writing it. */
fun DrawScope.drawPartialStroke(glyph: DrawableGlyph, index: Int, fraction: Float, color: Color) {
    if (fraction <= 0f) return
    inGlyphSpace {
        if (fraction >= 1f) {
            drawPath(glyph.outlines[index], color)
        } else {
            val line = glyph.glyph.strokes[index].median.takeFraction(fraction)
            clipPath(glyph.outlines[index]) {
                drawPath(line.toLinePath(), color, style = Stroke(BRUSH_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** Marks where a stroke starts and which way it goes. */
fun DrawScope.drawStrokeGuide(median: List<Point>, color: Color) = inGlyphSpace {
    drawPath(
        median.toLinePath(),
        color,
        style = Stroke(9f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 24f))),
    )
    drawCircle(color, radius = 26f, center = median.first().toOffset())
    val tip = median.last()
    val from = median.takeFraction(0.8f).last()
    val length = tip.distanceTo(from)
    if (length > 1f) {
        val along = (tip - from) * (1f / length)
        val across = Point(-along.y, along.x)
        val back = tip - along * 38f
        drawPath(listOf(back + across * 26f, tip, back - across * 26f).toLinePath(), color, style = Stroke(11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Draws ink whose points are in this scope's own coordinates. */
fun DrawScope.drawInk(points: List<InkPoint>, color: Color) {
    if (points.size == 1) drawCircle(color, points[0].width / 2, Offset(points[0].x, points[0].y))
    for (i in 1 until points.size) {
        val from = points[i - 1]
        val to = points[i]
        drawLine(color, Offset(from.x, from.y), Offset(to.x, to.y), (from.width + to.width) / 2, StrokeCap.Round)
    }
}

/** Draws the guide lines of a writing square. */
fun DrawScope.drawGrid(style: GridStyle, color: Color, topLeft: Offset = Offset.Zero, side: Float = size.minDimension) {
    val thin = 1.dp.toPx()
    val dashes = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(
        color,
        topLeft + Offset(x1 * side, y1 * side),
        topLeft + Offset(x2 * side, y2 * side),
        thin,
        pathEffect = dashes,
    )
    when (style) {
        GridStyle.Rice, GridStyle.Field -> {
            line(0.5f, 0f, 0.5f, 1f)
            line(0f, 0.5f, 1f, 0.5f)
            if (style == GridStyle.Rice) {
                line(0f, 0f, 1f, 1f)
                line(1f, 0f, 0f, 1f)
            }
        }
        GridStyle.Nine -> for (third in listOf(1f / 3, 2f / 3)) {
            line(third, 0f, third, 1f)
            line(0f, third, 1f, third)
        }
        GridStyle.Plain -> Unit
    }
    drawRect(color, topLeft, Size(side, side), style = Stroke(1.5.dp.toPx()))
}

fun Point.toOffset() = Offset(x, y)

fun List<Point>.toLinePath() = Path().also { path ->
    forEachIndexed { index, point -> if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y) }
}

private const val BRUSH_WIDTH = 210f
