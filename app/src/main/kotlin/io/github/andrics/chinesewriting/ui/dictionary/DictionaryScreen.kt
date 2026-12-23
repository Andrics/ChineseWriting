package io.github.andrics.chinesewriting.ui.dictionary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.core.ink.InkPoint
import io.github.andrics.chinesewriting.core.model.SymbolEntry
import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.navigation.PracticeItem
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.ui.LocalNavigator
import io.github.andrics.chinesewriting.ui.LocalProgress
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.LocalSettings
import io.github.andrics.chinesewriting.ui.LocalWindowSize
import io.github.andrics.chinesewriting.ui.components.GlyphImage
import io.github.andrics.chinesewriting.ui.components.Pill
import io.github.andrics.chinesewriting.ui.components.SectionTitle
import io.github.andrics.chinesewriting.ui.components.SymbolTile
import io.github.andrics.chinesewriting.ui.components.TopBar
import io.github.andrics.chinesewriting.ui.components.drawGrid
import io.github.andrics.chinesewriting.ui.components.drawInk
import io.github.andrics.chinesewriting.ui.components.inkInput
import io.github.andrics.chinesewriting.ui.components.readingText
import io.github.andrics.chinesewriting.ui.components.rememberLiveInk
import io.github.andrics.chinesewriting.ui.theme.LocalInkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun DictionaryScreen() {
    val system = LocalServices.current.system
    val window = LocalWindowSize.current
    var query by rememberSaveable { mutableStateOf("") }
    var isDrawing by rememberSaveable { mutableStateOf(false) }
    val drawing = remember { mutableStateListOf<List<InkPoint>>() }
    var results by remember { mutableStateOf<List<SymbolEntry>>(emptyList()) }
    var searched by remember { mutableStateOf("") }

    LaunchedEffect(query, isDrawing, drawing.size) {
        if (isDrawing) {
            val strokes = drawing.map { stroke -> stroke.map { it.toPoint() } }
            results = withContext(Dispatchers.Default) { system.recognize(strokes) }
        } else {
            // Wait for a pause in typing.
            if (query.isNotEmpty()) delay(120)
            results = withContext(Dispatchers.Default) { system.search(query) }
            searched = query
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Dictionary", showBack = false)
        SearchField(query, isDrawing, onQuery = { query = it; isDrawing = false }, onToggleDrawing = {
            isDrawing = !isDrawing
            drawing.clear()
        })
        if (isDrawing && window.isWide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                DrawingPad(drawing, Modifier.weight(0.45f).padding(vertical = 12.dp))
                Results(results, searched, isDrawing, drawing.isEmpty(), Modifier.weight(0.55f))
            }
        } else {
            AnimatedVisibility(isDrawing) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                    DrawingPad(drawing, Modifier.widthIn(max = 300.dp))
                }
            }
            Results(results, searched, isDrawing, drawing.isEmpty(), Modifier.weight(1f).padding(horizontal = 20.dp))
        }
    }
}

@Composable
private fun SearchField(query: String, isDrawing: Boolean, onQuery: (String) -> Unit, onToggleDrawing: () -> Unit) {
    val focus = LocalFocusManager.current
    val labels = LocalServices.current.system.labels
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("search"),
        placeholder = { Text(if (isDrawing) "Draw below" else labels.searchHint) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            Row {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Clear, contentDescription = "Clear") }
                }
                IconButton(onClick = { focus.clearFocus(); onToggleDrawing() }) {
                    Icon(
                        if (isDrawing) Icons.Rounded.Keyboard else Icons.Rounded.Draw,
                        contentDescription = if (isDrawing) "Type instead" else "Draw a ${labels.symbol}",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    )
}

@Composable
private fun DrawingPad(drawing: SnapshotStateList<List<InkPoint>>, modifier: Modifier) {
    val colors = LocalInkColors.current
    val settings = LocalSettings.current
    val live = rememberLiveInk()
    Column(modifier) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(MaterialTheme.shapes.medium)
                .background(colors.paper)
                .systemGestureExclusion()
                .testTag("search-canvas")
                .semantics { contentDescription = "Drawing area" },
        ) {
            val side = constraints.maxWidth
            Canvas(
                Modifier.fillMaxSize().inkInput(
                    ink = live,
                    penInput = settings.penInput,
                    brushSize = side * 0.04f,
                    onStroke = { drawing.add(it) },
                    onErase = { _, isStart -> if (isStart) drawing.removeLastOrNull() },
                ),
            ) {
                drawGrid(settings.grid, colors.grid)
                for (stroke in drawing) drawInk(stroke, colors.ink)
                drawInk(live.points, colors.ink)
            }
        }
        Row {
            TextButton(onClick = { drawing.removeLastOrNull() }, enabled = drawing.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Undo")
            }
            TextButton(onClick = { drawing.clear() }, enabled = drawing.isNotEmpty()) { Text("Clear") }
        }
    }
}

@Composable
private fun Results(
    results: List<SymbolEntry>,
    query: String,
    isDrawing: Boolean,
    isDrawingEmpty: Boolean,
    modifier: Modifier,
) {
    val progress = LocalProgress.current
    val navigator = LocalNavigator.current
    val today = LocalServices.current.today()
    val labels = LocalServices.current.system.labels
    val open = { symbol: String -> navigator.open(Route.Symbol(symbol)) }
    val padding = PaddingValues(top = 12.dp, bottom = 28.dp)

    if (results.isNotEmpty()) {
        LazyVerticalGrid(
            GridCells.Adaptive(280.dp),
            modifier,
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(results, key = { it.symbol }) { EntryRow(it, onClick = { open(it.symbol) }) }
        }
        return
    }
    val isIdle = if (isDrawing) isDrawingEmpty else query.isBlank()
    if (!isIdle) {
        Message("Nothing found", if (isDrawing) "Add a stroke or draw it again." else "Try pinyin such as hao3, or an English word.", modifier)
        return
    }
    if (isDrawing) {
        Message("Draw any ${labels.symbol}", "The order of the strokes doesn't matter here.", modifier)
        return
    }
    val recent = progress.cards.entries.sortedByDescending { it.value.firstDay }.take(24).map { it.key }
    if (progress.favorites.isEmpty() && recent.isEmpty()) {
        Message("Look up any ${labels.symbol}", "Type it, or tap the pencil to draw it. Favourites are kept here.", modifier)
        return
    }
    LazyVerticalGrid(
        GridCells.Adaptive(62.dp),
        modifier,
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        fun section(title: String, symbols: List<String>, trailing: @Composable () -> Unit = {}) {
            if (symbols.isEmpty()) return
            item(key = title, span = { GridItemSpan(maxLineSpan) }) { SectionTitle(title, trailing = trailing) }
            items(symbols, key = { "$title/$it" }) {
                val card = progress.cards[it]
                SymbolTile(it, onClick = { open(it) }, stars = card?.bestStars ?: 0, isDue = card?.isDue(today) == true)
            }
        }
        section("Favourites", progress.favorites) {
            TextButton(onClick = {
                val items = progress.favorites.shuffled().take(20).map { PracticeItem(it, PracticeMode.Memory) }
                navigator.open(Route.Practice("Favourites", items))
            }) { Text("Practise") }
        }
        section("Recently learned", recent)
    }
}

@Composable
private fun EntryRow(entry: SymbolEntry, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphImage(entry.symbol, MaterialTheme.colorScheme.onSurface, Modifier.size(56.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.readingText, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                Text(entry.meaning, style = MaterialTheme.typography.bodyMedium, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
            }
            entry.tags.firstOrNull()?.let { Pill(it, Modifier.padding(start = 8.dp)) }
        }
    }
}

@Composable
private fun Message(title: String, text: String, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().fillMaxHeight().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
