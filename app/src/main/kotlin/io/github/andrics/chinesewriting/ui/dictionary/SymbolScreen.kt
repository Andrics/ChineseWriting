package io.github.andrics.chinesewriting.ui.dictionary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.core.model.SymbolEntry
import io.github.andrics.chinesewriting.core.model.Word
import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.progress.Card
import io.github.andrics.chinesewriting.navigation.PracticeItem
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.ui.LocalNavigator
import io.github.andrics.chinesewriting.ui.LocalProgress
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.LocalWindowSize
import io.github.andrics.chinesewriting.ui.components.GlyphImage
import io.github.andrics.chinesewriting.ui.components.Loading
import io.github.andrics.chinesewriting.ui.components.Pill
import io.github.andrics.chinesewriting.ui.components.SectionTitle
import io.github.andrics.chinesewriting.ui.components.SpeakButton
import io.github.andrics.chinesewriting.ui.components.Stars
import io.github.andrics.chinesewriting.ui.components.StrokePlayer
import io.github.andrics.chinesewriting.ui.components.StrokePlayerView
import io.github.andrics.chinesewriting.ui.components.TopBar
import io.github.andrics.chinesewriting.ui.components.drawStrokes
import io.github.andrics.chinesewriting.ui.components.readingText
import io.github.andrics.chinesewriting.ui.components.rememberGlyph
import io.github.andrics.chinesewriting.ui.components.rememberLoaded
import io.github.andrics.chinesewriting.ui.components.rememberStrokePlayer
import io.github.andrics.chinesewriting.ui.theme.LocalInkColors

@Composable
fun SymbolScreen(symbol: String) {
    val services = LocalServices.current
    val progress = LocalProgress.current
    val glyph by rememberGlyph(symbol)
    val entry by rememberLoaded(symbol) { it.entry(symbol) }
    val isFavorite = symbol in progress.favorites

    Column(Modifier.fillMaxSize()) {
        TopBar(symbol) {
            IconButton(onClick = { services.updateProgress { it.toggleFavorite(symbol) } }) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove from favourites" else "Add to favourites",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        val drawable = glyph
        val info = entry
        if (drawable == null || info == null) {
            Loading()
            return@Column
        }
        val player = rememberStrokePlayer(drawable)
        if (LocalWindowSize.current.isWide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Column(
                    Modifier.weight(0.45f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    StrokePlayerView(player, Modifier.widthIn(max = 460.dp))
                    PracticeButtons(symbol)
                }
                Column(
                    Modifier.weight(0.55f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Header(info, progress.cards[symbol])
                    StrokeStrip(player)
                    Details(info)
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Header(info, progress.cards[symbol])
                StrokePlayerView(player, Modifier.widthIn(max = 320.dp))
                PracticeButtons(symbol)
                StrokeStrip(player)
                Details(info)
            }
        }
    }
}

@Composable
private fun Header(entry: SymbolEntry, card: Card?) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                entry.readingText,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f, fill = false),
            )
            SpeakButton(entry.symbol)
        }
        Text(entry.meaning.ifEmpty { "No meaning on record" }, style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(if (entry.strokeCount == 1) "1 stroke" else "${entry.strokeCount} strokes")
            for (tag in entry.tags) Pill(tag)
            if (card != null) {
                Stars(card.bestStars, 20.dp, Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun PracticeButtons(symbol: String) {
    val navigator = LocalNavigator.current
    // The title must not give the answer away when writing from memory.
    fun practise(mode: PracticeMode) = navigator.open(Route.Practice("Practice", listOf(PracticeItem(symbol, mode))))
    Row(Modifier.widthIn(max = 460.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { practise(PracticeMode.Trace) }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Trace") }
        Button(onClick = { practise(PracticeMode.Memory) }, modifier = Modifier.weight(1f).height(52.dp)) {
            Icon(Icons.Rounded.Draw, contentDescription = null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Write")
        }
    }
}

/** The symbol after each stroke. Tapping a step shows it large. */
@Composable
private fun StrokeStrip(player: StrokePlayer) {
    val colors = LocalInkColors.current
    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(player.count) { index ->
            Surface(
                onClick = { player.showStroke(index) },
                modifier = Modifier.size(56.dp).semantics { contentDescription = "Stroke ${index + 1}" },
                shape = MaterialTheme.shapes.small,
                color = colors.paper,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                    drawStrokes(player.glyph, 0 until index, colors.ink)
                    drawStrokes(player.glyph, index..index, colors.hint)
                }
            }
        }
    }
}

@Composable
private fun Details(entry: SymbolEntry) {
    val system = LocalServices.current.system
    val words by rememberLoaded(entry.symbol) { it.words(entry.symbol) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entry.hint?.let {
            SectionTitle("How it is built")
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
        val radical = listOfNotNull(entry.radical?.takeIf { it != entry.symbol })
        if (entry.components.isNotEmpty() || radical.isNotEmpty() || entry.variants.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Related("Parts", entry.components)
                Related(system.labels.radical, radical)
                Related(system.labels.variants, entry.variants)
            }
        }
        val examples = words.orEmpty()
        if (examples.isNotEmpty()) {
            SectionTitle("Words")
            for (word in examples) WordRow(word)
        }
    }
}

@Composable
private fun Related(title: String, symbols: List<String>) {
    if (symbols.isEmpty()) return
    val navigator = LocalNavigator.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (symbol in symbols) {
                val known by rememberLoaded(symbol) { it.entry(symbol) }
                Surface(
                    onClick = { navigator.open(Route.Symbol(symbol)) },
                    modifier = Modifier.size(56.dp).semantics { contentDescription = symbol },
                    enabled = known != null,
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    GlyphImage(symbol, MaterialTheme.colorScheme.onSurface, Modifier.padding(6.dp))
                }
            }
        }
    }
}

@Composable
private fun WordRow(word: Word) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(word.text, Modifier.width(96.dp), style = MaterialTheme.typography.titleLarge)
        Column(Modifier.weight(1f)) {
            Text(word.reading, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Text(word.meaning, style = MaterialTheme.typography.bodyMedium)
        }
        SpeakButton(word.text)
    }
}
