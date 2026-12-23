package io.github.andrics.chinesewriting.ui.pad

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.core.geometry.GLYPH_SIZE
import io.github.andrics.chinesewriting.navigation.NavEntry
import io.github.andrics.chinesewriting.ui.LocalNavigator
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.LocalSettings
import io.github.andrics.chinesewriting.ui.components.DrawableGlyph
import io.github.andrics.chinesewriting.ui.components.TopBar
import io.github.andrics.chinesewriting.ui.components.drawGrid
import io.github.andrics.chinesewriting.ui.components.drawInk
import io.github.andrics.chinesewriting.ui.components.inkInput
import io.github.andrics.chinesewriting.ui.components.rememberLiveInk
import io.github.andrics.chinesewriting.ui.theme.LocalInkColors

enum class CellSize(val label: String, val side: Dp) {
    Small("Small squares", 72.dp),
    Medium("Medium squares", 112.dp),
    Large("Large squares", 180.dp),
}

/** Squared paper for writing freely, with a text to copy if wanted. */
@Composable
fun PadScreen(entry: NavEntry) {
    val navigator = LocalNavigator.current
    val page = remember(entry.id) { navigator.retain(entry) { PadPage() } }
    var isEditingText by remember { mutableStateOf(false) }
    var isErasing by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Pad", showBack = false)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            IconButton(onClick = page::undo, enabled = page.canUndo) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = page::redo, enabled = page.canRedo) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
            }
            IconToggleButton(checked = isErasing, onCheckedChange = { isErasing = it }) {
                Icon(Icons.Rounded.AutoFixNormal, contentDescription = "Eraser")
            }
            IconButton(onClick = page::clear, enabled = page.strokes.isNotEmpty()) {
                Icon(Icons.Rounded.Delete, contentDescription = "Clear the page")
            }
            CellSizeMenu(page)
            IconButton(onClick = { isEditingText = true }) {
                Icon(Icons.Rounded.TextFields, contentDescription = "Text to copy")
            }
        }
        Paper(page, isErasing, Modifier.weight(1f).fillMaxWidth().padding(16.dp))
    }
    if (isEditingText) {
        CopyTextDialog(page.text, onDismiss = { isEditingText = false }, onConfirm = {
            page.text = it
            isEditingText = false
        })
    }
}

@Composable
private fun Paper(page: PadPage, isErasing: Boolean, modifier: Modifier) {
    val colors = LocalInkColors.current
    val settings = LocalSettings.current
    val glyphs = LocalServices.current.glyphs
    val live = rememberLiveInk()
    var models by remember { mutableStateOf<List<DrawableGlyph?>>(emptyList()) }
    LaunchedEffect(page.text) { models = page.symbols.map { glyphs.load(it) } }

    BoxWithConstraints(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(colors.paper)
            .systemGestureExclusion()
            .testTag("pad")
            .semantics { contentDescription = "Paper" },
    ) {
        // Fit whole squares into the width.
        val columns = (maxWidth / page.cellSize.side).toInt().coerceAtLeast(1)
        val side = constraints.maxWidth.toFloat() / columns
        val rows = (constraints.maxHeight / side).toInt().coerceAtLeast(1)
        val top = ((constraints.maxHeight - rows * side) / 2).coerceAtLeast(0f)

        Canvas(Modifier.fillMaxSize()) {
            for (row in 0 until rows) {
                for (column in 0 until columns) {
                    val corner = Offset(column * side, top + row * side)
                    drawGrid(settings.grid, colors.grid, corner, side)
                    // Repeat the text on each line, because copying is about repetition.
                    val model = models.getOrNull(modelIndex(row, column, columns, models.size)) ?: continue
                    withTransform({
                        translate(corner.x, corner.y)
                        scale(side / GLYPH_SIZE, side / GLYPH_SIZE, Offset.Zero)
                    }) {
                        for (outline in model.outlines) drawPath(outline, colors.ghost)
                    }
                }
            }
            for (stroke in page.strokes) drawInk(stroke, colors.ink)
        }
        Canvas(
            Modifier.fillMaxSize().inkInput(
                ink = live,
                penInput = settings.penInput,
                brushSize = side * 0.045f,
                onStroke = { stroke ->
                    if (isErasing) stroke.forEachIndexed { i, it -> page.erase(it.x, it.y, side * 0.08f, i == 0) } else page.add(stroke)
                },
                onErase = { position, isStart -> page.erase(position.x, position.y, side * 0.08f, isStart) },
            ),
        ) {
            drawInk(live.points, if (isErasing) colors.mistake.copy(alpha = 0.25f) else colors.ink)
            live.hover?.let { drawCircle(colors.hint, side * 0.02f, it, alpha = 0.6f) }
        }
    }
}

/**
 * Which symbol of the text to copy goes into a cell. A short text starts anew on each line, and a text
 * that is longer than a line runs on. Returns -1 for a cell that stays empty.
 */
internal fun modelIndex(row: Int, column: Int, columns: Int, count: Int): Int = when {
    count == 0 -> -1
    count <= columns -> if (column < columns / count * count) column % count else -1
    else -> (row * columns + column).let { if (it < count) it else -1 }
}

@Composable
private fun CellSizeMenu(page: PadPage) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }) { Icon(Icons.Rounded.GridView, contentDescription = "Size of the squares") }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            for (size in CellSize.entries) {
                DropdownMenuItem(
                    text = { Text(size.label) },
                    leadingIcon = { RadioButton(selected = size == page.cellSize, onClick = null) },
                    onClick = {
                        page.cellSize = size
                        isOpen = false
                    },
                )
            }
        }
    }
}

@Composable
private fun CopyTextDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Text to copy") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Shown faintly in the squares") },
                placeholder = { Text("春眠不觉晓") },
                maxLines = 4,
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()) }) { Text("Show") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
