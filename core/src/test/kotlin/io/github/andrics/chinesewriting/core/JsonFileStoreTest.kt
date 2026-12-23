package io.github.andrics.chinesewriting.core

import io.github.andrics.chinesewriting.core.progress.Card
import io.github.andrics.chinesewriting.core.progress.JsonFileStore
import io.github.andrics.chinesewriting.core.progress.Progress
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JsonFileStoreTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val file get() = File(folder.root, "sub/progress.json")

    private fun TestScope.store(scope: CoroutineScope = backgroundScope) =
        JsonFileStore(file, Progress.serializer(), Progress(), scope, StandardTestDispatcher(testScheduler))

    private fun withCard(symbol: String): (Progress) -> Progress = { progress ->
        progress.update("zh") { it.copy(cards = it.cards + (symbol to Card(dueDay = 7))) }
    }

    @Test
    fun `values survive a restart`() = runTest {
        val store = store()
        launch { repeat(20) { store.update(withCard("字$it")) } }
        testScheduler.advanceUntilIdle()
        store.save()
        val reopened = store()
        assertEquals(20, reopened.value.value["zh"].cards.size)
        assertEquals(store.value.value, reopened.value.value)
    }

    @Test
    fun `a damaged file is kept and does not stop the app`() = runTest {
        file.parentFile.mkdirs()
        file.writeText("{ not json")
        assertEquals(Progress(), store().value.value)
        assertEquals("{ not json", File(file.path + ".damaged").readText())
    }

    @Test
    fun `fields of a newer version are ignored`() = runTest {
        file.parentFile.mkdirs()
        file.writeText("""{"version":9,"future":true,"systems":{"zh":{"favorites":["人"]}}}""")
        assertEquals(listOf("人"), store().value.value["zh"].favorites)
    }

    @Test
    fun `a backup can be restored and a wrong file is refused`() = runTest {
        val store = store()
        store.update(withCard("人"))
        val backup = store.encode()
        store.update { Progress() }
        store.update { store.decode(backup) }
        assertTrue("人" in store.value.value["zh"].cards)
        assertThrows(SerializationException::class.java) { store.decode("hello") }
        assertTrue("人" in store.value.value["zh"].cards)
    }
}
