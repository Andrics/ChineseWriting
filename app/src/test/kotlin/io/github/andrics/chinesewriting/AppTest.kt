package io.github.andrics.chinesewriting

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.core.net.MailTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.andrics.chinesewriting.core.geometry.GLYPH_SIZE
import io.github.andrics.chinesewriting.core.geometry.Point
import io.github.andrics.chinesewriting.core.geometry.resample
import io.github.andrics.chinesewriting.core.practice.PracticeMode
import io.github.andrics.chinesewriting.core.practice.PracticeResult
import io.github.andrics.chinesewriting.core.progress.Progress
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.ui.settings.FEEDBACK_ADDRESS
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val PHONE = "w411dp-h891dp-xhdpi"
private const val PHONE_DARK = "w411dp-h891dp-night-xhdpi"
private const val TABLET = "w1280dp-h800dp-hdpi"
private const val TABLET_DARK = "w1280dp-h800dp-night-hdpi"

/** Uses the app like a person would, on a phone and on a tablet, and takes the screenshots. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = PHONE)
class AppTest {
    @get:Rule
    val compose: AndroidComposeTestRule<*, MainActivity> = createAndroidComposeRule<MainActivity>()

    private val container get() = (compose.activity.application as ChineseWritingApplication).container
    private val progress get() = container.progress.value.value["zh"]

    private fun screenshot(name: String) {
        // Symbols load on another thread, which the test framework doesn't wait for.
        repeat(5) {
            Thread.sleep(150)
            compose.waitForIdle()
        }
        compose.onRoot().captureRoboImage(File(System.getProperty("screenshots.dir"), "$name.png").path)
    }

    private fun waitForText(text: String) = compose.waitUntil(20_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForTag(tag: String) = compose.waitUntil(20_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun SemanticsNodeInteraction.draw(line: List<Point>, scale: Float = 1f) = performTouchInput {
        val points = line.resample(12).map { Offset(it.x / GLYPH_SIZE * width * scale, it.y / GLYPH_SIZE * width * scale) }
        down(points.first())
        for (point in points.drop(1)) moveTo(point)
        up()
    }

    private fun write(symbol: String, strokes: Int = Int.MAX_VALUE) {
        for (stroke in container.system.glyph(symbol)!!.strokes.take(strokes)) {
            compose.onNodeWithTag("canvas").draw(stroke.median)
            compose.waitForIdle()
        }
    }

    /** Two weeks of practice, so that the screens have something to show. */
    private fun practiseForTwoWeeks() {
        val symbols = container.system.courses().first().levels.first().symbols.take(46)
        var history = SystemProgress()
        symbols.forEachIndexed { index, symbol ->
            val missed = if (index % 5 == 3) setOf(0) else emptySet()
            for (day in listOf(13L - index / 4, 11L - index / 5)) {
                if (day == 6L) continue
                history = history.record(
                    PracticeResult(symbol, PracticeMode.Memory, 4, missed, 0, 0.8f),
                    container.today() - day.coerceAtLeast(0),
                )
            }
        }
        val favorites = listOf("爱", "龙", "书", "梦", "福").fold(history) { all, it -> all.toggleFavorite(it) }
        compose.runOnUiThread { container.updateProgress { favorites } }
    }

    @Test
    fun `a first lesson from start to finish`() {
        waitForText("Start lesson")
        screenshot("phone-learn-new")
        click("Start lesson")
        waitForTag("canvas")
        screenshot("phone-practice-trace")
        write("一")
        waitForText("Perfect")
        assertEquals(1, progress.today(container.today()).written)
        click("Next")
        waitForText("Stroke 1 of 1")
        compose.onNodeWithText("?").assertIsDisplayed()
        write("一")
        waitForText("Perfect")
        assertEquals(3, progress.cards.getValue("一").bestStars)
        compose.onNodeWithContentDescription("Back").performClick()
        waitForText("Continue lesson")
    }

    @Test
    fun `mistakes are explained and lead to a hint`() {
        open("学")
        click("Write")
        waitForTag("canvas")
        write("学", strokes = 3)
        val strokes = container.system.glyph("学")!!.strokes
        compose.onNodeWithTag("canvas").draw(strokes[7].median)
        waitForText("That is stroke 8. Stroke 4 comes first")
        compose.onNodeWithTag("canvas").draw(strokes[3].median.reversed())
        waitForText("start from the other end")
        compose.onNodeWithContentDescription("Show the next stroke").assertExists()
        screenshot("phone-practice-hint")
        compose.onNodeWithContentDescription("Undo").assertIsEnabled().performClick()
        waitForText("Stroke 3 of 8")
    }

    @Test
    fun `search by pinyin and by drawing`() {
        click("Dictionary")
        compose.onNodeWithTag("search").performTextInput("xue2")
        waitForText("xué")
        screenshot("phone-dictionary")
        compose.onNodeWithContentDescription("Draw a character").performClick()
        waitForTag("search-canvas")
        for (stroke in container.system.glyph("木")!!.strokes) {
            compose.onNodeWithTag("search-canvas").draw(stroke.median, scale = 0.9f)
            compose.waitForIdle()
        }
        waitForText("mù")
        screenshot("phone-dictionary-draw")
        compose.onAllNodesWithText("mù").onFirst().performClick()
        waitForText("Trace")
    }

    @Test
    fun `a character page explains the character`() {
        open("好")
        compose.waitUntil(20_000) {
            compose.onAllNodesWithContentDescription("Play stroke order").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("hǎo · hào").assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous stroke").performClick()
        waitForText("Stroke 5 of 6")
        screenshot("phone-character")
        compose.onNodeWithContentDescription("Add to favourites").performClick()
        assertTrue("好" in progress.favorites)
    }

    @Test
    @Config(sdk = [35], qualifiers = PHONE_DARK)
    fun `dark theme on a phone`() {
        practiseForTwoWeeks()
        waitForText("Review")
        screenshot("phone-learn-dark")
        click("Progress")
        waitForText("Last two weeks")
        screenshot("phone-progress-dark")
        open("龙")
        click("Trace")
        waitForTag("canvas")
        write("龙", strokes = 2)
        compose.mainClock.advanceTimeBy(1_000)
        screenshot("phone-practice-dark")
    }

    @Test
    @Config(sdk = [35], qualifiers = TABLET)
    fun `light theme on a tablet`() {
        practiseForTwoWeeks()
        waitForText("Review")
        screenshot("tablet-learn")
        compose.onNode(hasText("First steps") and hasText("Simple characters", substring = true)).performClick()
        // It opens at the first lesson that has something new.
        waitForText("Nature")
        screenshot("tablet-course")
        open("爱")
        compose.mainClock.advanceTimeBy(3_000)
        screenshot("tablet-character")
        click("Write")
        waitForTag("canvas")
        write("爱", strokes = 6)
        compose.mainClock.advanceTimeBy(1_000)
        screenshot("tablet-practice")
        compose.onNodeWithContentDescription("Start over").performClick()
        write("爱")
        waitForText("Perfect")
        compose.mainClock.advanceTimeBy(1_500)
        screenshot("tablet-practice-done")
        click("Finish")
        waitForText("All perfect")
        screenshot("tablet-summary")
    }

    @Test
    @Config(sdk = [35], qualifiers = TABLET_DARK)
    fun `dark theme on a tablet`() {
        practiseForTwoWeeks()
        waitForText("Review")
        screenshot("tablet-learn-dark")
        click("Pad")
        compose.onNodeWithContentDescription("Text to copy").performClick()
        compose.onNode(hasText("Shown faintly in the squares")).performTextInput("福寿")
        click("Show")
        compose.waitForIdle()
        compose.onNodeWithTag("pad").draw(container.system.glyph("之")!!.strokes[2].median, scale = 0.3f)
        assertTrue(compose.onAllNodesWithContentDescription("Undo").fetchSemanticsNodes().isNotEmpty())
        screenshot("tablet-pad-dark")
        click("Settings")
        waitForText("Appearance")
        screenshot("tablet-settings-dark")
    }

    @Test
    fun `a backup of another device is merged or replaces the progress`() {
        practiseForTwoWeeks()
        val before = progress
        val other = Progress().update("zh") {
            it.record(PracticeResult("鑫", PracticeMode.Memory, 24, emptySet(), 0, 0.8f), container.today()).toggleFavorite("鑫")
        }
        container.progress.update { other }
        val file = File.createTempFile("backup", ".json").apply { writeText(container.progress.encode()) }
        container.progress.update { it.update("zh") { before } }
        compose.runOnUiThread { navigator().open(Route.Settings) }

        loadBackup(file)
        waitForText("Characters in the backup: 1")
        screenshot("phone-merge")
        click("Merge")
        compose.waitForIdle()
        assertEquals(before.cards.keys + "鑫", progress.cards.keys)
        assertEquals(before.favorites + "鑫", progress.favorites)

        loadBackup(file)
        waitForText("Characters in the backup: 1")
        click("Replace")
        compose.waitForIdle()
        assertEquals(other["zh"], progress)

        // Any JSON file can be opened, but one without progress must not remove what is there.
        file.writeText("{}")
        loadBackup(file)
        repeat(5) {
            Thread.sleep(100)
            compose.waitForIdle()
        }
        compose.onNodeWithText("Replace").assertDoesNotExist()
        assertEquals(other["zh"], progress)
    }

    @Test
    fun `automatic backups ask for a folder and report a failure`() {
        practiseForTwoWeeks()
        compose.runOnUiThread { navigator().open(Route.Settings) }
        waitForText("Back up automatically")
        compose.onNodeWithText("Back up automatically").performScrollTo().performClick()
        val request = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, request.action)
        answer(request, Uri.parse("content://missing.app/tree/folder"))
        waitForText("failed. Choose the folder again")
        compose.onNodeWithText("Change folder").performScrollTo()
        screenshot("phone-backup-failed")
        compose.onNodeWithText("Back up automatically").performScrollTo().performClick()
        compose.onNodeWithText("Change folder").assertDoesNotExist()
        assertEquals(null, container.autoBackup.state.value.folder)
    }

    @Test
    fun `feedback opens in the email app and then has to wait`() {
        val send = openFeedback()
        send.assertIsNotEnabled()
        compose.onNodeWithTag("subject").performTextInput("Stroke order of 学")
        send.assertIsNotEnabled()
        compose.onNodeWithTag("message").performTextInput("x".repeat(3_000))
        compose.onNodeWithText("2000 of 2000").assertExists()
        compose.onNodeWithTag("message").performTextReplacement("The third stroke & the fourth look swapped.")
        screenshot("phone-feedback")

        send.performScrollTo().assertIsEnabled().performClick()
        val request = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_SENDTO, request.action)
        val mail = MailTo.parse(request.data!!)
        assertEquals(FEEDBACK_ADDRESS, mail.to)
        assertEquals("[Chinese Writing] Stroke order of 学", mail.subject)
        assertTrue(mail.body, mail.body!!.startsWith("The third stroke & the fourth look swapped.\r\n"))

        waitForText("You can write another one in 5 minutes")
        send.assertIsNotEnabled()
        assertEquals(1, container.feedback.value.value.sentAt.size)
        // Leaving the screen does not end the pause.
        compose.onNodeWithContentDescription("Back").performClick()
        openFeedback().assertIsNotEnabled()
        waitForText("You can write another one in")
    }

    @Test
    @Config(sdk = [35], qualifiers = PHONE_DARK)
    fun `feedback without an email app shows the address`() {
        shadowOf(compose.activity.application).checkActivities(true)
        val send = openFeedback()
        compose.onNodeWithTag("subject").performTextInput("Hello")
        compose.onNodeWithTag("message").performTextInput("很好用！")
        send.performScrollTo().performClick()
        waitForText(FEEDBACK_ADDRESS)
        screenshot("phone-feedback-dark")
        // Nothing was sent, so there is nothing to wait for.
        send.assertIsEnabled()
        assertTrue(container.feedback.value.value.sentAt.isEmpty())
    }

    /** Returns the button that sends the message. */
    private fun openFeedback(): SemanticsNodeInteraction {
        compose.runOnUiThread { navigator().open(Route.Settings) }
        waitForText("Send feedback")
        compose.onNodeWithText("Send feedback").performScrollTo().performClick()
        waitForTag("subject")
        return compose.onNodeWithText("Open in email app")
    }

    private fun loadBackup(file: File) {
        waitForText("Load a backup")
        compose.onNodeWithText("Load a backup").performScrollTo().performClick()
        answer(shadowOf(compose.activity).nextStartedActivityForResult.intent, Uri.fromFile(file))
    }

    private fun answer(request: Intent, uri: Uri) = compose.runOnUiThread {
        shadowOf(compose.activity).receiveResult(request, Activity.RESULT_OK, Intent().setData(uri))
    }

    private fun open(symbol: String) {
        compose.runOnUiThread { navigator().open(Route.Symbol(symbol)) }
        waitForText("Trace")
    }

    private fun navigator() =
        ViewModelProvider(compose.activity)[MainViewModel::class.java].navigator
}
