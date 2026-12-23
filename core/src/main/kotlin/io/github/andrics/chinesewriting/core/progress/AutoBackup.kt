package io.github.andrics.chinesewriting.core.progress

import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** A place for backup files. All functions throw an [IOException] if it can't be reached. */
interface BackupFolder {
    fun list(): List<String>

    /** Creates a new file. */
    fun write(name: String, text: String)

    fun delete(name: String)
}

/** Belongs to one device, so it must not be part of a backup itself. */
@Serializable
data class AutoBackupState(
    /** Where the backups go, or null if they are switched off. */
    val folder: String? = null,
    val folderName: String = "",
    /** Tells apart the files of devices that share a folder. */
    val deviceId: String = "",
    /** Milliseconds since 1970. */
    val savedAt: Long? = null,
    val savedHash: Int? = null,
    val hasFailed: Boolean = false,
)

/**
 * Saves the progress to a folder whenever it has changed.
 *
 * Every backup is a new file, and older ones are only deleted after it is complete. The last backup of
 * each of the last [KEPT_DAYS] days with practice stays.
 */
class AutoBackup(
    private val store: JsonFileStore<AutoBackupState>,
    private val progress: JsonFileStore<Progress>,
    private val fileNamePrefix: String,
    private val open: (String) -> BackupFolder,
    private val now: () -> LocalDateTime = LocalDateTime::now,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lock = Mutex()

    val state: StateFlow<AutoBackupState> = store.value

    fun turnOn(folder: String, folderName: String) = store.update { old ->
        AutoBackupState(folder, folderName, old.deviceId.ifEmpty { List(4) { ID_LETTERS.random() }.joinToString("") })
    }

    fun turnOff() = store.update { AutoBackupState(deviceId = it.deviceId) }

    /** Makes a backup if there is something new to save. */
    suspend fun run() = lock.withLock {
        withContext(dispatcher) {
            val old = state.value
            val location = old.folder ?: return@withContext
            // Empty progress is worth nothing, and after a reset it must not push out the real backups.
            if (progress.value.value.isEmpty) return@withContext
            val text = progress.encode()
            if (text.hashCode() == old.savedHash && !old.hasFailed) return@withContext

            val time = now()
            val prefix = "$fileNamePrefix-${old.deviceId}-"
            val result: (AutoBackupState) -> AutoBackupState = try {
                val folder = open(location)
                folder.write(prefix + FORMAT.format(time) + SUFFIX, text)
                deleteOld(folder, prefix)
                val millis = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                ({ it.copy(savedAt = millis, savedHash = text.hashCode(), hasFailed = false) })
            } catch (_: IOException) {
                ({ it.copy(hasFailed = true) })
            }
            // The folder may have been changed in the meantime.
            store.update { if (it.folder == location) result(it) else it }
        }
    }

    private fun deleteOld(folder: BackupFolder, prefix: String) {
        try {
            for (name in outdated(folder.list(), prefix)) folder.delete(name)
        } catch (_: IOException) {
            // The backup itself is safe. The next one tries again.
        }
    }

    companion object {
        const val KEPT_DAYS = 7
        private const val SUFFIX = ".json"
        private const val ID_LETTERS = "abcdefghjkmnpqrstuvwxyz23456789"
        private const val DATE_LENGTH = 10
        private val FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd-HHmmss")
        private val TIME = Regex("""\d{4}-\d{2}-\d{2}-\d{6}""")

        /** The files among [names] that start with [prefix] and are no longer needed. Other files are never included. */
        internal fun outdated(names: List<String>, prefix: String): List<String> {
            val own = names
                .filter { it.startsWith(prefix) && it.endsWith(SUFFIX) }
                .filter { TIME.matches(it.removePrefix(prefix).removeSuffix(SUFFIX)) }
            val kept = own.groupBy { it.removePrefix(prefix).take(DATE_LENGTH) }.toSortedMap().values
                .map { it.max() }.takeLast(KEPT_DAYS)
            return own - kept.toSet()
        }
    }
}
