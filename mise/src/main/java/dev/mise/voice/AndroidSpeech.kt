package dev.mise.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Prefers the on-device recogniser: faster, and kitchen talk stays on the phone. It can claim to be
 * available before its language has been downloaded, so there is a second choice to fall back on.
 *
 * @param context the phone's context, even when called from the glasses: that is where the
 *   microphone permission is granted and the recogniser lives. Must be used on the main thread.
 */
class AndroidEars(private val context: Context) : Ears {
    private val lazyOnDevice = lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        ) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            null
        }
    }
    private val lazyStandard = lazy {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    private val onDevice: SpeechRecognizer? by lazyOnDevice
    private val standard: SpeechRecognizer? by lazyStandard

    // Commands are parsed as English whatever the phone's language.
    private val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")

    private val isAllowed: Boolean
        get() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun listen(onLevel: (Float) -> Unit): Heard {
        if (!isAllowed) return Heard.NotAllowed
        val first = onDevice?.listenOnce(onLevel)
        if (first != null && first != Heard.NotReady) return first
        if (first == Heard.NotReady && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onDevice?.triggerModelDownload(request)
        }
        val second = standard?.listenOnce(onLevel)
        return if (second == null || second == Heard.Unavailable) first ?: Heard.Unavailable else second
    }

    private suspend fun SpeechRecognizer.listenOnce(onLevel: (Float) -> Unit): Heard =
        suspendCancellableCoroutine { continuation ->
            setRecognitionListener(
                object : RecognitionListener {
                    private fun finish(heard: Heard) {
                        if (continuation.isActive) continuation.resume(heard)
                    }

                    override fun onResults(results: Bundle) {
                        val text = results
                            .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull { it.isNotBlank() }
                        finish(if (text == null) Heard.Nothing else Heard.Words(text))
                    }

                    override fun onError(error: Int) = finish(
                        when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> Heard.Nothing

                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> Heard.NotAllowed
                            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> Heard.NotReady
                            else -> Heard.Unavailable
                        },
                    )

                    override fun onRmsChanged(rmsdB: Float) {
                        if (continuation.isActive) onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
                    }

                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                },
            )
            startListening(request)
            continuation.invokeOnCancellation { cancel() }
        }

    override fun close() {
        listOf(lazyOnDevice, lazyStandard).filter { it.isInitialized() }.forEach { it.value?.destroy() }
    }
}

/** Speaks through whichever device [context] belongs to: glasses for a projected activity. */
class AndroidVoice(context: Context) : Voice {
    private var isReady = false
    private var waiting: String? = null
    private val engine: TextToSpeech = TextToSpeech(context) { status -> onInit(status) }

    private fun onInit(status: Int) {
        isReady = status == TextToSpeech.SUCCESS
        if (isReady) waiting?.let(::say)
        waiting = null
    }

    override fun say(text: String) {
        if (isReady) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
        } else {
            waiting = text
        }
    }

    override fun close() = engine.shutdown()
}
