package io.github.andrics.chinesewriting

import android.net.Uri
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.platform.DocumentFolder
import java.io.ByteArrayOutputStream
import java.util.regex.Pattern
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Chooses a folder in the folder picker of Android and checks the files that arrive there. */
@RunWith(AndroidJUnit4::class)
class AutoBackupTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val container get() = (compose.activity.application as ChineseWritingApplication).container

    @After
    fun cleanUp() {
        compose.runOnUiThread {
            container.turnOffAutoBackup()
            container.updateProgress { SystemProgress() }
        }
    }

    @Test
    fun progressIsSavedToTheChosenFolder() {
        device.executeShellCommand("mkdir -p /sdcard/Documents")
        compose.runOnUiThread {
            container.updateProgress { it.toggleFavorite("人") }
            ViewModelProvider(compose.activity)[MainViewModel::class.java].navigator.open(Route.Settings)
        }
        waitForText("Back up automatically")
        compose.onNodeWithText("Back up automatically").performScrollTo().performClick()
        press("use this folder")
        press("allow")
        waitForText("Last backup to Documents")
        assertEquals(listOf("人"), savedFavorites())

        // Leaving the app saves what is new and removes the older file of the same day.
        val first = container.autoBackup.state.value.savedAt
        compose.runOnUiThread { container.updateProgress { it.toggleFavorite("大") } }
        // File names contain the time in seconds.
        Thread.sleep(1_100)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        val limit = System.currentTimeMillis() + 60_000
        while (container.autoBackup.state.value.savedAt == first && System.currentTimeMillis() < limit) Thread.sleep(100)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        assertEquals(listOf("人", "大"), savedFavorites())
    }

    /** What is in the only backup file. */
    private fun savedFavorites(): List<String> {
        val state = container.autoBackup.state.value
        val resolver = compose.activity.contentResolver
        val tree = Uri.parse(state.folder)
        val name = DocumentFolder(resolver, tree).list().single { "-${state.deviceId}-" in it }
        val text = device.executeShellCommand("cat /sdcard/Documents/$name")
        return container.progress.decode(text)["zh"].favorites
    }

    private fun press(label: String) {
        val selector = By.text(Pattern.compile(label, Pattern.CASE_INSENSITIVE)).clickable(true)
        val button = device.wait(Until.findObject(selector), 60_000)
        checkNotNull(button) { "There is no button \"$label\". On the screen: ${screenTexts()}" }.click()
    }

    /** Shows in the test results what was there instead, such as a message from Android. */
    private fun screenTexts(): List<String> {
        val screen = ByteArrayOutputStream().also(device::dumpWindowHierarchy).toString()
        return Regex(" text=\"([^\"]+)\"").findAll(screen).map { it.groupValues[1] }.toList()
    }

    private fun waitForText(text: String) = compose.waitUntil(60_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }
}
