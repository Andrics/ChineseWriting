package io.github.andrics.chinesewriting.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.core.practice.MatchResult
import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeResult
import io.github.andrics.chinesewriting.core.practice.PracticeState
import io.github.andrics.chinesewriting.navigation.NavEntry
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.ui.LocalNavigator
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.LocalSettings
import io.github.andrics.chinesewriting.ui.LocalWindowSize
import io.github.andrics.chinesewriting.ui.components.GlyphImage
import io.github.andrics.chinesewriting.ui.components.Loading
import io.github.andrics.chinesewriting.ui.components.SpeakButton
import io.github.andrics.chinesewriting.ui.components.Stars
import io.github.andrics.chinesewriting.ui.components.TopBar
import io.github.andrics.chinesewriting.ui.components.readingText
import kotlinx.coroutines.delay

@Composable
fun PracticeScreen(entry: NavEntry, route: Route.Practice) {
    val services = LocalServices.current
    val navigator = LocalNavigator.current
    val controller = remember(entry.id) { navigator.retain(entry) { PracticeController(services, route) } }

    Column(Modifier.fillMaxSize()) {
        if (controller.isDone) {
            TopBar(route.title)
            PracticeSummary(controller.results, onDone = navigator::back)
        } else {
            TopBar(route.title) {
                Text(
                    "${controller.index + 1} / ${controller.count}",
                    Modifier.padding(end = 16.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LinearProgressIndicator(
                progress = { controller.index.toFloat() / controller.count },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
            val state = controller.state
            if (state == null) Loading() else Exercise(controller, state)
        }
    }
}

@Composable
private fun Exercise(controller: PracticeController, state: PracticeState) {
    val window = LocalWindowSize.current
    val settings = LocalSettings.current
    val speaker = LocalServices.current.speaker

    LaunchedEffect(state.result) {
        val result = state.result ?: return@LaunchedEffect
        if (settings.speakOnFinish) speaker.speak(result.symbol)
        if (settings.autoAdvance && result.stars > 1) {
            delay(1400)
            controller.next()
        }
    }

    if (window.isWide) {
        @Composable
        fun Panel(modifier: Modifier) {
            Column(
                modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Prompt(controller, state)
                ModePicker(controller, state.mode)
                Feedback(controller, state)
                Controls(controller, state)
            }
        }
        Row(
            Modifier.fillMaxSize().navigationBarsPadding().padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            // The controls go to the hand that doesn't write, where the pen doesn't pass over them.
            if (!settings.leftHanded) Panel(Modifier.weight(0.4f))
            Box(Modifier.weight(0.6f).fillMaxHeight(), contentAlignment = Alignment.Center) { Page(controller, state) }
            if (settings.leftHanded) Panel(Modifier.weight(0.4f))
        }
    } else {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Prompt(controller, state)
            Spacer(Modifier.height(12.dp))
            ModePicker(controller, state.mode)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Page(controller, state) }
            Feedback(controller, state)
            Spacer(Modifier.height(8.dp))
            Controls(controller, state)
        }
    }
}

@Composable
private fun Page(controller: PracticeController, state: PracticeState) {
    val glyph = controller.glyph ?: return
    val settings = LocalSettings.current
    val haptics = LocalHapticFeedback.current
    PracticeCanvas(
        glyph = glyph,
        state = state,
        ink = controller.ink,
        mistake = controller.mistake,
        settings = settings,
        onStroke = { stroke ->
            val result = controller.submit(stroke)
            if (settings.haptics && result != null) {
                haptics.performHapticFeedback(
                    if (result is MatchResult.Correct) HapticFeedbackType.Confirm else HapticFeedbackType.Reject,
                )
            }
        },
        onErase = controller::undo,
    )
}

/** Tells what to write. The symbol itself stays hidden when writing from memory. */
@Composable
private fun Prompt(controller: PracticeController, state: PracticeState) {
    val entry = controller.entry
    val isHidden = state.mode == PracticeMode.Memory && !state.isFinished
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            if (isHidden) {
                Text("?", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.outline)
            } else {
                GlyphImage(state.symbol, MaterialTheme.colorScheme.onSurface)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry?.readingText.orEmpty(),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                entry?.meaning.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SpeakButton(state.symbol)
    }
}

@Composable
private fun ModePicker(controller: PracticeController, selected: PracticeMode) {
    val modes = listOf(PracticeMode.Trace to "Trace", PracticeMode.Outline to "Outline", PracticeMode.Memory to "Memory")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().widthIn(max = 420.dp)) {
        modes.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { controller.setMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                icon = {},
            ) { Text(label) }
        }
    }
}

@Composable
private fun Feedback(controller: PracticeController, state: PracticeState) {
    val result = state.result
    val mistake = controller.mistake
    Box(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        if (result != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stars(result.stars, 30.dp)
                Column {
                    Text(result.headline, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Neatness ${(result.neatness * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Text(
                mistake?.message ?: "Stroke ${state.nextStroke + 1} of ${state.strokeCount}",
                style = MaterialTheme.typography.bodyLarge,
                color = if (mistake != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private val PracticeResult.headline: String
    get() = when (stars) {
        3 -> "Perfect"
        2 -> "Well done"
        else -> "Keep practising"
    }

@Composable
private fun Controls(controller: PracticeController, state: PracticeState) {
    Row(
        Modifier.fillMaxWidth().height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.isFinished) {
            OutlinedButton(onClick = controller::restart, modifier = Modifier.weight(1f).height(52.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Again")
            }
            Button(onClick = controller::next, modifier = Modifier.weight(1f).height(52.dp)) {
                Text(if (controller.index + 1 < controller.count) "Next" else "Finish")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, Modifier.size(20.dp))
            }
        } else {
            Tool(Icons.AutoMirrored.Rounded.Undo, "Undo", state.nextStroke > 0, controller::undo)
            Tool(Icons.Rounded.Refresh, "Start over", state.nextStroke > 0, controller::restart)
            Tool(Icons.Rounded.Lightbulb, "Show the next stroke", !state.showHint, controller::hint)
            Tool(Icons.AutoMirrored.Rounded.ArrowForward, "Skip", true, controller::next)
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(56.dp)) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
private fun PracticeSummary(results: List<PracticeResult>, onDone: () -> Unit) {
    // The last try of each symbol is the one that counts.
    val latest = results.associateBy { it.symbol }.values.toList()
    val perfect = latest.count { it.stars == 3 }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        GlyphImage(if (latest.isEmpty()) "回" else "好", MaterialTheme.colorScheme.primary, Modifier.size(120.dp))
        Text(
            when {
                latest.isEmpty() -> "Nothing written this time"
                perfect == latest.size -> "All perfect"
                else -> "Round finished"
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        if (latest.isNotEmpty()) {
            Text(
                "$perfect of ${latest.size} without a mistake · ${results.sumOf { it.strokeCount }} strokes",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (result in latest) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphImage(result.symbol, MaterialTheme.colorScheme.onSurface, Modifier.size(40.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(
                        "${(result.accuracy * 100).toInt()}% right first time",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Stars(result.stars, 22.dp)
                }
            }
        }
        Button(onClick = onDone, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().height(52.dp)) { Text("Done") }
    }
}
