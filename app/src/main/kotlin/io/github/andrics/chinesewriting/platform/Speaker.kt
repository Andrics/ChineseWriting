package io.github.andrics.chinesewriting.platform

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Reads text aloud with the device's speech engine. */
class Speaker(context: Context, languageTag: String) {
    private val available = MutableStateFlow(false)
    private var engine: TextToSpeech? = null

    /** False until the engine is ready, and for good if the device has no voice for the language. */
    val isAvailable: StateFlow<Boolean> = available.asStateFlow()

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            val ready = engine
            if (status == TextToSpeech.SUCCESS && ready != null) {
                available.value = ready.setLanguage(Locale.forLanguageTag(languageTag)) >= TextToSpeech.LANG_AVAILABLE
                ready.setSpeechRate(SPEECH_RATE)
            }
        }
    }

    fun speak(text: String) {
        if (available.value) engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
    }

    private companion object {
        const val SPEECH_RATE = 0.85f
    }
}
