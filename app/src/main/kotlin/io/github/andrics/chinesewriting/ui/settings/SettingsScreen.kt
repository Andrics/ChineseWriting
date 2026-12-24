package io.github.andrics.chinesewriting.ui.settings

import android.os.Build
import android.provider.DocumentsContract
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrics.chinesewriting.core.ink.PenInput
import io.github.andrics.chinesewriting.core.practice.Strictness
import io.github.andrics.chinesewriting.core.progress.AutoBackup
import io.github.andrics.chinesewriting.core.progress.Progress
import io.github.andrics.chinesewriting.core.progress.SystemProgress
import io.github.andrics.chinesewriting.core.progress.merge
import io.github.andrics.chinesewriting.navigation.Route
import io.github.andrics.chinesewriting.settings.GridStyle
import io.github.andrics.chinesewriting.settings.InkStyle
import io.github.andrics.chinesewriting.settings.Settings
import io.github.andrics.chinesewriting.settings.ThemeMode
import io.github.andrics.chinesewriting.ui.LocalNavigator
import io.github.andrics.chinesewriting.ui.LocalProgress
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.LocalSettings
import io.github.andrics.chinesewriting.ui.components.TopBar
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

@Composable
fun SettingsScreen() {
    val services = LocalServices.current
    val navigator = LocalNavigator.current
    val settings = LocalSettings.current
    fun change(edit: Settings.() -> Settings) = services.settings.update { it.edit() }

    Column(Modifier.fillMaxSize()) {
        TopBar("Settings")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Group("Appearance") {
                Choice(
                    "Theme", settings.theme,
                    listOf(ThemeMode.System to "Same as device", ThemeMode.Light to "Light", ThemeMode.Dark to "Dark"),
                ) { change { copy(theme = it) } }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Toggle("Colours from the wallpaper", null, settings.dynamicColor) { change { copy(dynamicColor = it) } }
                }
                Choice(
                    "Squares", settings.grid,
                    listOf(
                        GridStyle.Rice to "Rice 米", GridStyle.Field to "Field 田",
                        GridStyle.Nine to "Nine 九", GridStyle.Plain to "Plain",
                    ),
                ) { change { copy(grid = it) } }
            }
            Group("Writing") {
                Choice(
                    "Draw with", settings.penInput,
                    listOf(
                        PenInput.Auto to "Automatic", PenInput.PenOnly to "Pen only", PenInput.PenAndFinger to "Pen and finger",
                    ),
                    detail = when (settings.penInput) {
                        PenInput.Auto -> "Fingers work too, but your palm is ignored while you use a pen."
                        PenInput.PenOnly -> "Touch never draws."
                        PenInput.PenAndFinger -> "Everything that touches the page draws, including your palm."
                    },
                ) { change { copy(penInput = it) } }
                Choice(
                    "Strictness", settings.strictness,
                    listOf(Strictness.Relaxed to "Relaxed", Strictness.Normal to "Normal", Strictness.Strict to "Strict"),
                ) { change { copy(strictness = it) } }
                Choice(
                    "After a correct stroke, show", settings.ink,
                    listOf(InkStyle.Model to "The model stroke", InkStyle.Handwriting to "My handwriting"),
                ) { change { copy(ink = it) } }
                Choice(
                    "Stroke order animation", settings.animationSpeed,
                    listOf(0.5f to "Slow", 1f to "Normal", 1.8f to "Fast"),
                ) { change { copy(animationSpeed = it) } }
                Toggle("I write with my left hand", "Puts the controls on the right on wide screens", settings.leftHanded) {
                    change { copy(leftHanded = it) }
                }
            }
            Group("Practice") {
                GoalSlider(settings.dailyGoal) { change { copy(dailyGoal = it) } }
                Toggle("Go on by itself", "Moves to the next one after two or three stars", settings.autoAdvance) {
                    change { copy(autoAdvance = it) }
                }
                Toggle("Say it when finished", "Needs a Chinese voice on this device", settings.speakOnFinish) {
                    change { copy(speakOnFinish = it) }
                }
                Toggle("Vibrate", null, settings.haptics) { change { copy(haptics = it) } }
            }
            Group("Your progress") {
                AutoBackupSetting()
                BackupButtons()
            }
            Group("About") {
                Text(
                    "Everything stays on this device. The app needs no account and no internet.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { navigator.open(Route.Feedback) }) { Text("Send feedback") }
                    OutlinedButton(onClick = { navigator.open(Route.Licenses) }) { Text("Sources and licenses") }
                }
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.widthIn(max = 680.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Card(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
        }
    }
}

@Composable
private fun <T> Choice(
    title: String,
    selected: T,
    options: List<Pair<T, String>>,
    detail: String? = null,
    onSelect: (T) -> Unit,
) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((value, label) in options) {
                FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
            }
        }
        if (detail != null) Detail(detail)
    }
}

@Composable
private fun Toggle(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (detail != null) Detail(detail)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun Detail(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun GoalSlider(goal: Int, onChange: (Int) -> Unit) {
    var value by remember(goal) { mutableStateOf(goal.toFloat()) }
    Column {
        Text("Daily goal: ${value.roundToInt()} characters", style = MaterialTheme.typography.titleSmall)
        Slider(
            value = value,
            onValueChange = { value = it },
            onValueChangeFinished = { onChange(value.roundToInt()) },
            valueRange = 5f..100f,
            steps = 18,
        )
    }
}

/** Where the folder picker opens. Another folder can be chosen from there. */
private val DOCUMENTS = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")

@Composable
private fun AutoBackupSetting() {
    val services = LocalServices.current
    val context = LocalContext.current
    val backup by services.autoBackup.state.collectAsStateWithLifecycle()
    val chooseFolder = rememberLauncherForActivityResult(OpenDocumentTree()) { uri ->
        if (uri != null) services.turnOnAutoBackup(uri)
    }
    val isOn = backup.folder != null

    Column {
        Toggle(
            "Back up automatically",
            "Saves your progress to a folder you choose whenever you leave the app. " +
                "The last ${AutoBackup.KEPT_DAYS} days with practice are kept.",
            isOn,
        ) { if (it) chooseFolder.launch(DOCUMENTS) else services.turnOffAutoBackup() }
        if (isOn) {
            val savedAt = backup.savedAt
            if (backup.hasFailed) {
                Text(
                    "The last backup to ${backup.folderName} failed. Choose the folder again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (savedAt != null) {
                val time = DateUtils.formatDateTime(context, savedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME)
                Detail("Last backup to ${backup.folderName}: $time")
            } else {
                Detail("The first backup to ${backup.folderName} is made once you have some progress.")
            }
            TextButton(onClick = { chooseFolder.launch(DOCUMENTS) }) { Text("Change folder") }
        }
    }
}

@Composable
private fun BackupButtons() {
    val services = LocalServices.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf<Progress?>(null) }
    var isConfirmingReset by remember { mutableStateOf(false) }
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)!!.use { it.write(services.progress.encode().encodeToByteArray()) }
                }
                say("Backup saved")
            } catch (_: IOException) {
                say("The backup could not be saved")
            }
        }
    }
    val import = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                }
                val backup = withContext(Dispatchers.Default) { services.progress.decode(text) }
                if (backup.isEmpty) say("There is no progress in this file") else loaded = backup
            } catch (_: IOException) {
                say("The file could not be read")
            } catch (_: SerializationException) {
                say("This file is not a backup of this app")
            }
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = { export.launch("chinese-writing-backup.json") }) { Text("Save a backup") }
        OutlinedButton(onClick = { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) {
            Text("Load a backup")
        }
        TextButton(onClick = { isConfirmingReset = true }) { Text("Reset progress", color = MaterialTheme.colorScheme.error) }
    }
    loaded?.let { backup ->
        LoadBackupDialog(
            inBackup = backup[services.system.id].cards.size,
            onMerge = {
                services.progress.update { it.merge(backup) }
                loaded = null
                say("Progress merged")
            },
            onReplace = {
                services.progress.update { backup }
                loaded = null
                say("Progress replaced")
            },
            onCancel = { loaded = null },
        )
    }
    if (isConfirmingReset) {
        AlertDialog(
            onDismissRequest = { isConfirmingReset = false },
            title = { Text("Reset progress?") },
            text = { Text("This removes all learned characters, statistics and favourites. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    services.updateProgress { SystemProgress() }
                    isConfirmingReset = false
                }) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { isConfirmingReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LoadBackupDialog(inBackup: Int, onMerge: () -> Unit, onReplace: () -> Unit, onCancel: () -> Unit) {
    val here = LocalProgress.current.cards.size
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Merge with your progress?") },
        text = {
            Text(
                "Characters in the backup: $inBackup\nCharacters on this device: $here\n\n" +
                    "Merging keeps what you learned on both. To bring another device up to date as well, " +
                    "save a backup here afterwards and merge it there.\n\n" +
                    "Replacing removes the progress on this device.",
            )
        },
        confirmButton = { TextButton(onClick = onMerge) { Text("Merge") } },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
            TextButton(onClick = onReplace) { Text("Replace", color = MaterialTheme.colorScheme.error) }
        },
    )
}
