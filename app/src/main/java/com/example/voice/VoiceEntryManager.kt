package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

sealed class VoiceListenState {
    data object Idle : VoiceListenState()
    data class Listening(val onDevice: Boolean, val languageTag: String) : VoiceListenState()
    data class Partial(val text: String) : VoiceListenState()
    data class Result(val text: String) : VoiceListenState()
    data class Error(val errorCode: Int, val kind: VoiceErrorKind) : VoiceListenState()
}

enum class VoiceErrorKind {
    UNAVAILABLE,
    PERMISSION_DENIED,
    LANGUAGE_MISSING,
    NETWORK,
    NO_SPEECH,
    OTHER
}

/**
 * Wraps Android SpeechRecognizer preferring on-device recognition when available (API 31+).
 * Caller must request RECORD_AUDIO permission only when the user taps the mic button.
 */
class VoiceEntryManager(
    private val context: Context,
    private val onStateChanged: (VoiceListenState) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private var activeOnDevice: Boolean = false

    val isAvailable: Boolean
        get() = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context) ||
                    SpeechRecognizer.isRecognitionAvailable(context)
            } else {
                SpeechRecognizer.isRecognitionAvailable(context)
            }
        } catch (_: Throwable) {
            false
        }

    val isOnDeviceAvailable: Boolean
        get() = try {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        } catch (_: Throwable) {
            false
        }

    fun startListening(languageTag: String) {
        stopAndDestroy()
        if (!isAvailable) {
            onStateChanged(VoiceListenState.Error(-1, VoiceErrorKind.UNAVAILABLE))
            return
        }
        try {
            val useOnDevice = isOnDeviceAvailable
            activeOnDevice = useOnDevice
            val sr = if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onStateChanged(VoiceListenState.Listening(useOnDevice, languageTag))
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    val kind = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceErrorKind.PERMISSION_DENIED
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceErrorKind.NO_SPEECH
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> VoiceErrorKind.NETWORK
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> VoiceErrorKind.LANGUAGE_MISSING
                        else -> VoiceErrorKind.OTHER
                    }
                    onStateChanged(VoiceListenState.Error(error, kind))
                }
                override fun onResults(results: Bundle?) {
                    val best = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!best.isNullOrBlank()) {
                        onStateChanged(VoiceListenState.Result(best))
                    } else {
                        onStateChanged(VoiceListenState.Error(SpeechRecognizer.ERROR_NO_MATCH, VoiceErrorKind.NO_SPEECH))
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!partial.isNullOrBlank()) {
                        onStateChanged(VoiceListenState.Partial(partial))
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                if (useOnDevice) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            recognizer = sr
            onStateChanged(VoiceListenState.Listening(useOnDevice, languageTag))
            sr.startListening(intent)
        } catch (_: Throwable) {
            onStateChanged(VoiceListenState.Error(-1, VoiceErrorKind.UNAVAILABLE))
        }
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
        } catch (_: Throwable) {
        }
    }

    fun stopAndDestroy() {
        try {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Throwable) {
        } finally {
            recognizer = null
        }
    }
}
