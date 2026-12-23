package io.github.andrics.chinesewriting.ui.practice

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.andrics.chinesewriting.core.geometry.GLYPH_SIZE
import io.github.andrics.chinesewriting.core.ink.InkPoint
import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeState
import io.github.andrics.chinesewriting.settings.InkStyle
import io.github.andrics.chinesewriting.settings.Settings
import io.github.andrics.chinesewriting.ui.components.DrawableGlyph
import io.github.andrics.chinesewriting.ui.components.drawGrid
import io.github.andrics.chinesewriting.ui.components.drawInk
import io.github.andrics.chinesewriting.ui.components.drawPartialStroke
import io.github.andrics.chinesewriting.ui.components.drawStrokeGuide
import io.github.andrics.chinesewriting.ui.components.drawStrokes
import io.github.andrics.chinesewriting.ui.components.inGlyphSpace
import io.github.andrics.chinesewriting.ui.components.inkInput
import io.github.andrics.chinesewriting.ui.components.rememberLiveInk
import io.github.andrics.chinesewriting.ui.components.toOffset
import io.github.andrics.chinesewriting.ui.theme.LocalInkColors

/** Line width at medium pressure, as a share of the square. */
private const val BRUSH_SHARE = 0.042f

/** The square in which one symbol is written. */
@Composable
fun PracticeCanvas(
    glyph: DrawableGlyph,
    state: PracticeState,
    ink: List<List<InkPoint>>,
    mistake: Mistake?,
    settings: Settings,
    onStroke: (List<InkPoint>) -> Unit,
    onErase: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInkColors.current
    val live = rememberLiveInk()

    // The latest accepted stroke lights up for a moment, and the whole symbol does when it is finished.
    val glow = remember(glyph) { Animatable(0f) }
    LaunchedEffect(state.nextStroke, state.isFinished) {
        if (state.nextStroke > 0) {
            glow.snapTo(1f)
            glow.animateTo(0f, tween(if (state.isFinished) 1100 else 420))
        }
    }
    val mistakeAlpha = remember { Animatable(0f) }
    LaunchedEffect(mistake?.id) {
        if (mistake != null) {
            mistakeAlpha.snapTo(1f)
            mistakeAlpha.animateTo(0f, keyframes { durationMillis = 700; 1f at 250 })
        } else {
            mistakeAlpha.snapTo(0f)
        }
    }

    BoxWithConstraints(
        modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.medium)
            .background(colors.paper)
            .systemGestureExclusion()
            .testTag("canvas")
            .semantics { contentDescription = "Writing area, stroke ${state.nextStroke + 1} of ${state.strokeCount}" },
    ) {
        val side = constraints.maxWidth.toFloat()
        val toGlyph = GLYPH_SIZE / side

        Canvas(Modifier.fillMaxSize()) {
            drawGrid(settings.grid, colors.grid)
            drawModel(glyph, state, colors.ghost, colors.outline)
            val last = state.nextStroke - 1
            for (index in 0..last) {
                val shine = if (state.isFinished || index == last) glow.value else 0f
                val color = lerp(colors.ink, colors.success, shine)
                if (settings.ink == InkStyle.Handwriting && index < ink.size) {
                    inGlyphSpace { drawInk(ink[index], color) }
                } else {
                    drawStrokes(glyph, index..index, color)
                }
            }
            if (mistake != null && mistakeAlpha.value > 0f) {
                inGlyphSpace { drawInk(mistake.ink, colors.mistake.copy(alpha = mistakeAlpha.value)) }
            }
        }
        if (!state.isFinished) {
            if (state.showHint) {
                HintStroke(glyph, state.nextStroke, colors.hint, settings.animationSpeed)
            } else if (state.mode == PracticeMode.Trace) {
                Canvas(Modifier.fillMaxSize()) {
                    drawStrokeGuide(glyph.glyph.strokes[state.nextStroke].median, colors.hint)
                }
            }
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .inkInput(
                    ink = live,
                    penInput = settings.penInput,
                    brushSize = side * BRUSH_SHARE,
                    enabled = !state.isFinished,
                    onStroke = { points ->
                        onStroke(points.map { InkPoint(it.x * toGlyph, it.y * toGlyph, it.width * toGlyph) })
                    },
                    onErase = { _, isStart -> if (isStart) onErase() },
                ),
        ) {
            drawInk(live.points, colors.ink)
            live.hover?.let { drawCircle(colors.hint, side * BRUSH_SHARE / 3, it, alpha = 0.6f) }
        }
    }
}

private fun DrawScope.drawModel(glyph: DrawableGlyph, state: PracticeState, ghost: Color, outline: Color) {
    if (state.isFinished) return
    when (state.mode) {
        PracticeMode.Trace -> drawStrokes(glyph, glyph.outlines.indices, ghost)
        PracticeMode.Outline -> inGlyphSpace {
            for (index in state.nextStroke until state.strokeCount) {
                drawPath(glyph.outlines[index], outline, alpha = 0.55f, style = Stroke(5f))
            }
        }
        PracticeMode.Memory -> Unit
    }
}

/** Writes the stroke over and over until the user does. */
@Composable
private fun HintStroke(glyph: DrawableGlyph, index: Int, color: Color, speed: Float) {
    val progress by rememberInfiniteTransition(label = "hint").animateFloat(
        initialValue = 0f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween((1300 / speed).toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "hint",
    )
    Canvas(Modifier.fillMaxSize()) {
        drawStrokes(glyph, index..index, color.copy(alpha = 0.18f))
        drawPartialStroke(glyph, index, progress.coerceAtMost(1f), color.copy(alpha = 0.6f))
        inGlyphSpace {
            val start = glyph.glyph.strokes[index].median.first()
            drawCircle(color, 26f, start.toOffset())
        }
    }
}
