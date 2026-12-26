package com.topikvideo.app.ui.voice

import android.Manifest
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.topikvideo.app.log.ErrorLogManager

/** Управление распознаванием речи на экране. */
class VoiceInputController(private val startInternal: () -> Unit) {
    fun start() = startInternal()
}

/**
 * Прямое распознавание речи через Android SpeechRecognizer (без tvlauncher).
 * Разрешение RECORD_AUDIO запрашивается при первом нажатии на микрофон.
 */
@Composable
fun rememberVoiceInput(
    languageTag: String = "ru-RU",
    onText: (String) -> Unit,
): VoiceInputController {
    val context = LocalContext.current
    val textCallback = rememberUpdatedState(onText)
    val recognizerRef = remember { arrayOfNulls<SpeechRecognizer>(1) }

    fun begin() {
        val recognizer = recognizerRef[0] ?: SpeechRecognizer.createSpeechRecognizer(context).also { created ->
            created.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!text.isNullOrBlank()) textCallback.value(text)
                }

                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onError(error: Int) {
                    ErrorLogManager.log("speech", "SpeechRecognizer onError=$error")
                }

                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            recognizerRef[0] = created
            created
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure { ErrorLogManager.log("speech", "Не удалось запустить распознавание", it) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) begin() else ErrorLogManager.log("speech", "Разрешение RECORD_AUDIO не выдано")
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recognizerRef[0]?.destroy() }
            recognizerRef[0] = null
        }
    }

    return remember {
        VoiceInputController {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) begin() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
