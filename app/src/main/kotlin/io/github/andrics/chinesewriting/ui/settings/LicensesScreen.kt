package io.github.andrics.chinesewriting.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.ui.components.TopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Source(val name: String, val use: String, val url: String, val license: String, val file: String)

/** Keep in step with THIRD_PARTY.md. */
private val SOURCES = listOf(
    Source(
        "Make Me a Hanzi",
        "Stroke outlines and centre lines, derived from the Arphic PL KaitiM GB and Arphic PL UKai fonts, " +
            "© 1999 Arphic Technology Co., Ltd. Changed: packed into another file format, coordinates flipped and rounded.",
        "https://github.com/skishore/makemeahanzi",
        "Arphic Public License",
        "arphic.txt",
    ),
    Source(
        "Make Me a Hanzi dictionary",
        "Meanings, readings, radicals and components, derived from Unihan and CJKlib. Changed: reordered, merged and reworded.",
        "https://github.com/skishore/makemeahanzi",
        "GNU LGPL 3.0 or later",
        "lgpl-3.0.txt",
    ),
    Source(
        "Unihan database",
        "The origin of many meanings and readings. © Unicode, Inc.",
        "https://www.unicode.org/charts/unihan.html",
        "Unicode License v3",
        "unicode.txt",
    ),
    Source(
        "Complete HSK Vocabulary",
        "HSK levels, word frequency and example words. © Yanis Zafirópulos",
        "https://github.com/drkameleon/complete-hsk-vocabulary",
        "MIT License",
        "mit-hsk.txt",
    ),
    Source(
        "CC-CEDICT",
        "Translations of the example words. © MDBG and contributors. Changed: shortened.",
        "https://www.mdbg.net/chinese/dictionary?page=cc-cedict",
        "CC BY-SA 4.0",
        "cc-by-sa-4.0.txt",
    ),
    Source(
        "FSRS",
        "The method that decides when a character comes back for review. © Open Spaced Repetition. Changed: rewritten in Kotlin.",
        "https://github.com/open-spaced-repetition/py-fsrs",
        "MIT License",
        "mit-fsrs.txt",
    ),
    Source(
        "AndroidX, Jetpack Compose, Material icons and Kotlin",
        "The libraries that this app is built with",
        "https://developer.android.com/jetpack",
        "Apache License 2.0",
        "apache-2.0.txt",
    ),
)

@Composable
fun LicensesScreen() {
    var shown by remember { mutableStateOf<Source?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Sources and licenses")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (source in SOURCES) {
                Card(
                    onClick = { shown = source },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(source.name, style = MaterialTheme.typography.titleMedium)
                        Text(source.use, style = MaterialTheme.typography.bodyMedium)
                        Text(source.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(source.license, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
    shown?.let { LicenseDialog(it, onDismiss = { shown = null }) }
}

@Composable
private fun LicenseDialog(source: Source, onDismiss: () -> Unit) {
    val assets = LocalContext.current.assets
    val text by produceState("", source) {
        value = withContext(Dispatchers.IO) { assets.open("licenses/${source.file}").use { it.readBytes().decodeToString() } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(source.license) },
        text = {
            SelectionContainer(Modifier.verticalScroll(rememberScrollState())) {
                Text(text, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
