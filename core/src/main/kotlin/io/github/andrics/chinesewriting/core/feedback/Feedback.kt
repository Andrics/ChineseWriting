package io.github.andrics.chinesewriting.core.feedback

import java.net.URLEncoder
import kotlinx.serialization.Serializable

/** Remembers when feedback was written, so that nobody sends a flood of it by accident or for fun. */
@Serializable
data class FeedbackLog(
    /** Milliseconds since 1970, oldest first. */
    val sentAt: List<Long> = emptyList(),
) {
    /** How many milliseconds are left until the next message is allowed, or 0 if it is allowed at [now]. */
    fun waitAt(now: Long): Long {
        val recent = recentAt(now)
        val cooldown = recent.lastOrNull()?.let { it + COOLDOWN - now } ?: 0
        val dailyLimit = if (recent.size < MAX_PER_DAY) 0 else recent[recent.size - MAX_PER_DAY] + DAY - now
        return maxOf(cooldown, dailyLimit, 0)
    }

    fun record(now: Long) = FeedbackLog(recentAt(now) + now)

    /** Leaves out times in the future, which would lock the form for long after the clock was corrected. */
    private fun recentAt(now: Long) = sentAt.filter { it in now - DAY + 1..now }.sorted()

    companion object {
        const val COOLDOWN = 5 * 60_000L
        const val MAX_PER_DAY = 5
        private const val DAY = 24 * 60 * 60_000L
    }
}

/** A message to the developer. Whatever is typed or pasted, it can only become a subject and a text. */
class FeedbackMail(subject: String, message: String) {
    private val subject = subject.replace(NOT_IN_A_LINE, " ").trim().limitTo(MAX_SUBJECT)
    private val message = message.replace("\r\n", "\n").replace(NOT_IN_A_TEXT, "").trim().limitTo(MAX_MESSAGE)

    val isComplete get() = subject.isNotEmpty() && message.isNotEmpty()

    /**
     * A mailto link (RFC 6068). Everything is encoded, so the text can't add recipients or headers.
     *
     * @param details about the app and the device, added below the message
     */
    fun toUri(address: String, details: String): String {
        val body = "$message\n\n--\n$details".replace("\n", "\r\n")
        return "mailto:$address?subject=${encode("[Chinese Writing] $subject")}&body=${encode(body)}"
    }

    companion object {
        const val MAX_SUBJECT = 100
        const val MAX_MESSAGE = 2_000
        private val NOT_IN_A_LINE = Regex("""[\p{Cntrl}\u2028\u2029]+""")
        private val NOT_IN_A_TEXT = Regex("""[\p{Cntrl}&&[^\n\t]]""")

        /** The encoder is made for forms, where a space becomes a plus. */
        private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
    }
}

/** The first [length] characters, without half of an emoji or rare character at the end. */
fun String.limitTo(length: Int): String = when {
    this.length <= length -> this
    this[length - 1].isHighSurrogate() -> take(length - 1)
    else -> take(length)
}
