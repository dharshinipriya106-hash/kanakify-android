package com.example.ai

import android.content.Context
import android.os.Build
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OnDeviceAiStatus {
    API_TOO_LOW,
    UNAVAILABLE,
    DOWNLOADABLE,
    DOWNLOADING,
    AVAILABLE
}

/**
 * Optional on-device Gemini Nano wrapper using the official Android ML Kit GenAI Prompt API
 * (com.google.mlkit:genai-prompt). Strictly on-device AICore — NO cloud API key, NO remote
 * financial data upload, NO consumer Gemini app automation.
 *
 * All calculations and database writes remain strictly deterministic & user-confirmed.
 */
class OnDeviceAiManager(context: Context) {
    private val appContext = context.applicationContext
    private var model: GenerativeModel? = null

    private val _status = MutableStateFlow(
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) OnDeviceAiStatus.API_TOO_LOW
        else OnDeviceAiStatus.UNAVAILABLE
    )
    val status: StateFlow<OnDeviceAiStatus> = _status.asStateFlow()

    private val _downloadProgress = MutableStateFlow<String?>(null)
    val downloadProgress: StateFlow<String?> = _downloadProgress.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private fun getOrCreateModel(): GenerativeModel? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        if (model != null) return model
        return try {
            // Generation.getClient() returns the official AICore-backed GenerativeModel
            val client = Generation.getClient()
            model = client
            client
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun refreshCapability() {
        _lastError.value = null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            _status.value = OnDeviceAiStatus.API_TOO_LOW
            return
        }
        try {
            val client = getOrCreateModel()
            if (client == null) {
                _status.value = OnDeviceAiStatus.UNAVAILABLE
                return
            }
            when (client.checkStatus()) {
                FeatureStatus.AVAILABLE -> _status.value = OnDeviceAiStatus.AVAILABLE
                FeatureStatus.DOWNLOADABLE -> _status.value = OnDeviceAiStatus.DOWNLOADABLE
                FeatureStatus.DOWNLOADING -> _status.value = OnDeviceAiStatus.DOWNLOADING
                else -> _status.value = OnDeviceAiStatus.UNAVAILABLE
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _status.value = OnDeviceAiStatus.UNAVAILABLE
            _lastError.value = t.message
        }
    }

    /**
     * Only invoked after explicit user consent in Settings.
     */
    suspend fun downloadModelIfSupported() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            _status.value = OnDeviceAiStatus.API_TOO_LOW
            return
        }
        val client = getOrCreateModel() ?: run {
            _status.value = OnDeviceAiStatus.UNAVAILABLE
            return
        }
        _lastError.value = null
        _status.value = OnDeviceAiStatus.DOWNLOADING
        try {
            client.download().collect { dlStatus ->
                when (dlStatus) {
                    is DownloadStatus.DownloadStarted -> {
                        _downloadProgress.value = "Started"
                    }
                    is DownloadStatus.DownloadProgress -> {
                        _downloadProgress.value = "${dlStatus.totalBytesDownloaded / (1024 * 1024)} MB"
                    }
                    is DownloadStatus.DownloadCompleted -> {
                        _downloadProgress.value = null
                        _status.value = OnDeviceAiStatus.AVAILABLE
                    }
                    is DownloadStatus.DownloadFailed -> {
                        _downloadProgress.value = null
                        _status.value = OnDeviceAiStatus.DOWNLOADABLE
                        _lastError.value = dlStatus.e.message
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _downloadProgress.value = null
            _status.value = OnDeviceAiStatus.UNAVAILABLE
            _lastError.value = t.message
        }
    }

    /**
     * Optional helper that only assists clarifying a free-form voice utterance locally.
     * Caller MUST still run deterministic VoiceEntryParser / DB resolution and require owner confirmation.
     */
    suspend fun normalizeFreeFormDraftHint(rawTranscript: String): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        if (_status.value != OnDeviceAiStatus.AVAILABLE) return null
        val client = getOrCreateModel() ?: return null
        return try {
            val prompt = """
                Rewrite this short Tamil/Tanglish/English transport business voice note into ONE simple structured line.
                Do NOT invent missing names, dates, or amounts. Keep original words if unsure.
                Voice note: "$rawTranscript"
            """.trimIndent()
            val response = client.generateContent(prompt)
            response.candidates.firstOrNull()?.text?.trim()?.takeIf { it.isNotBlank() }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    fun close() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                model?.close()
            }
        } catch (_: Throwable) {
        } finally {
            model = null
        }
    }
}
