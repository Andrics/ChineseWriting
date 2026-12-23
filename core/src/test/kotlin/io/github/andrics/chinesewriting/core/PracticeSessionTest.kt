package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.model.Glyph
import io.github.andrics.chinesewriting.core.model.Stroke
import io.github.andrics.chinesewriting.core.practice.MatchResult
import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeSession
import io.github.andrics.chinesewriting.core.practice.StrokeMatcher
import io.github.andrics.chinesewriting.core.practice.Strictness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeSessionTest {
    private val horizontal = listOf(Point(150f, 450f), Point(870f, 420f))
    private val vertical = listOf(Point(510f, 100f), Point(510f, 940f))
    private val cross = Glyph("十", listOf(Stroke(emptyList(), horizontal), Stroke(emptyList(), vertical)))

    private fun session(mode: PracticeMode = PracticeMode.Memory) = PracticeSession(cross, mode)

    @Test
    fun `writing every stroke correctly earns three stars`() {
        val session = session()
        assertTrue(session.submit(horizontal) is MatchResult.Correct)
        assertEquals(1, session.state.nextStroke)
        assertFalse(session.state.isFinished)
        session.submit(vertical)
        val result = session.state.result!!
        assertEquals(3, result.stars)
        assertEquals(1f, result.accuracy, 0f)
        assertEquals(1f, result.neatness, 0.01f)
    }

    @Test
    fun `mistakes are told apart`() {
        val matcher = StrokeMatcher()
        assertEquals(MatchResult.Backwards, matcher.match(horizontal.reversed(), cross, 0))
        assertEquals(MatchResult.WrongOrder(1), matcher.match(vertical, cross, 0))
        assertEquals(MatchResult.TooShort, matcher.match(listOf(horizontal[0], Point(300f, 445f)), cross, 0))
        assertEquals(MatchResult.Wrong, matcher.match(listOf(Point(100f, 900f), Point(900f, 100f)), cross, 0))
        assertEquals(MatchResult.Wrong, matcher.match(listOf(Point(500f, 500f)), cross, 0))
    }

    @Test
    fun `strictness changes what is accepted`() {
        val sloppy = listOf(Point(170f, 570f), Point(860f, 555f))
        assertTrue(StrokeMatcher(Strictness.Relaxed).match(sloppy, cross, 0) is MatchResult.Correct)
        assertFalse(StrokeMatcher(Strictness.Strict).match(sloppy, cross, 0) is MatchResult.Correct)
    }

    @Test
    fun `the stroke is shown after two misses`() {
        val session = session()
        session.submit(vertical)
        assertFalse(session.state.showHint)
        session.submit(vertical)
        assertTrue(session.state.showHint)
        session.submit(horizontal)
        assertFalse(session.state.showHint)
        session.submit(vertical)
        assertEquals(setOf(0), session.state.result!!.missedStrokes)
        assertEquals(1, session.state.result!!.stars)
    }

    @Test
    fun `a hint counts as a miss except when tracing`() {
        val memory = session().apply { hint() }
        assertEquals(setOf(0), memory.state.missedStrokes)
        assertEquals(1, memory.state.hints)
        val trace = session(PracticeMode.Trace).apply { hint() }
        assertEquals(emptySet<Int>(), trace.state.missedStrokes)
    }

    @Test
    fun `undo takes back one stroke but keeps the record of misses`() {
        val session = session()
        session.submit(vertical)
        session.submit(horizontal)
        session.undo()
        assertEquals(0, session.state.nextStroke)
        assertTrue(session.state.accepted.isEmpty())
        assertEquals(setOf(0), session.state.missedStrokes)
        session.undo()
        session.submit(horizontal)
        session.submit(vertical)
        assertNotNull(session.state.result)
    }

    @Test
    fun `a finished session ignores input until it is restarted`() {
        val session = session()
        session.submit(horizontal)
        session.submit(vertical)
        val finished = session.state
        assertNull(session.submit(vertical))
        session.hint()
        session.undo()
        assertEquals(finished, session.state)
        session.restart()
        assertEquals(0, session.state.nextStroke)
        assertNull(session.state.result)
    }
}
