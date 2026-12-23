package io.github.andrics.chinesewriting.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.core.model.Course
import io.github.andrics.chinesewriting.core.model.CourseUnit
import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import io.github.andrics.chinesewriting.navigation.PracticeItem
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.ui.LocalNavigator
import io.github.andrics.chinesewriting.ui.LocalProgress
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.LocalSettings
import io.github.andrics.chinesewriting.ui.components.GlyphImage
import io.github.andrics.chinesewriting.ui.components.Loading
import io.github.andrics.chinesewriting.ui.components.ScreenPadding
import io.github.andrics.chinesewriting.ui.components.SectionTitle
import io.github.andrics.chinesewriting.ui.components.TopBar
import io.github.andrics.chinesewriting.ui.components.rememberLoaded

/** More at once is discouraging. The rest stays due. */
private const val REVIEW_SIZE = 20

/** New symbols are traced first and then written from memory. Known ones go straight to memory. */
fun CourseUnit.toPractice(progress: SystemProgress): Route.Practice = Route.Practice(
    title = title,
    items = symbols.flatMap { symbol ->
        if (symbol in progress.cards) {
            listOf(PracticeItem(symbol, PracticeMode.Memory))
        } else {
            listOf(PracticeItem(symbol, PracticeMode.Trace), PracticeItem(symbol, PracticeMode.Memory))
        }
    },
    unitId = id,
)

/** The lesson to go on with: the last one opened, or the next one with something new in it. */
fun List<Course>.nextUnit(progress: SystemProgress): Pair<Course, CourseUnit> {
    fun CourseUnit.isDone() = symbols.all { it in progress.cards }
    val last = progress.lastUnitId
    val course = firstOrNull { course -> course.levels.any { level -> level.units.any { it.id == last } } } ?: first()
    val units = course.levels.flatMap { it.units }
    val start = units.indexOfFirst { it.id == last }.coerceAtLeast(0)
    val next = units.drop(start).firstOrNull { !it.isDone() } ?: units.firstOrNull { !it.isDone() }
    if (next != null) return course to next
    val other = firstOrNull { it != course && it.levels.any { level -> level.units.any { unit -> !unit.isDone() } } }
    return other?.let { it to it.levels.flatMap { level -> level.units }.first { unit -> !unit.isDone() } }
        ?: (course to units.last())
}

@Composable
fun LearnScreen() {
    val progress = LocalProgress.current
    val courses by rememberLoaded { it.courses() }
    Column(Modifier.fillMaxSize()) {
        TopBar("Chinese Writing", showBack = false)
        val loaded = courses
        if (loaded == null) {
            Loading()
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(300.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = ScreenPadding,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "lesson", span = { GridItemSpan((maxLineSpan - 1).coerceAtLeast(1)) }) {
                val (course, unit) = loaded.nextUnit(progress)
                LessonCard(course, unit)
            }
            item(key = "today") { TodayCard() }
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Courses") }
            items(loaded, key = { it.id }) { CourseCard(it) }
        }
    }
}

@Composable
private fun TodayCard() {
    val progress = LocalProgress.current
    val navigator = LocalNavigator.current
    val goal = LocalSettings.current.dailyGoal
    val today = LocalServices.current.today()
    val written = progress.today(today).written
    val streak = progress.streak(today)
    val due = progress.due(today)

    Card(
        Modifier.fillMaxWidth().height(232.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { (written.toFloat() / goal).coerceAtMost(1f) },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.secondary,
                        strokeWidth = 9.dp,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$written", style = MaterialTheme.typography.headlineSmall)
                        Text("of $goal", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column {
                    Text("Today", style = MaterialTheme.typography.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = if (streak > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            when (streak) {
                                0 -> "Write one to start a streak"
                                1 -> "1 day streak"
                                else -> "$streak day streak"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (due.isEmpty()) {
                Text(
                    if (progress.cards.isEmpty()) "Characters you learn come back here for review." else "All reviews are done for today.",
                    Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                OutlinedButton(
                    onClick = {
                        val items = due.take(REVIEW_SIZE).map { PracticeItem(it, PracticeMode.Memory) }
                        navigator.open(Route.Practice("Review", items))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (due.size == 1) "Review 1 character" else "Review ${due.size} characters")
                }
            }
        }
    }
}

@Composable
private fun LessonCard(course: Course, unit: CourseUnit) {
    val progress = LocalProgress.current
    val navigator = LocalNavigator.current
    val known = unit.symbols.count { it in progress.cards }
    val level = course.levels.first { unit in it.units }
    Card(
        Modifier.fillMaxWidth().height(232.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Text(
                if (course.levels.size == 1) course.title else "${course.title} · ${level.title}",
                style = MaterialTheme.typography.labelLarge,
            )
            Text(unit.title, style = MaterialTheme.typography.headlineSmall)
            Text("$known of ${unit.symbols.size} learned", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.weight(1f))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val count = (maxWidth / 58.dp).toInt()
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (symbol in unit.symbols.sortedBy { it in progress.cards }.take(count)) {
                        GlyphImage(symbol, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.size(48.dp))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Button(onClick = { navigator.open(unit.toPractice(progress)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (known == 0) "Start lesson" else "Continue lesson")
            }
        }
    }
}

@Composable
private fun CourseCard(course: Course) {
    val progress = LocalProgress.current
    val navigator = LocalNavigator.current
    val symbols = course.levels.flatMap { it.symbols }
    val known = symbols.count { it in progress.cards }
    Card(
        onClick = { navigator.open(Route.Course(course.id)) },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphImage(COURSE_ART[course.id] ?: symbols.first(), MaterialTheme.colorScheme.primary, Modifier.size(64.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(course.title, style = MaterialTheme.typography.titleLarge)
                Text(
                    course.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { known.toFloat() / symbols.size },
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        drawStopIndicator = {},
                    )
                    Text(
                        "$known / ${symbols.size}",
                        Modifier.width(84.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}

private val COURSE_ART = mapOf("first" to "永", "hsk3" to "学", "hsk2" to "文")
