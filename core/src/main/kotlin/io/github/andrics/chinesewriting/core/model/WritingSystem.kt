package io.github.andrics.chinesewriting.core.model

import io.github.andrics.chinesewriting.core.geometry.Point

/** What the app knows about a symbol besides how to write it. */
data class SymbolEntry(
    val symbol: String,
    val strokeCount: Int,
    /** Pronunciations, the most common one first. */
    val readings: List<String>,
    val meaning: String,
    /** The part that dictionaries sort the symbol under, such as a Chinese radical. */
    val radical: String? = null,
    /** Smaller symbols that this one is built from. */
    val components: List<String> = emptyList(),
    /** A note on how the symbol is built, to help remember it. */
    val hint: String? = null,
    /** Other written forms, such as the traditional form of a simplified character. */
    val variants: List<String> = emptyList(),
    /** Short labels such as "HSK 1". */
    val tags: List<String> = emptyList(),
)

data class Word(val text: String, val alternateText: String?, val reading: String, val meaning: String)

/** A set of symbols to learn in order. */
data class Course(val id: String, val title: String, val description: String, val levels: List<CourseLevel>)

data class CourseLevel(val id: String, val title: String, val units: List<CourseUnit>) {
    val symbols: List<String> = units.flatMap { it.symbols }
}

/** A lesson: few enough symbols to learn in one sitting. */
data class CourseUnit(val id: String, val title: String, val symbols: List<String>)

/** Wording that differs between languages, so that the screens don't have to know which one they show. */
data class WritingSystemLabels(
    val symbol: String,
    val symbols: String,
    val radical: String,
    val variants: String,
    val searchHint: String,
)

/**
 * Everything that is specific to one language.
 *
 * To add a language, implement this interface in a module of its own and register it where the app
 * creates its writing systems. Practice, review scheduling, progress and all screens work through
 * this interface only.
 *
 * Functions may read files, so call them off the main thread. Implementations must be thread-safe.
 */
interface WritingSystem {
    /** Stable id. Progress is stored under it, so it must never change. */
    val id: String
    val name: String

    /** BCP 47 tag used for speech. */
    val speechTag: String
    val labels: WritingSystemLabels

    fun courses(): List<Course>

    fun entry(symbol: String): SymbolEntry?

    fun glyph(symbol: String): Glyph?

    fun words(symbol: String, limit: Int = 6): List<Word>

    /** Finds symbols by the symbol itself, its reading or its meaning, best match first. */
    fun search(query: String, limit: Int = 60): List<SymbolEntry>

    /** Finds symbols that look like the drawn [strokes], best match first. */
    fun recognize(strokes: List<List<Point>>, limit: Int = 12): List<SymbolEntry>
}
