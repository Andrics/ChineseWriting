package io.github.andrics.chinesewriting.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.core.geometry.pathLength
import io.github.andrics.chinesewriting.ui.LocalSettings
import io.github.andrics.chinesewriting.ui.theme.LocalInkColors
import kotlin.math.ceil
import kotlin.math.floor

/** Plays the writing of a glyph. A position of 2.5 is halfway through the third stroke. */
@Stable
class StrokePlayer(val glyph: DrawableGlyph) {
    val count = glyph.outlines.size
    var position by mutableFloatStateOf(0f)
        private set
    var isPlaying by mutableStateOf(true)
        private set

    fun toggle() {
        if (!isPlaying && position >= count) position = 0f
        isPlaying = !isPlaying
    }

    fun stepBack() {
        isPlaying = false
        position = (ceil(position) - 1).coerceAtLeast(0f)
    }

    fun stepForward() {
        isPlaying = false
        position = (floor(position) + 1).coerceAtMost(count.toFloat())
    }

    fun showStroke(index: Int) {
        isPlaying = false
        position = index + 1f
    }

    /** Advances until the end or until it is cancelled. */
    suspend fun run(speed: Float) {
        var last = withFrameNanos { it }
        while (position < count) {
            val now = withFrameNanos { it }
            val index = floor(position).toInt()
            // Long strokes take longer, but not in proportion, as in real writing.
            val millis = (300 + glyph.glyph.strokes[index].median.pathLength() * 0.6f) / speed
            val next = position + (now - last) / 1_000_000f / millis
            // Never skip over the end of a stroke, or a slow frame would swallow the next one.
            position = next.coerceAtMost(index + 1f)
            last = now
        }
        isPlaying = false
    }
}

@Composable
fun rememberStrokePlayer(glyph: DrawableGlyph): StrokePlayer {
    val speed = LocalSettings.current.animationSpeed
    val player = remember(glyph) { StrokePlayer(glyph) }
    LaunchedEffect(player, player.isPlaying, speed) {
        if (player.isPlaying) player.run(speed)
    }
    return player
}

@Composable
fun StrokePlayerView(player: StrokePlayer, modifier: Modifier = Modifier) {
    val colors = LocalInkColors.current
    val settings = LocalSettings.current
    val glyph = player.glyph
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(MaterialTheme.shapes.medium)
                .background(colors.paper)
                .semantics { contentDescription = "Stroke order of ${glyph.glyph.symbol}, ${player.count} strokes" },
        ) {
            drawGrid(settings.grid, colors.grid)
            drawStrokes(glyph, glyph.outlines.indices, colors.ghost)
            val done = floor(player.position).toInt()
            drawStrokes(glyph, 0 until done, colors.ink)
            if (done < player.count) drawPartialStroke(glyph, done, player.position - done, colors.hint)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = player::stepBack, enabled = player.position > 0f, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous stroke")
            }
            FilledIconButton(onClick = player::toggle, modifier = Modifier.size(60.dp)) {
                Icon(
                    if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (player.isPlaying) "Pause" else "Play stroke order",
                    modifier = Modifier.size(32.dp),
                )
            }
            FilledTonalIconButton(
                onClick = player::stepForward,
                enabled = player.position < player.count,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next stroke")
            }
        }
        Text(
            "Stroke ${ceil(player.position).toInt().coerceAtLeast(1)} of ${player.count}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
