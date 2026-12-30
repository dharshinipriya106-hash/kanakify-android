package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

enum class TtsResult {
    STARTED,
    ENGINE_UNAVAILABLE,
    LANGUAGE_MISSING
}

/**
 * Local TextToSpeech helper for reading confirmed voice summaries and offline Q&A answers
 * in Tamil (ta-IN) or English (en-IN) with graceful fallback when voice packs are absent.
 */
class SummaryTtsHelper(
    context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var initialized = false
    private var engineFailed = false

    private fun ensureInitialized(onReady: () -> Unit) {
        if (initialized) {
            onReady()
            return
        }
        if (engineFailed) {
            onReady()
            return
        }
        try {
            tts = TextToSpeech(appContext) { status ->
                initialized = true
                engineFailed = status != TextToSpeech.SUCCESS
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onSpeakingChanged(true)
                    }
                    override fun onDone(utteranceId: String?) {
                        onSpeakingChanged(false)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onSpeakingChanged(false)
                    }
                })
                onReady()
            }
        } catch (_: Throwable) {
            engineFailed = true
            initialized = true
            onReady()
        }
    }

    fun speak(text: String, languageTag: String, onStatus: (TtsResult) -> Unit) {
        if (text.isBlank()) return
        ensureInitialized {
            val engine = tts
            if (engineFailed || engine == null) {
                onStatus(TtsResult.ENGINE_UNAVAILABLE)
                return@ensureInitialized
            }
            try {
                val locale = Locale.forLanguageTag(languageTag)
                val res = engine.setLanguage(locale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    onStatus(TtsResult.LANGUAGE_MISSING)
                    return@ensureInitialized
                }
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
                onStatus(TtsResult.STARTED)
            } catch (_: Throwable) {
                onStatus(TtsResult.ENGINE_UNAVAILABLE)
            }
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
        onSpeakingChanged(false)
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        } finally {
            tts = null
            initialized = false
        }
    }
}
