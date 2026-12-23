package io.github.andrics.chinesewriting.chinese

import java.text.Normalizer

/** A pinyin syllable without its tone mark. Tone 0 means that no tone was given. */
internal data class Syllable(val letters: String, val tone: Int)

internal object Pinyin {
    private const val TONE_MARKS = "\u0304\u0301\u030C\u0300"

    /** Reads "hǎo", "hao3" and "hao". Accepts "v" and "u:" for "ü". */
    fun parse(text: String): Syllable {
        var tone = 0
        val letters = StringBuilder()
        for (char in Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)) {
            when {
                char in TONE_MARKS -> tone = TONE_MARKS.indexOf(char) + 1
                char in '1'..'5' -> tone = char - '0'
                char.isLetter() || char == '\u0308' -> letters.append(char)
                char == ':' -> letters.append('\u0308')
            }
        }
        val plain = Normalizer.normalize(letters, Normalizer.Form.NFC).replace('v', 'ü')
        return Syllable(plain, tone)
    }

    /** Letters only, for comparing whole words: "nǐ hǎo" becomes "nihao". */
    fun letters(text: String): String = parse(text).letters
}
