package io.github.andrics.chinesewriting.ui.practice

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.andrics.chinesewriting.AppContainer
import io.github.andrics.chinesewriting.core.ink.InkPoint
import io.github.andrics.chinesewriting.core.model.SymbolEntry
import io.github.andrics.chinesewriting.core.practice.MatchResult
import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeResult
import io.github.andrics.chinesewriting.core.practice.PracticeSession
import io.github.andrics.chinesewriting.core.practice.PracticeState
import io.github.andrics.chinesewriting.core.practice.StrokeMatcher
import io.github.andrics.chinesewriting.core.progress.Grade
import io.github.andrics.chinesewriting.core.progress.Scheduler
import io.github.andrics.chinesewriting.navigation.PracticeItem
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.ui.components.DrawableGlyph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A refused stroke. The [id] tells two equal ones apart, so that each is shown. */
data class Mistake(val id: Int, val ink: List<InkPoint>, val message: String)

/** Runs a round of practice over several symbols and records the results. */
@Stable
class PracticeController(private val container: AppContainer, route: Route.Practice) {
    private val queue = mutableStateListOf<PracticeItem>().apply { addAll(route.items) }
    private var session: PracticeSession? = null
    private var loading: Job? = null
    private var mistakes = 0

    var index by mutableIntStateOf(0)
        private set
    val count get() = queue.size
    val item: PracticeItem? get() = queue.getOrNull(index)

    /** Null while the symbol loads. */
    var state by mutableStateOf<PracticeState?>(null)
        private set
    var glyph by mutableStateOf<DrawableGlyph?>(null)
        private set
    var entry by mutableStateOf<SymbolEntry?>(null)
        private set

    /** The user's own ink for each accepted stroke, in glyph space. */
    var ink by mutableStateOf<List<List<InkPoint>>>(emptyList())
        private set
    var mistake by mutableStateOf<Mistake?>(null)
        private set
    val results = mutableStateListOf<PracticeResult>()
    val isDone get() = index >= queue.size

    init {
        if (route.unitId != null) container.updateProgress { it.copy(lastUnitId = route.unitId) }
        load()
    }

    fun submit(stroke: List<InkPoint>): MatchResult? {
        val session = session ?: return null
        val expected = session.state.nextStroke
        val result = session.submit(stroke.map { it.toPoint() }) ?: return null
        if (result is MatchResult.Correct) {
            ink = ink + listOf(stroke)
            mistake = null
        } else {
            mistake = Mistake(++mistakes, stroke, message(result, expected))
        }
        state = session.state
        session.state.result?.let(::record)
        return result
    }

    fun hint() = change { hint() }

    fun undo() {
        change { undo() }
        ink = ink.take(state?.nextStroke ?: 0)
        mistake = null
    }

    fun restart() {
        change { restart() }
        clearInk()
    }

    /** Starts the current symbol again with more or less help. */
    fun setMode(mode: PracticeMode) {
        val item = item ?: return
        if (item.mode == mode) return
        queue[index] = item.copy(mode = mode)
        start()
    }

    fun next() {
        val item = item ?: return
        val result = state?.result
        // A symbol that went badly comes back at the end of the round, but only once.
        val repeated = queue.drop(index + 1).any { it.symbol == item.symbol } ||
            queue.take(index).count { it == item } > 0
        if (result != null && item.mode != PracticeMode.Trace && Scheduler.grade(result) == Grade.Again && !repeated) {
            queue += item
        }
        index++
        load()
    }

    private fun load() {
        val item = item ?: return
        loading?.cancel()
        state = null
        loading = container.scope.launch {
            val loadedGlyph = container.glyphs.load(item.symbol)
            if (loadedGlyph == null) {
                // Nothing to practise without stroke data.
                queue.removeAt(index)
                load()
                return@launch
            }
            entry = withContext(Dispatchers.IO) { container.system.entry(item.symbol) }
            glyph = loadedGlyph
            start()
        }
    }

    private fun start() {
        val glyph = glyph ?: return
        val mode = item?.mode ?: return
        val strictness = container.settings.value.value.strictness
        session = PracticeSession(glyph.glyph, mode, StrokeMatcher(strictness)).also { state = it.state }
        clearInk()
    }

    private fun clearInk() {
        ink = emptyList()
        mistake = null
    }

    private inline fun change(action: PracticeSession.() -> Unit) {
        val session = session ?: return
        session.action()
        state = session.state
    }

    private fun record(result: PracticeResult) {
        results += result
        val today = container.today()
        container.updateProgress { it.record(result, today) }
    }

    private fun message(result: MatchResult, expected: Int) = when (result) {
        is MatchResult.Correct -> ""
        MatchResult.Backwards -> "Right stroke, but start from the other end"
        MatchResult.TooShort -> "Good start. Draw the whole stroke"
        is MatchResult.WrongOrder -> "That is stroke ${result.strokeIndex + 1}. Stroke ${expected + 1} comes first"
        MatchResult.Wrong -> "Not quite. Try stroke ${expected + 1} again"
    }
}
