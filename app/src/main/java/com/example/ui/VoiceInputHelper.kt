package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Stable
class VoiceInputController(
    val isListening: Boolean,
    val rmsNormalized: Float,
    val errorBanner: String?,
    private val onToggleAction: () -> Unit,
    private val onStopAction: () -> Unit,
    private val onClearErrorAction: () -> Unit
) {
    fun toggle() = onToggleAction()
    fun stop() = onStopAction()
    fun clearError() = onClearErrorAction()
}

@Composable
fun rememberVoiceInputController(
    onTranscriptUpdate: (text: String, isFinal: Boolean) -> Unit,
    onListeningStarted: () -> Unit = {},
    onErrorMessage: (String) -> Unit = {}
): VoiceInputController {
    val context = LocalContext.current
    val latestTranscriptCb by rememberUpdatedState(onTranscriptUpdate)
    val latestStartedCb by rememberUpdatedState(onListeningStarted)
    val latestErrorCb by rememberUpdatedState(onErrorMessage)

    var isListening by remember { mutableStateOf(false) }
    var rmsNormalized by remember { mutableFloatStateOf(0f) }
    var errorBanner by remember { mutableStateOf<String?>(null) }

    val recognizerHolder = remember { arrayOfNulls<SpeechRecognizer>(1) }

    val fallbackSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        rmsNormalized = 0f
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                latestTranscriptCb(spoken, true)
            }
        }
    }

    fun launchSystemSpeechDialog() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "it-IT")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Detta impegno, compito o verifica...")
        }
        val launched = runCatching { fallbackSpeechLauncher.launch(intent) }.isSuccess
        if (!launched) {
            isListening = false
            val msg = "Riconoscimento vocale non disponibile su questo dispositivo."
            errorBanner = msg
            latestErrorCb(msg)
        }
    }

    fun startInlineListening() {
        errorBanner = null
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            launchSystemSpeechDialog()
            return
        }
        runCatching {
            recognizerHolder[0]?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizerHolder[0] = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    latestStartedCb()
                }

                override fun onBeginningOfSpeech() {
                    isListening = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    rmsNormalized = norm
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    rmsNormalized = 0f
                }

                override fun onError(error: Int) {
                    isListening = false
                    rmsNormalized = 0f
                    when (error) {
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        SpeechRecognizer.ERROR_NO_MATCH -> {
                            val msg = "Non ho sentito nulla, riprova parlando più vicino."
                            errorBanner = msg
                            latestErrorCb(msg)
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> Unit
                        SpeechRecognizer.ERROR_CLIENT,
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            launchSystemSpeechDialog()
                        }
                        else -> {
                            val msg = "Microfono non riuscito (codice $error). Riprova."
                            errorBanner = msg
                            latestErrorCb(msg)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    rmsNormalized = 0f
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!spoken.isNullOrBlank()) {
                        latestTranscriptCb(spoken, true)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!partial.isNullOrBlank()) {
                        latestTranscriptCb(partial, false)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "it-IT")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            isListening = true
            latestStartedCb()
            recognizer.startListening(intent)
        }.onFailure {
            launchSystemSpeechDialog()
        }
    }

    val recordAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startInlineListening()
        } else {
            // Even if inline RECORD_AUDIO permission is denied, system RecognizerIntent can work cleanly if user speaks there,
            // or show clear message if unavailable.
            val msg = "Permesso microfono necessario per la dettatura diretta."
            errorBanner = msg
            latestErrorCb(msg)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recognizerHolder[0]?.destroy() }
            recognizerHolder[0] = null
        }
    }

    return remember(isListening, rmsNormalized, errorBanner) {
        VoiceInputController(
            isListening = isListening,
            rmsNormalized = rmsNormalized,
            errorBanner = errorBanner,
            onToggleAction = {
                if (isListening) {
                    isListening = false
                    rmsNormalized = 0f
                    runCatching { recognizerHolder[0]?.stopListening() }
                } else {
                    val hasAudio = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasAudio) {
                        startInlineListening()
                    } else {
                        recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            onStopAction = {
                isListening = false
                rmsNormalized = 0f
                runCatching { recognizerHolder[0]?.stopListening() }
            },
            onClearErrorAction = {
                errorBanner = null
            }
        )
    }
}
