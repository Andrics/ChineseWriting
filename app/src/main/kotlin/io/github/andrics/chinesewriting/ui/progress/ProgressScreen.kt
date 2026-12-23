package io.github.andrics.chinesewriting.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.core.model.CourseLevel
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.ui.LocalNavigator
import io.github.andrics.chinesewriting.ui.LocalProgress
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.LocalSettings
import io.github.andrics.chinesewriting.ui.components.ScreenPadding
import io.github.andrics.chinesewriting.ui.components.SectionTitle
import io.github.andrics.chinesewriting.ui.components.SymbolTile
import io.github.andrics.chinesewriting.ui.components.TopBar
import io.github.andrics.chinesewriting.ui.components.rememberLoaded
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.max

private const val CHART_DAYS = 14

@Composable
fun ProgressScreen() {
    val progress = LocalProgress.current
    val navigator = LocalNavigator.current
    val today = LocalServices.current.today()
    val courses by rememberLoaded { it.courses() }
    val difficult = progress.cards.entries.filter { it.value.lapses > 0 || it.value.bestStars == 1 }
        .sortedByDescending { it.value.lapses }.take(12).map { it.key }

    Column(Modifier.fillMaxSize()) {
        TopBar("Progress", showBack = false)
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            Modifier.fillMaxSize(),
            contentPadding = ScreenPadding,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Stat("${progress.streak(today)}", "Day streak", "Longest ${progress.longestStreak()}") }
            item { Stat("${progress.cards.size}", "Learned", "${progress.today(today).learned} today") }
            item { Stat("${progress.cards.values.count { it.isMastered }}", "Mastered", "Remembered for 3 weeks") }
            item { Stat("${progress.days.values.sumOf { it.written }}", "Written", "${progress.days.values.sumOf { it.strokes }} strokes") }
            item(span = { GridItemSpan(maxLineSpan) }) { ActivityChart(today) }
            if (difficult.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Worth another look") }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (symbol in difficult.take(5)) {
                            SymbolTile(symbol, onClick = { navigator.open(Route.Symbol(symbol)) }, Modifier.weight(1f, fill = false).height(64.dp))
                        }
                    }
                }
            }
            for (course in courses.orEmpty()) {
                item(key = course.id, span = { GridItemSpan(maxLineSpan) }) { SectionTitle(course.title) }
                items(course.levels, key = { it.id }) { level ->
                    LevelCard(level, onClick = { navigator.open(Route.Course(course.id, level.id)) })
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, detail: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ActivityChart(today: Long) {
    val progress = LocalProgress.current
    val goal = LocalSettings.current.dailyGoal
    val locale = LocalConfiguration.current.locales[0]
    val days = (today - CHART_DAYS + 1..today).map { it to progress.today(it).written }
    val top = max(goal, days.maxOf { it.second })
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Last two weeks", style = MaterialTheme.typography.titleMedium)
            Text(
                "Characters written per day. Green days reached your goal of $goal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((day, written) in days) {
                    val date = LocalDate.ofEpochDay(day)
                    Column(
                        Modifier.weight(1f).semantics { contentDescription = "$date: $written written" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            val share = written.toFloat() / top
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(share.coerceAtLeast(0.025f))
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(
                                        when {
                                            written >= goal -> MaterialTheme.colorScheme.secondary
                                            written > 0 -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                    ),
                            )
                        }
                        Text(
                            date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                            Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelCard(level: CourseLevel, onClick: () -> Unit) {
    val progress = LocalProgress.current
    val known = level.symbols.count { it in progress.cards }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(level.title, style = MaterialTheme.typography.titleSmall)
            LinearProgressIndicator(
                progress = { known.toFloat() / level.symbols.size },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
            Text("$known of ${level.symbols.size}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
