package io.github.andrics.chinesewriting.chinese

import io.github.andrics.chinesewriting.core.model.SymbolEntry
import io.github.andrics.chinesewriting.core.model.Word

/** The rows of `characters.tsv` and `words.tsv`, and the search over them. */
internal class ChineseDictionary(characters: Sequence<String>, words: Sequence<String>) {
    private class Row(val entry: SymbolEntry, val rank: Int, val syllables: List<Syllable>, val meaningWords: List<String>)

    private class WordRow(val word: Word, val letters: String)

    private val rows: Map<String, Row> = characters
        .filter { it.isNotEmpty() }
        .map(::parseCharacter)
        .associateBy { it.entry.symbol }

    private val words: List<WordRow> = words.filter { it.isNotEmpty() }.map(::parseWord).toList()

    private val wordsBySymbol: Map<String, List<Word>> = buildMap<String, MutableList<Word>> {
        for (word in this@ChineseDictionary.words.map { it.word }) {
            val symbols = (word.text.symbols() + word.alternateText.orEmpty().symbols()).distinct()
            for (symbol in symbols) getOrPut(symbol) { mutableListOf() } += word
        }
    }

    private val knownSyllables: Set<String> = rows.values.flatMapTo(mutableSetOf()) { row ->
        row.syllables.map { it.letters }
    }

    fun entry(symbol: String): SymbolEntry? = rows[symbol]?.entry

    /** Words with the symbol, the most common ones first. */
    fun words(symbol: String): List<Word> = wordsBySymbol[symbol].orEmpty()

    fun search(query: String, limit: Int): List<SymbolEntry> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()

        val direct = text.symbols().distinct().mapNotNull(rows::get)
        if (direct.isNotEmpty()) return direct.take(limit).map { it.entry }

        val syllable = Pinyin.parse(text)
        val word = text.lowercase()
        val scored = rows.values.mapNotNull { row ->
            val score = minOf(scoreReading(row, syllable), scoreMeaning(row, word))
            if (score == NO_MATCH) null else score to row
        }
        val bySymbol = scored
            .sortedWith(compareBy({ it.first }, { it.second.rank }))
            .map { it.second.entry }
        // "xuexi" or "xue2 xi2" is a word, so its characters are what the user wants.
        val byWord = if (syllable.letters.length < 3) emptyList() else words
            .firstOrNull { it.letters == syllable.letters }
            ?.word?.text?.symbols()?.mapNotNull { rows[it]?.entry }
            ?: bySyllables(text)
        val exactSyllable = bySymbol.isNotEmpty() && scored.any { it.first <= 1 }
        val merged = if (exactSyllable) bySymbol + byWord else byWord + bySymbol
        return merged.distinctBy { it.symbol }.take(limit)
    }

    /** The most common character for each syllable of an unknown word such as "nihao". */
    private fun bySyllables(text: String): List<SymbolEntry> {
        val parts = text.split(SYLLABLE_BREAK).filter { it.isNotBlank() }.flatMap { part ->
            val syllable = Pinyin.parse(part)
            segment(syllable.letters)?.map { if (it == syllable.letters) syllable else Syllable(it, 0) }
                ?: return emptyList()
        }
        if (parts.size < 2) return emptyList()
        return parts.mapNotNull { part ->
            rows.values.filter { scoreReading(it, part) <= 1 }.minByOrNull { it.rank }?.entry
        }
    }

    /** Splits letters into known syllables, or returns null if that is impossible. */
    private fun segment(letters: String): List<String>? {
        if (letters.isEmpty()) return emptyList()
        for (end in minOf(letters.length, LONGEST_SYLLABLE) downTo 1) {
            val head = letters.substring(0, end)
            if (head !in knownSyllables) continue
            segment(letters.substring(end))?.let { return listOf(head) + it }
        }
        return null
    }

    private fun scoreReading(row: Row, wanted: Syllable): Int {
        if (wanted.letters.isEmpty()) return NO_MATCH
        var best = NO_MATCH
        row.syllables.forEachIndexed { index, syllable ->
            val toneFits = wanted.tone == 0 || wanted.tone == syllable.tone || wanted.tone == 5 && syllable.tone == 0
            val lettersFit = syllable.letters == wanted.letters || syllable.letters.replace('ü', 'u') == wanted.letters
            val score = when {
                !toneFits -> NO_MATCH
                lettersFit -> if (index == 0) 0 else 1
                wanted.tone == 0 && syllable.letters.startsWith(wanted.letters) -> 4
                else -> NO_MATCH
            }
            best = minOf(best, score)
        }
        return best
    }

    private fun scoreMeaning(row: Row, wanted: String): Int = when {
        wanted.length < 2 -> NO_MATCH
        row.meaningWords.firstOrNull() == wanted -> 2
        wanted in row.meaningWords -> 3
        wanted.length >= 4 && row.entry.meaning.contains(wanted, ignoreCase = true) -> 5
        else -> NO_MATCH
    }

    private companion object {
        const val NO_MATCH = Int.MAX_VALUE
        const val UNRANKED = 1_000_000
        const val LONGEST_SYLLABLE = 6
        val SYLLABLE_BREAK = Regex("(?<=[1-5])|[\\s']+")

        fun parseCharacter(line: String): Row {
            val fields = line.split('\t')
            val symbol = fields[0]
            val readings = fields[2].split(',').filter { it.isNotEmpty() }
            val meaning = fields[3]
            val hsk3 = fields[9].toInt()
            val hsk2 = fields[10].toInt()
            return Row(
                entry = SymbolEntry(
                    symbol = symbol,
                    strokeCount = fields[1].toInt(),
                    readings = readings,
                    meaning = meaning,
                    radical = fields[4].ifEmpty { null },
                    components = fields[5].symbols().filterNot { it == symbol || isLayoutMark(it) }.distinct(),
                    hint = fields[6].ifEmpty { null },
                    variants = fields[7].symbols(),
                    tags = buildList {
                        if (hsk3 > 0) add(if (hsk3 == 7) "HSK 7–9" else "HSK $hsk3")
                        if (hsk2 > 0) add("HSK 2.0 · $hsk2")
                    },
                ),
                rank = fields[8].toInt().let { if (it == 0) UNRANKED else it },
                syllables = readings.map(Pinyin::parse),
                meaningWords = meaning.lowercase().split(',', ';', '(', ')')
                    .map { it.trim().removePrefix("to ").removePrefix("a ").removePrefix("the ") }
                    .filter { it.isNotEmpty() },
            )
        }

        fun parseWord(line: String): WordRow {
            val (text, traditional, pinyin, meaning) = line.split('\t')
            return WordRow(
                Word(text, traditional.takeIf { it != text }, pinyin, meaning),
                Pinyin.letters(pinyin),
            )
        }

        /** Ideographic description characters say how the parts are arranged, such as ⿰ for side by side. */
        fun isLayoutMark(symbol: String) = symbol.codePointAt(0) in 0x2FF0..0x2FFF
    }
}

/** Splits text into characters, keeping those outside the basic plane whole. */
internal fun String.symbols(): List<String> = buildList {
    var i = 0
    while (i < this@symbols.length) {
        val end = this@symbols.offsetByCodePoints(i, 1)
        add(this@symbols.substring(i, end))
        i = end
    }
}
