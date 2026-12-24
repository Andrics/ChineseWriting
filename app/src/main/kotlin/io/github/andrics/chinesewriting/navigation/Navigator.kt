package io.github.andrics.chinesewriting.navigation

import io.github.andrics.chinesewriting.core.practice.PracticeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PracticeItem(val symbol: String, val mode: PracticeMode)

/** Every place in the app. */
@Serializable
sealed interface Route {
    @Serializable
    data object Learn : Route

    @Serializable
    data object Dictionary : Route

    @Serializable
    data object Pad : Route

    @Serializable
    data object Progress : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object Feedback : Route

    @Serializable
    data object Licenses : Route

    @Serializable
    data class Course(val courseId: String, val levelId: String? = null) : Route

    @Serializable
    data class Symbol(val symbol: String) : Route

    @Serializable
    data class Practice(val title: String, val items: List<PracticeItem>, val unitId: String? = null) : Route
}

/** The sections of the navigation bar. Each keeps its own history. */
enum class Section(val root: Route) {
    Learn(Route.Learn),
    Dictionary(Route.Dictionary),
    Pad(Route.Pad),
    Progress(Route.Progress),
}

/** A visited place. The [id] tells two visits of the same route apart. */
@Serializable
data class NavEntry(val id: Int, val route: Route)

@Serializable
data class NavState(val section: Section, val stacks: Map<Section, List<NavEntry>>, val nextId: Int) {
    val current: NavEntry get() = stacks.getValue(section).last()
    val isAtRoot: Boolean get() = stacks.getValue(section).size == 1
    val canGoBack: Boolean get() = !isAtRoot || section != Section.Learn

    companion object {
        val Start = NavState(
            section = Section.Learn,
            stacks = Section.entries.associateWith { listOf(NavEntry(it.ordinal, it.root)) },
            nextId = Section.entries.size,
        )
    }
}

/** Holds where the user is, and the objects that belong to each visited place. */
class Navigator(saved: String? = null) {
    private val mutableState = MutableStateFlow(saved?.let(::decode) ?: NavState.Start)
    private val retained = mutableMapOf<Int, Any>()

    val state: StateFlow<NavState> = mutableState.asStateFlow()

    fun open(route: Route) = change { state ->
        val stack = state.stacks.getValue(state.section)
        if (stack.last().route == route) return@change state
        state.with(stack + NavEntry(state.nextId, route)).copy(nextId = state.nextId + 1)
    }

    /** Replaces the current place, so that going back skips it. */
    fun replace(route: Route) = change { state ->
        val stack = state.stacks.getValue(state.section)
        if (stack.size == 1) return@change state
        state.with(stack.dropLast(1) + NavEntry(state.nextId, route)).copy(nextId = state.nextId + 1)
    }

    /** Switches the section. Selecting the current one again returns to its start. */
    fun select(section: Section) = change { state ->
        if (section == state.section) state.with(state.stacks.getValue(section).take(1)) else state.copy(section = section)
    }

    fun back() = change { state ->
        val stack = state.stacks.getValue(state.section)
        if (stack.size > 1) state.with(stack.dropLast(1)) else state.copy(section = Section.Learn)
    }

    /** An object that lives as long as the place is in the history, including across rotation. */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> retain(entry: NavEntry, create: () -> T): T = retained.getOrPut(entry.id, create) as T

    fun save(): String = Json.encodeToString(NavState.serializer(), state.value)

    private fun change(transform: (NavState) -> NavState) {
        mutableState.value = transform(mutableState.value)
        val alive = mutableState.value.stacks.values.flatten().mapTo(mutableSetOf()) { it.id }
        retained.keys.retainAll(alive)
    }

    private fun NavState.with(stack: List<NavEntry>) = copy(stacks = stacks + (section to stack))

    private companion object {
        /** An update may have changed the routes, so a state that can't be read is dropped. */
        fun decode(text: String): NavState? = try {
            Json.decodeFromString(NavState.serializer(), text)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
