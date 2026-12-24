package io.github.andrics.chinesewriting.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrics.chinesewriting.core.feedback.FeedbackLog
import io.github.andrics.chinesewriting.core.feedback.FeedbackMail
import io.github.andrics.chinesewriting.core.feedback.limitTo
import io.github.andrics.chinesewriting.ui.LocalServices
import io.github.andrics.chinesewriting.ui.components.TopBar
import kotlinx.coroutines.delay

/** Where feedback goes. Everyone who writes some sees this address. */
internal const val FEEDBACK_ADDRESS = "andr1csofficial@gmail.com"

/** Hands the message to the user's email app, so that this app needs neither internet access nor a password. */
@Composable
fun FeedbackScreen() {
    val services = LocalServices.current
    val context = LocalContext.current
    val details = remember { describeDevice(context) }
    val log by services.feedback.value.collectAsStateWithLifecycle()
    val wait = remainingWait(log)
    var subject by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var isWithoutEmailApp by rememberSaveable { mutableStateOf(false) }
    val mail = FeedbackMail(subject, message)

    fun send() {
        val now = System.currentTimeMillis()
        // The button can be tapped twice before it is drawn as disabled.
        if (services.feedback.value.value.waitAt(now) > 0) return
        try {
            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(mail.toUri(FEEDBACK_ADDRESS, details))))
            services.feedback.update { it.record(now) }
            isWithoutEmailApp = false
        } catch (_: ActivityNotFoundException) {
            isWithoutEmailApp = true
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Send feedback")
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 680.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "Found a mistake, or missing something? Your message opens in your email app, and you send it from there.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.limitTo(FeedbackMail.MAX_SUBJECT) },
                    modifier = Modifier.fillMaxWidth().testTag("subject"),
                    label = { Text("Subject") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.limitTo(FeedbackMail.MAX_MESSAGE) },
                    modifier = Modifier.fillMaxWidth().testTag("message"),
                    label = { Text("Message") },
                    supportingText = { Text("${message.length} of ${FeedbackMail.MAX_MESSAGE}") },
                    minLines = 6,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Text(
                    "Added to the email, to help find mistakes: $details. You can remove it there.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isWithoutEmailApp) {
                    SelectionContainer {
                        Text(
                            "There is no email app on this device. You can write to $FEEDBACK_ADDRESS from another one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (wait > 0) {
                    Text(
                        "Your message is in your email app. You can write another one in ${describeWait(wait)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Button(onClick = ::send, enabled = mail.isComplete && wait == 0L) { Text("Open in email app") }
            }
        }
    }
}

/** The milliseconds until the next message is allowed, counting down. */
@Composable
private fun remainingWait(log: FeedbackLog): Long {
    val wait by produceState(log.waitAt(System.currentTimeMillis()), log) {
        do {
            value = log.waitAt(System.currentTimeMillis())
            delay(1_000)
        } while (value > 0)
    }
    return wait
}

private fun describeWait(millis: Long): String {
    val minutes = (millis + 59_999) / 60_000
    val hours = (minutes + 59) / 60
    return when {
        minutes == 1L -> "a minute"
        minutes <= 60 -> "$minutes minutes"
        else -> "$hours hours"
    }
}

private fun describeDevice(context: Context): String {
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
    return "app version $version, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}"
}
