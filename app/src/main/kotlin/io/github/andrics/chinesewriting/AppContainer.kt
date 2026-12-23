package io.github.andrics.chinesewriting

import android.app.Application
import android.content.Context
import io.github.andrics.chinesewriting.chinese.ChineseWritingSystem
import io.github.andrics.chinesewriting.core.model.WritingSystem
import io.github.andrics.chinesewriting.core.progress.JsonFileStore
import io.github.andrics.chinesewriting.core.progress.Progress
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import io.github.andrics.chinesewriting.platform.Speaker
import io.github.andrics.chinesewriting.settings.Settings
import io.github.andrics.chinesewriting.ui.components.GlyphCache
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Creates the objects that live as long as the app. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** To add a language, add its [WritingSystem] here. */
    val systems: List<WritingSystem> = listOf(
        ChineseWritingSystem { name -> context.assets.open(name) },
    )
    val system: WritingSystem = systems.first()

    val settings = JsonFileStore(File(context.filesDir, "settings.json"), Settings.serializer(), Settings(), scope)
    val progress = JsonFileStore(File(context.filesDir, "progress.json"), Progress.serializer(), Progress(), scope)
    val glyphs = GlyphCache(system)
    val speaker = Speaker(context, system.speechTag)

    init {
        // Read the dictionary while the first screen appears, so that searching starts at once.
        scope.launch(Dispatchers.IO) { system.search("a", 1) }
    }

    fun today(): Long = LocalDate.now().toEpochDay()

    fun updateProgress(change: (SystemProgress) -> SystemProgress) = progress.update { it.update(system.id, change) }
}

class ChineseWritingApplication : Application() {
    val container by lazy { AppContainer(this) }
}
