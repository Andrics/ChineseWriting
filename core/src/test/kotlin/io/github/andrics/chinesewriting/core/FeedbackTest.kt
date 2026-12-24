package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.feedback.FeedbackLog
import io.github.andrics.chinesewriting.core.feedback.FeedbackMail
import io.github.andrics.chinesewriting.core.feedback.limitTo
import java.net.URI
import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE

class FeedbackTest {
    private val start = 1_800_000_000_000L

    /** The parts of the link, decoded like an email app does. */
    private fun read(uri: String): Pair<String, Map<String, String>> {
        val (address, query) = URI(uri).rawSchemeSpecificPart.split("?")
        return address to query.split("&").associate {
            val (name, value) = it.split("=")
            name to URLDecoder.decode(value, "UTF-8")
        }
    }

    @Test
    fun `there is a pause after each message`() {
        assertEquals(0, FeedbackLog().waitAt(start))
        val log = FeedbackLog().record(start)
        assertEquals(5 * MINUTE, log.waitAt(start))
        assertEquals(1, log.waitAt(start + 5 * MINUTE - 1))
        assertEquals(0, log.waitAt(start + 5 * MINUTE))
    }

    @Test
    fun `there is a limit for each day`() {
        var log = FeedbackLog()
        for (hour in 0 until FeedbackLog.MAX_PER_DAY) {
            assertEquals(0, log.waitAt(start + hour * HOUR))
            log = log.record(start + hour * HOUR)
        }
        assertEquals(19 * HOUR, log.waitAt(start + 5 * HOUR))
        assertEquals(0, log.waitAt(start + 24 * HOUR))
        // Only one message is a day old by then, so the next one has to wait for the second.
        log = log.record(start + 24 * HOUR)
        assertEquals(HOUR, log.waitAt(start + 24 * HOUR))
        assertEquals("old times are forgotten", FeedbackLog.MAX_PER_DAY, log.sentAt.size)
    }

    @Test
    fun `a corrected clock does not lock the form`() {
        val log = FeedbackLog().record(start + 1_000 * HOUR)
        assertEquals(0, log.waitAt(start))
        assertEquals(listOf(start), log.record(start).sentAt)
    }

    @Test
    fun `the mail has the subject, the message and the details`() {
        val (address, fields) = read(FeedbackMail(" 笔顺 & more ", "100% good + 很好 😀\nBye\n").toUri("me@example.com", "Version 1"))
        assertEquals("me@example.com", address)
        assertEquals("[Chinese Writing] 笔顺 & more", fields["subject"])
        assertEquals("100% good + 很好 😀\r\nBye\r\n\r\n--\r\nVersion 1", fields["body"])
    }

    @Test
    fun `text can't add recipients or headers`() {
        val attack = "Hi\r\nBcc: a@example.com\u2028x&bcc=b@example.com?cc=c@example.com#%0d%0aTo:d@example.com\u0000"
        val uri = FeedbackMail(attack, attack).toUri("me@example.com", "Version 1")
        assertEquals(1, uri.count { it == '?' })
        assertFalse(uri, uri.contains('#'))
        val (address, fields) = read(uri)
        assertEquals("me@example.com", address)
        assertEquals(setOf("subject", "body"), fields.keys)
        assertFalse(fields.getValue("subject").any { it.isISOControl() || it == '\u2028' })
        assertFalse(fields.getValue("body").contains('\u0000'))
    }

    @Test
    fun `both parts are needed and have a maximum length`() {
        assertTrue(FeedbackMail("a", "b").isComplete)
        assertFalse(FeedbackMail(" \n", "b").isComplete)
        assertFalse(FeedbackMail("a", "\t ").isComplete)
        val (_, fields) = read(FeedbackMail("s".repeat(9_999), "m".repeat(9_999)).toUri("me@example.com", ""))
        assertEquals(FeedbackMail.MAX_SUBJECT, fields.getValue("subject").count { it == 's' })
        assertEquals(FeedbackMail.MAX_MESSAGE, fields.getValue("body").count { it == 'm' })
        assertEquals("ab", "ab😀".limitTo(3))
        assertEquals("ab😀", "ab😀c".limitTo(4))
    }
}
