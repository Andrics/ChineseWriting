package io.github.andrics.chinesewriting.chinese

import io.github.andrics.chinesewriting.core.geometry.GLYPH_SIZE
import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.geometry.pathLength
import io.github.andrics.chinesewriting.core.geometry.resample
import io.github.andrics.chinesewriting.core.model.PathCommand
import io.github.andrics.chinesewriting.core.practice.MatchResult
import io.github.andrics.chinesewriting.core.practice.StrokeMatcher
import java.io.File
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChineseWritingSystemTest {
    private val chinese = SHARED

    private val courseSymbols = chinese.courses().flatMap { it.levels }.flatMap { it.symbols }.distinct()

    @Test
    fun `strokes of a known character are read correctly`() {
        val ten = chinese.glyph("十")!!
        assertEquals(2, ten.strokes.size)
        val (horizontal, vertical) = ten.strokes.map { it.median }
        assertTrue("written from left to right", horizontal.last().x - horizontal.first().x > 500)
        assertTrue("written from top to bottom", vertical.last().y - vertical.first().y > 500)
        assertNull(chinese.glyph("A"))
        assertNull(chinese.glyph(""))
        assertNull(chinese.glyph("你好"))
    }

    @Test
    fun `every course character can be written and looked up`() {
        assertTrue(courseSymbols.size > 2900)
        for (symbol in courseSymbols) {
            val glyph = chinese.glyph(symbol)
            val entry = chinese.entry(symbol)
            assertNotNull("glyph of $symbol", glyph)
            assertNotNull("entry of $symbol", entry)
            assertEquals("stroke count of $symbol", entry!!.strokeCount, glyph!!.strokes.size)
            assertTrue("reading of $symbol", entry.readings.isNotEmpty())
            assertTrue("meaning of $symbol", entry.meaning.isNotEmpty())
            for (stroke in glyph.strokes) {
                assertTrue(stroke.outline.first() is PathCommand.MoveTo)
                assertTrue(stroke.median.size >= 2)
                assertTrue(stroke.median.all { it.x in 0f..GLYPH_SIZE && it.y in 0f..GLYPH_SIZE })
            }
        }
    }

    @Test
    fun `course ids are unique and lessons are short`() {
        val levels = chinese.courses().flatMap { it.levels }
        val units = levels.flatMap { it.units }
        assertEquals(units.size, units.map { it.id }.toSet().size)
        assertTrue(units.all { it.symbols.size in 1..10 })
        for (level in levels) assertEquals(level.id, level.symbols.size, level.symbols.toSet().size)
    }

    @Test
    fun `careful handwriting is accepted for every course character`() {
        val matcher = StrokeMatcher()
        val random = Random(1)
        var strokes = 0
        val refused = mutableListOf<String>()
        for (symbol in courseSymbols) {
            val glyph = chinese.glyph(symbol)!!
            glyph.strokes.forEachIndexed { index, stroke ->
                strokes++
                val drawn = handwriting(stroke.median, random, wobble = 14f, shift = 25f)
                if (matcher.match(drawn, glyph, index) !is MatchResult.Correct) refused += "$symbol$index"
            }
        }
        val share = refused.size.toFloat() / strokes
        assertTrue("refused ${refused.size} of $strokes: ${refused.take(20)}", share < 0.005f)
    }

    @Test
    fun `strokes in reverse and out of order are refused`() {
        val matcher = StrokeMatcher()
        var long = 0
        var reversedAccepted = 0
        for (symbol in courseSymbols.take(800)) {
            val glyph = chinese.glyph(symbol)!!
            glyph.strokes.forEachIndexed { index, stroke ->
                if (stroke.median.pathLength() > 250) {
                    long++
                    if (matcher.match(stroke.median.reversed(), glyph, index) is MatchResult.Correct) reversedAccepted++
                }
            }
        }
        assertTrue("accepted $reversedAccepted of $long reversed strokes", reversedAccepted < long * 0.005)

        val three = chinese.glyph("三")!!
        assertEquals(MatchResult.WrongOrder(2), matcher.match(three.strokes[2].median, three, 0))
    }

    @Test
    fun `search understands characters, pinyin and English`() {
        fun search(query: String) = chinese.search(query).map { it.symbol }
        assertEquals(listOf("学", "习"), search("学习"))
        assertEquals("好", search("hǎo").first())
        assertEquals("好", search("hao3").first())
        assertTrue("好" in search("hao").take(5))
        assertTrue("女" in search("nv3").take(3))
        assertTrue("女" in search("nü").take(3))
        assertEquals("水", search("water").first())
        assertEquals(listOf("学", "习"), search("xuexi").take(2))
        assertEquals(listOf("你", "好"), search("nihao").take(2))
        assertEquals(listOf("你", "好"), search("ni3 hao3").take(2))
        assertTrue(search("zzzz").isEmpty())
        assertTrue(search("  ").isEmpty())
    }

    @Test
    fun `entries carry readings, variants and words`() {
        assertEquals(listOf("cháng", "zhǎng"), chinese.entry("长")!!.readings)
        assertEquals("de", chinese.entry("的")!!.readings.first())
        assertEquals(listOf("愛"), chinese.entry("爱")!!.variants)
        assertEquals(listOf("女", "子"), chinese.entry("好")!!.components)
        assertTrue(chinese.words("学").isNotEmpty())
        assertTrue("traditional forms find words too", chinese.words("學").isNotEmpty())
    }

    @Test
    fun `a sloppy drawing is recognized`() {
        val random = Random(2)
        val sample = courseSymbols.shuffled(random).take(150)
        val misses = sample.filter { symbol ->
            val drawing = chinese.glyph(symbol)!!.strokes.map { stroke ->
                // Drawn small and in the corner of the pad.
                handwriting(stroke.median, random, wobble = 14f, shift = 25f).map { it * 0.4f + Point(300f, 80f) }
            }
            symbol !in chinese.recognize(drawing).map { it.symbol }
        }
        assertTrue("not found: $misses", misses.size <= sample.size * 0.03)
    }

    @Test
    fun `recognition does not depend on the stroke order`() {
        val drawing = chinese.glyph("国")!!.strokes.map { it.median }.reversed()
        assertTrue("国" in chinese.recognize(drawing).map { it.symbol })
        assertTrue(chinese.recognize(emptyList()).isEmpty())
    }

    private fun handwriting(line: List<Point>, random: Random, wobble: Float, shift: Float): List<Point> {
        fun around(size: Float) = (random.nextFloat() * 2 - 1) * size
        val offset = Point(around(shift), around(shift))
        val phase = random.nextFloat() * 6
        return line.resample(30).mapIndexed { i, point ->
            point + offset + Point(sin(phase + i * 0.4f), sin(phase * 2 + i * 0.3f)) * wobble
        }
    }

    private companion object {
        val DATA = File(System.getProperty("chinese.data.dir"))
        val SHARED = ChineseWritingSystem { File(DATA, it).inputStream() }
    }
}
