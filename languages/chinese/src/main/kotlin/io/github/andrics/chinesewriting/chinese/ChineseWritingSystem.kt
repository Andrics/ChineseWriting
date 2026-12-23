package io.github.andrics.chinesewriting.chinese

import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.model.Course
import io.github.andrics.chinesewriting.core.model.Glyph
import io.github.andrics.chinesewriting.core.model.SymbolEntry
import io.github.andrics.chinesewriting.core.model.Word
import io.github.andrics.chinesewriting.core.model.WritingSystem
import io.github.andrics.chinesewriting.core.model.WritingSystemLabels
import io.github.andrics.chinesewriting.core.recognition.HandwritingRecognizer
import java.io.InputStream

/** Opens a data file by name: from the assets in the app, from the disk in tests. */
fun interface DataSource {
    fun open(name: String): InputStream
}

/** Simplified and traditional Chinese characters. Each file is read when it is first needed. */
class ChineseWritingSystem(private val source: DataSource) : WritingSystem {
    override val id = "zh"
    override val name = "Chinese"
    override val speechTag = "zh-CN"
    override val labels = WritingSystemLabels(
        symbol = "character",
        symbols = "characters",
        radical = "Radical",
        variants = "Traditional",
        searchHint = "Character, pinyin or English",
    )

    private val strokes by lazy { StrokeArchive(bytes("strokes.idx"), bytes("strokes.bin")) }
    private val dictionary by lazy { ChineseDictionary(lines("characters.tsv"), lines("words.tsv")) }
    private val courses by lazy { ChineseCourses.build(lines("courses.tsv")) }
    private val recognizer by lazy {
        // Radical forms such as ⺈ look like characters but can't be looked up.
        HandwritingRecognizer(readMedians(bytes("medians.bin")).filterKeys { it.codePointAt(0) >= FIRST_HANZI })
    }

    override fun courses(): List<Course> = courses

    override fun entry(symbol: String): SymbolEntry? = dictionary.entry(symbol)

    override fun glyph(symbol: String): Glyph? = strokes.glyph(symbol)

    override fun words(symbol: String, limit: Int): List<Word> = dictionary.words(symbol).take(limit)

    override fun search(query: String, limit: Int): List<SymbolEntry> = dictionary.search(query, limit)

    override fun recognize(strokes: List<List<Point>>, limit: Int): List<SymbolEntry> =
        recognizer.recognize(strokes, limit).mapNotNull(::entry)

    private fun bytes(name: String): ByteArray = source.open(name).use { it.readBytes() }

    private fun lines(name: String): Sequence<String> = bytes(name).decodeToString().lineSequence()

    private companion object {
        const val FIRST_HANZI = 0x3400
    }
}
