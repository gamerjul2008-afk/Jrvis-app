package com.jarvis.assistant

import android.content.Context
import android.content.Intent
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Wraps SpeechRecognizer (listen) + TextToSpeech (speak) for full voice-chat loop. */
class VoiceEngine(
    ctx: Context,
    private val onHeard: (String) -> Unit,
    private val onState: (String) -> Unit
) : RecognitionListener {

    private val appContext = ctx.applicationContext
    private val recognizer: SpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        recognizer.setRecognitionListener(this)
        tts = TextToSpeech(appContext) { st ->
            ttsReady = st == TextToSpeech.SUCCESS
            tts?.language = Locale.US
            tts?.setPitch(0.9f)
        }
    }

    fun speak(text: String) {
        if (!ttsReady) return
        tts?.setSpeechRate(1.0f)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    fun listen() {
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            recognizer.startListening(i)
            onState("Listening…")
        } else onState("Speech recognition not available on this device")
    }

    fun shutdown() {
        recognizer.destroy(); tts?.shutdown()
    }

    /* RecognitionListener */
    override fun onReadyForSpeech(p0: android.os.Bundle?) { onState("Listening…") }
    override fun onBeginningOfSpeech() { onState("🎤 …") }
    override fun onRmsChanged(p0: Float) {}
    override fun onBufferReceived(p0: ByteArray?) {}
    override fun onEndOfSpeech() { onState("Processing…") }
    override fun onError(e: Int) {
        onState(if (e == SpeechRecognizer.ERROR_NO_MATCH) "Tap the core to talk" else "Tap to retry")
    }
    override fun onResults(results: android.os.Bundle?) {
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull().orEmpty()
        onState("Tap the core to talk")
        if (text.isNotBlank()) onHeard(text)
    }
    override fun onPartialResults(p0: android.os.Bundle?) {}
    override fun onEvent(p0: Int, p1: android.os.Bundle?) {}
}
