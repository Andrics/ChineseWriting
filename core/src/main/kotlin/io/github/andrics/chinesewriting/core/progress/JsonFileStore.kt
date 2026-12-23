package io.github.andrics.chinesewriting.core.progress

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Keeps one value in memory and mirrors it to a JSON file.
 *
 * The file is replaced in one step, so a crash leaves either the old or the new version. A file that
 * can't be read is kept next to it with the suffix ".damaged" instead of being overwritten.
 */
class JsonFileStore<T>(
    private val file: File,
    private val serializer: KSerializer<T>,
    default: T,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lock = Mutex()
    private val state = MutableStateFlow(read() ?: default)

    val value: StateFlow<T> = state.asStateFlow()

    fun update(change: (T) -> T) {
        state.update(change)
        scope.launch { save() }
    }

    /** Writes the current value and returns when it is on disk. */
    suspend fun save() = withContext(dispatcher) {
        lock.withLock { write(encode()) }
    }

    fun encode(): String = JSON.encodeToString(serializer, state.value)

    /** @throws SerializationException if [text] is not a value of this store */
    fun restore(text: String) {
        val restored = try {
            JSON.decodeFromString(serializer, text)
        } catch (e: IllegalArgumentException) {
            throw SerializationException("Not a valid backup", e)
        }
        update { restored }
    }

    private fun read(): T? {
        if (!file.exists()) return null
        return try {
            JSON.decodeFromString(serializer, file.readText())
        } catch (_: IllegalArgumentException) {
            file.copyTo(File(file.path + ".damaged"), overwrite = true)
            null
        } catch (_: IOException) {
            null
        }
    }

    private fun write(text: String) {
        file.absoluteFile.parentFile?.mkdirs()
        val temporary = File(file.path + ".tmp")
        temporary.writeText(text)
        Files.move(
            temporary.toPath(),
            file.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    }

    private companion object {
        val JSON = Json {
            ignoreUnknownKeys = true
            // Values that were renamed or removed in a later version fall back to their defaults.
            coerceInputValues = true
        }
    }
}
