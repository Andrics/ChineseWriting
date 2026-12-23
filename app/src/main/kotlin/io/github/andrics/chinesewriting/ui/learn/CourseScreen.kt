package io.github.andrics.chinesewriting.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.core.model.CourseLevel
import io.github.andrics.chinesewriting.core.model.CourseUnit
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.ui.LocalNavigator
import io.github.andrics.chinesewriting.ui.LocalProgress
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.LocalWindowSize
import io.github.andrics.chinesewriting.ui.components.Loading
import io.github.andrics.chinesewriting.ui.components.ScreenPadding
import io.github.andrics.chinesewriting.ui.components.SymbolTile
import io.github.andrics.chinesewriting.ui.components.TopBar
import io.github.andrics.chinesewriting.ui.components.rememberLoaded

@Composable
fun CourseScreen(route: Route.Course) {
    val course by rememberLoaded(route) { system -> system.courses().firstOrNull { it.id == route.courseId } }
    val progress = LocalProgress.current
    Column(Modifier.fillMaxSize()) {
        TopBar(course?.title.orEmpty())
        val loaded = course
        if (loaded == null) {
            Loading()
            return@Column
        }
        val levels = loaded.levels
        var selected by rememberSaveable {
            val wanted = levels.indexOfFirst { it.id == route.levelId }
            val unfinished = levels.indexOfFirst { level -> level.symbols.any { it !in progress.cards } }
            mutableStateOf(if (wanted >= 0) wanted else unfinished.coerceAtLeast(0))
        }
        if (levels.size > 1) {
            PrimaryScrollableTabRow(selectedTabIndex = selected, containerColor = Color.Transparent, edgePadding = 12.dp) {
                levels.forEachIndexed { index, level ->
                    Tab(selected = index == selected, onClick = { selected = index }, text = { Text(level.title) })
                }
            }
        }
        key(selected) { LevelGrid(levels[selected]) }
    }
}

@Composable
private fun LevelGrid(level: CourseLevel) {
    val progress = LocalProgress.current
    val navigator = LocalNavigator.current
    val today = LocalServices.current.today()
    // Open at the first lesson that has something new.
    val firstNew = level.units.indexOfFirst { unit -> unit.symbols.any { it !in progress.cards } }.coerceAtLeast(0)
    val firstItem = level.units.take(firstNew).sumOf { it.symbols.size + 1 }
    LazyVerticalGrid(
        // A lesson has ten symbols, so it fills one or two whole rows.
        columns = GridCells.Fixed(if (LocalWindowSize.current.useRail) 10 else 5),
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyGridState(initialFirstVisibleItemIndex = firstItem),
        contentPadding = ScreenPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (unit in level.units) {
            item(key = unit.id, span = { GridItemSpan(maxLineSpan) }) { UnitHeader(unit) }
            items(unit.symbols, key = { "${unit.id}/$it" }) { symbol ->
                val card = progress.cards[symbol]
                SymbolTile(
                    symbol,
                    onClick = { navigator.open(Route.Symbol(symbol)) },
                    stars = card?.bestStars ?: 0,
                    isDue = card?.isDue(today) == true,
                )
            }
        }
    }
}

@Composable
private fun UnitHeader(unit: CourseUnit) {
    val progress = LocalProgress.current
    val navigator = LocalNavigator.current
    val known = unit.symbols.count { it in progress.cards }
    val isDone = known == unit.symbols.size
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(unit.title, style = MaterialTheme.typography.titleMedium)
            Text(
                "$known of ${unit.symbols.size} learned",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isDone) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = "Finished",
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
        FilledTonalButton(onClick = { navigator.open(unit.toPractice(progress)) }) {
            Text(if (isDone) "Practise" else if (known > 0) "Continue" else "Start")
        }
    }
}
