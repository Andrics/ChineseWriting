package io.github.andrics.chinesewriting.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrics.chinesewriting.AppContainer
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import io.github.andrics.chinesewriting.navigation.NavEntry
import io.github.andrics.chinesewriting.navigation.NavState
import io.github.andrics.chinesewriting.navigation.Navigator
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.navigation.Section
import io.github.andrics.chinesewriting.settings.Settings
import io.github.andrics.chinesewriting.ui.dictionary.DictionaryScreen
import io.github.andrics.chinesewriting.ui.dictionary.SymbolScreen
import io.github.andrics.chinesewriting.ui.learn.CourseScreen
import io.github.andrics.chinesewriting.ui.learn.LearnScreen
import io.github.andrics.chinesewriting.ui.pad.PadScreen
import io.github.andrics.chinesewriting.ui.practice.PracticeScreen
import io.github.andrics.chinesewriting.ui.progress.ProgressScreen
import io.github.andrics.chinesewriting.ui.settings.FeedbackScreen
import io.github.andrics.chinesewriting.ui.settings.LicensesScreen
import io.github.andrics.chinesewriting.ui.settings.SettingsScreen
import io.github.andrics.chinesewriting.ui.theme.AppTheme

/** The size of the app's window, which on a tablet can be a part of the screen. */
data class WindowSize(val width: Dp, val height: Dp) {
    val useRail get() = width >= 600.dp

    /** Room for two panes side by side. */
    val isWide get() = width >= 840.dp || width >= 600.dp && height < 480.dp
}

val LocalServices = staticCompositionLocalOf<AppContainer> { error("No services") }
val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
val LocalSettings = compositionLocalOf { Settings() }
val LocalProgress = compositionLocalOf { SystemProgress() }
val LocalWindowSize = compositionLocalOf { WindowSize(400.dp, 800.dp) }

@Composable
fun App(container: AppContainer, navigator: Navigator) {
    val settings by container.settings.value.collectAsStateWithLifecycle()
    val progress by container.progress.value.collectAsStateWithLifecycle()
    val navigation by navigator.state.collectAsStateWithLifecycle()

    AppTheme(settings.theme, settings.dynamicColor) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val windowSize = WindowSize(maxWidth, maxHeight)
            CompositionLocalProvider(
                LocalServices provides container,
                LocalNavigator provides navigator,
                LocalSettings provides settings,
                LocalProgress provides progress[container.system.id],
                LocalWindowSize provides windowSize,
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppFrame(navigation, windowSize)
                }
            }
        }
    }
}

private val Section.icon: ImageVector
    get() = when (this) {
        Section.Learn -> Icons.Rounded.School
        Section.Dictionary -> Icons.Rounded.Search
        Section.Pad -> Icons.Rounded.Draw
        Section.Progress -> Icons.Rounded.BarChart
    }

private val Section.label: String
    get() = when (this) {
        Section.Learn -> "Learn"
        Section.Dictionary -> "Dictionary"
        Section.Pad -> "Pad"
        Section.Progress -> "Progress"
    }

@Composable
private fun AppFrame(navigation: NavState, windowSize: WindowSize) {
    val navigator = LocalNavigator.current
    val dueCount = LocalProgress.current.due(LocalServices.current.today()).size
    // Writing needs the whole screen, and a stray palm must not switch the section.
    val showNavigation = navigation.current.route !is Route.Practice

    @Composable
    fun SectionIcon(section: Section) {
        BadgedBox(badge = { if (section == Section.Learn && dueCount > 0) Badge { Text("$dueCount") } }) {
            Icon(section.icon, contentDescription = null)
        }
    }

    Row(Modifier.fillMaxSize()) {
        if (showNavigation && windowSize.useRail) {
            NavigationRail(Modifier.fillMaxHeight(), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Spacer(Modifier.weight(1f))
                val isInSettings = navigation.current.route == Route.Settings
                for (section in Section.entries) {
                    NavigationRailItem(
                        selected = navigation.section == section && !isInSettings,
                        onClick = { navigator.select(section) },
                        icon = { SectionIcon(section) },
                        label = { Text(section.label) },
                    )
                }
                Spacer(Modifier.weight(1f))
                NavigationRailItem(
                    selected = isInSettings,
                    onClick = { navigator.open(Route.Settings) },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text("Settings") },
                )
            }
        }
        Column(Modifier.weight(1f)) {
            CurrentScreen(navigation, Modifier.weight(1f).fillMaxWidth())
            if (showNavigation && !windowSize.useRail) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    for (section in Section.entries) {
                        NavigationBarItem(
                            selected = navigation.section == section,
                            onClick = { navigator.select(section) },
                            icon = { SectionIcon(section) },
                            label = { Text(section.label) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentScreen(navigation: NavState, modifier: Modifier) {
    // Keeps scroll positions and typed text of the screens in the history.
    val holder = rememberSaveableStateHolder()
    val known = remember { mutableStateListOf<Int>() }
    LaunchedEffect(navigation) {
        val alive = navigation.stacks.values.flatten().map { it.id }
        for (id in known.filter { it !in alive }) holder.removeState(id)
        known.clear()
        known.addAll(alive)
    }
    AnimatedContent(
        targetState = navigation.current,
        modifier = modifier,
        transitionSpec = {
            val direction = targetState.id.compareTo(initialState.id)
            (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { direction * it / 14 }) togetherWith fadeOut(tween(120))
        },
        contentAlignment = Alignment.TopStart,
        contentKey = { it.id },
        label = "screen",
    ) { entry ->
        holder.SaveableStateProvider(entry.id) { Screen(entry) }
    }
}

@Composable
private fun Screen(entry: NavEntry) {
    when (val route = entry.route) {
        Route.Learn -> LearnScreen()
        Route.Dictionary -> DictionaryScreen()
        Route.Pad -> PadScreen(entry)
        Route.Progress -> ProgressScreen()
        Route.Settings -> SettingsScreen()
        Route.Feedback -> FeedbackScreen()
        Route.Licenses -> LicensesScreen()
        is Route.Course -> CourseScreen(route)
        is Route.Symbol -> SymbolScreen(route.symbol)
        is Route.Practice -> PracticeScreen(entry, route)
    }
}
