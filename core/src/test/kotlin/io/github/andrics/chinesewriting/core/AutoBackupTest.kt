package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.progress.AutoBackup
import io.github.andrics.chinesewriting.core.progress.AutoBackupState
import io.github.andrics.chinesewriting.core.progress.BackupFolder
import io.github.andrics.chinesewriting.core.progress.JsonFileStore
import io.github.andrics.chinesewriting.core.progress.Progress
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AutoBackupTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private class FakeFolder : BackupFolder {
        val files = sortedMapOf<String, String>()
        var isReachable = true

        override fun list() = check { files.keys.toList() }
        override fun write(name: String, text: String) = check { files[name] = text }
        override fun delete(name: String) = check<Unit> { files.remove(name) }
        private fun <T> check(action: () -> T): T = if (isReachable) action() else throw IOException("gone")
    }

    private val folder = FakeFolder()
    private var now = LocalDateTime.of(2026, 1, 1, 18, 30)

    private inner class Device(scope: TestScope, name: String = "phone") {
        private val dispatcher = StandardTestDispatcher(scope.testScheduler)
        val progress = JsonFileStore(
            File(temporary.root, "$name/progress.json"), Progress.serializer(), Progress(), scope.backgroundScope, dispatcher,
        )
        private val store = JsonFileStore(
            File(temporary.root, "$name/backup.json"), AutoBackupState.serializer(), AutoBackupState(), scope.backgroundScope, dispatcher,
        )
        val backup = AutoBackup(store, progress, "app-$name", { folder }, { now }, dispatcher)

        fun practise(symbol: String) = progress.update { all -> all.update("zh") { it.toggleFavorite(symbol) } }
    }

    @Test
    fun `it saves only when it is on and something has changed`() = runTest {
        val device = Device(this)
        device.practise("人")
        device.backup.run()
        assertTrue(folder.files.isEmpty())

        device.backup.turnOn("uri", "Documents")
        device.backup.run()
        val (name, text) = folder.files.entries.single()
        assertTrue(name, Regex("app-phone-[a-z0-9]{4}-2026-01-01-183000\\.json").matches(name))
        assertEquals(device.progress.value.value, device.progress.decode(text))
        assertTrue(device.backup.state.value.savedAt != null)

        now = now.plusDays(1)
        device.backup.run()
        testScheduler.advanceUntilIdle()
        // The same is true after the app was closed.
        Device(this).backup.run()
        assertEquals(1, folder.files.size)

        device.practise("大")
        device.backup.run()
        assertEquals(2, folder.files.size)

        device.backup.turnOff()
        device.practise("天")
        device.backup.run()
        assertEquals(2, folder.files.size)
        assertNull(device.backup.state.value.folder)
    }

    @Test
    fun `it keeps one file for each of the last seven days`() = runTest {
        val device = Device(this)
        val other = Device(this, "tablet")
        folder.files["holiday.json"] = "not ours"
        for (it in listOf(device, other)) it.backup.turnOn("uri", "Documents")
        other.practise("人")
        other.backup.run()
        repeat(10) { day ->
            repeat(3) {
                now = LocalDateTime.of(2026, 1, 28, 9 + it, 0).plusDays(day.toLong())
                device.practise("字$day-$it")
                device.backup.run()
            }
        }
        val own = folder.files.keys.filter { it.startsWith("app-phone") }
        assertEquals(
            listOf("01-31", "02-01", "02-02", "02-03", "02-04", "02-05", "02-06").map { "2026-$it-110000.json" },
            own.map { it.takeLast(22) },
        )
        assertEquals("the other device and foreign files stay", 9, folder.files.size)
    }

    @Test
    fun `a reset does not overwrite the backup`() = runTest {
        val device = Device(this)
        device.backup.turnOn("uri", "Documents")
        device.practise("人")
        device.backup.run()
        device.progress.update { Progress().update("zh") { it } }
        now = now.plusMinutes(5)
        device.backup.run()
        assertTrue("人" in folder.files.values.single())
    }

    @Test
    fun `a failure is reported and tried again`() = runTest {
        val device = Device(this)
        device.backup.turnOn("uri", "Documents")
        device.practise("人")
        folder.isReachable = false
        device.backup.run()
        assertTrue(device.backup.state.value.hasFailed)
        folder.isReachable = true
        device.backup.run()
        assertFalse(device.backup.state.value.hasFailed)
        assertEquals(1, folder.files.size)
    }
}
