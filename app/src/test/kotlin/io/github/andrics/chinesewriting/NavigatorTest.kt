package io.github.andrics.chinesewriting

import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.navigation.Navigator
import io.github.andrics.chinesewriting.navigation.PracticeItem
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.navigation.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigatorTest {
    private val navigator = Navigator()
    private val route get() = navigator.state.value.current.route

    @Test
    fun `each section keeps its history`() {
        navigator.open(Route.Course("hsk3"))
        navigator.select(Section.Dictionary)
        navigator.open(Route.Symbol("学"))
        navigator.select(Section.Learn)
        assertEquals(Route.Course("hsk3"), route)
        navigator.select(Section.Dictionary)
        assertEquals(Route.Symbol("学"), route)
        navigator.select(Section.Dictionary)
        assertEquals(Route.Dictionary, route)
    }

    @Test
    fun `back leaves a section only from its start`() {
        navigator.select(Section.Dictionary)
        navigator.open(Route.Symbol("学"))
        navigator.back()
        assertEquals(Route.Dictionary, route)
        assertTrue(navigator.state.value.canGoBack)
        navigator.back()
        assertEquals(Route.Learn, route)
        assertFalse(navigator.state.value.canGoBack)
    }

    @Test
    fun `opening the current place again does nothing`() {
        navigator.open(Route.Settings)
        navigator.open(Route.Settings)
        navigator.back()
        assertEquals(Route.Learn, route)
    }

    @Test
    fun `objects are dropped with their place`() {
        navigator.open(Route.Settings)
        val entry = navigator.state.value.current
        val first = navigator.retain(entry) { Any() }
        assertSame(first, navigator.retain(entry) { Any() })
        navigator.select(Section.Pad)
        navigator.select(Section.Learn)
        assertSame(first, navigator.retain(entry) { Any() })
        navigator.back()
        assertNotSame(first, navigator.retain(entry) { Any() })
    }

    @Test
    fun `the history survives being saved`() {
        navigator.open(Route.Practice("Review", listOf(PracticeItem("学", PracticeMode.Memory)), "hsk3-1-1"))
        navigator.select(Section.Progress)
        val restored = Navigator(navigator.save())
        assertEquals(navigator.state.value, restored.state.value)
        assertEquals(Route.Learn, Navigator("not a state").state.value.current.route)
    }
}
