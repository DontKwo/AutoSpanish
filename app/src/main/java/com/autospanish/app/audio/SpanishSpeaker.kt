package com.autospanish.app.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** Lightweight wrapper over Android's offline [TextToSpeech] configured for Spanish. */
class SpanishSpeaker(context: Context) {
    @Volatile private var ready: Boolean = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            ready = true
        }
    }

    fun speak(text: String) {
        val cleaned = text.trim()
        if (!ready || cleaned.isEmpty()) return
        val esEs = Locale.forLanguageTag("es-ES")
        val langStatus = tts.setLanguage(esEs)
        if (langStatus == TextToSpeech.LANG_MISSING_DATA || langStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.forLanguageTag("es"))
        }
        tts.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "autospanish_${System.nanoTime()}")
    }

    fun release() {
        tts.stop()
        tts.shutdown()
    }
}

@Composable
fun rememberSpanishSpeaker(): (String) -> Unit {
    val context = LocalContext.current
    val speaker = remember(context) { SpanishSpeaker(context) }
    DisposableEffect(speaker) {
        onDispose { speaker.release() }
    }
    return remember(speaker) { { word -> speaker.speak(word) } }
}
