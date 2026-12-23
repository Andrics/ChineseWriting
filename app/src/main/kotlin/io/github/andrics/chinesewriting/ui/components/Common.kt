package io.github.andrics.chinesewriting.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrics.chinesewriting.core.model.SymbolEntry
import io.github.andrics.chinesewriting.core.model.WritingSystem
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.ui.LocalNavigator
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.LocalWindowSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TopBar(title: String, showBack: Boolean = true, actions: @Composable RowScope.() -> Unit = {}) {
    val navigator = LocalNavigator.current
    CenterAlignedTopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (showBack) {
                IconButton(onClick = navigator::back) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
        },
        actions = {
            actions()
            // The rail has its own entry for the settings.
            if (!showBack && !LocalWindowSize.current.useRail) {
                IconButton(onClick = { navigator.open(Route.Settings) }) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        trailing()
    }
}

/** Loads something from the writing system without blocking the UI. The value is null until it is there. */
@Composable
fun <T : Any> rememberLoaded(vararg keys: Any?, load: (WritingSystem) -> T?): State<T?> {
    val system = LocalServices.current.system
    return produceState<T?>(null, *keys) { value = withContext(Dispatchers.IO) { load(system) } }
}

@Composable
fun Loading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

/** A symbol in a square, with the stars it has earned. */
@Composable
fun SymbolTile(
    symbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    stars: Int = 0,
    isDue: Boolean = false,
) {
    val description = buildString {
        append(symbol)
        if (stars > 0) append(", $stars of 3 stars")
        if (isDue) append(", due for review")
    }
    Surface(
        onClick = onClick,
        modifier = modifier.aspectRatio(1f).semantics { contentDescription = description },
        shape = MaterialTheme.shapes.small,
        color = if (stars > 0) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            if (isDue) 2.dp else 1.dp,
            if (isDue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            GlyphImage(
                symbol,
                if (stars > 0) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                Modifier.fillMaxSize().padding(6.dp),
            )
        }
    }
}

@Composable
fun Stars(count: Int, size: Dp, modifier: Modifier = Modifier) {
    Row(modifier.semantics { contentDescription = "$count of 3 stars" }) {
        repeat(3) { index ->
            Icon(
                if (index < count) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(size),
                tint = if (index < count) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

/** Only shown when the device can speak the language. */
@Composable
fun SpeakButton(text: String, modifier: Modifier = Modifier) {
    val speaker = LocalServices.current.speaker
    val isAvailable by speaker.isAvailable.collectAsStateWithLifecycle()
    if (isAvailable) {
        IconButton(onClick = { speaker.speak(text) }, modifier = modifier) {
            Icon(
                Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Listen to $text",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Surface(modifier, shape = MaterialTheme.shapes.extraSmall, color = color) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium)
    }
}

val SymbolEntry.readingText: String get() = readings.joinToString(" · ")

val ScreenPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp)

/** For lists inside the frame, which already keeps clear of the system bars. */
val NoInsets = WindowInsets(0, 0, 0, 0)
