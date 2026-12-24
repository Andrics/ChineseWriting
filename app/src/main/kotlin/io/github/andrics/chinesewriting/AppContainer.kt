package io.github.andrics.chinesewriting

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import io.github.andrics.chinesewriting.chinese.ChineseWritingSystem
import io.github.andrics.chinesewriting.core.feedback.FeedbackLog
import io.github.andrics.chinesewriting.core.model.WritingSystem
import io.github.andrics.chinesewriting.core.progress.AutoBackup
import io.github.andrics.chinesewriting.core.progress.AutoBackupState
import io.github.andrics.chinesewriting.core.progress.JsonFileStore
import io.github.andrics.chinesewriting.core.progress.Progress
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import io.github.andrics.chinesewriting.platform.DocumentFolder
import io.github.andrics.chinesewriting.platform.Speaker
import io.github.andrics.chinesewriting.settings.Settings
import io.github.andrics.chinesewriting.ui.components.GlyphCache
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Creates the objects that live as long as the app. */
class AppContainer(private val context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** To add a language, add its [WritingSystem] here. */
    val systems: List<WritingSystem> = listOf(
        ChineseWritingSystem { name -> context.assets.open(name) },
    )
    val system: WritingSystem = systems.first()

    val settings = JsonFileStore(File(context.filesDir, "settings.json"), Settings.serializer(), Settings(), scope)
    val progress = JsonFileStore(File(context.filesDir, "progress.json"), Progress.serializer(), Progress(), scope)
    val feedback = JsonFileStore(File(context.noBackupFilesDir, "feedback.json"), FeedbackLog.serializer(), FeedbackLog(), scope)
    val autoBackup = AutoBackup(
        // Android copies the other files to a new device, where the folder and the device id would be wrong.
        JsonFileStore(File(context.noBackupFilesDir, "auto-backup.json"), AutoBackupState.serializer(), AutoBackupState(), scope),
        progress,
        fileNamePrefix = "chinese-writing-" + Build.MODEL.replace(Regex("[^A-Za-z0-9]+"), "-"),
        open = { DocumentFolder(context.contentResolver, Uri.parse(it)) },
    )
    val glyphs = GlyphCache(system)
    val speaker = Speaker(context, system.speechTag)

    init {
        // Read the dictionary while the first screen appears, so that searching starts at once.
        scope.launch(Dispatchers.IO) { system.search("a", 1) }
        // Catches up if the app was closed before the last backup was complete.
        backUp()
    }

    fun today(): Long = LocalDate.now().toEpochDay()

    fun updateProgress(change: (SystemProgress) -> SystemProgress) = progress.update { it.update(system.id, change) }

    /** Saves an automatic backup, if they are on and there is something new. */
    fun backUp() {
        scope.launch { autoBackup.run() }
    }

    /** Starts automatic backups to a folder that was chosen in the system's folder picker. */
    fun turnOnAutoBackup(folder: Uri) {
        scope.launch {
            val resolver = context.contentResolver
            val name = withContext(Dispatchers.IO) {
                try {
                    resolver.takePersistableUriPermission(folder, DocumentFolder.PERMISSIONS)
                    DocumentFolder(resolver, folder).displayName()
                } catch (_: SecurityException) {
                    null // The first backup fails too and reports it.
                } catch (_: IOException) {
                    null
                }
            }
            val previous = autoBackup.state.value.folder
            autoBackup.turnOn(folder.toString(), name ?: "the chosen folder")
            if (previous != null && previous != folder.toString()) release(previous)
            autoBackup.run()
        }
    }

    fun turnOffAutoBackup() {
        val previous = autoBackup.state.value.folder
        autoBackup.turnOff()
        if (previous != null) release(previous)
    }

    private fun release(folder: String) {
        try {
            context.contentResolver.releasePersistableUriPermission(Uri.parse(folder), DocumentFolder.PERMISSIONS)
        } catch (_: SecurityException) {
            // The user has already taken it away.
        }
    }
}

class ChineseWritingApplication : Application() {
    val container by lazy { AppContainer(this) }
}
