package com.jarvis.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * Wake-word service: keeps listening in the background for "hey Jarvis".
 * When detected, listens once more for the actual command and executes it.
 *
 * Runs as a foreground service (persistent notification) so Android keeps it
 * alive while the app is closed. Uses looped SpeechRecognizer — no extra
 * wake-word library needed. Toggle from the app's ⚙ menu.
 */
class WakeWordService : Service(), RecognitionListener {

    companion object {
        const val CHANNEL_ID = "jarvis_wake"
        const val NOTIF_ID = 42
        const val ACTION_START = "com.jarvis.assistant.WAKE_START"
        const val ACTION_STOP = "com.jarvis.assistant.WAKE_STOP"

        /** Latest status snapshot, polled by the UI. */
        @Volatile var status: String = "Wake word ON — say \"Hey Jarvis\""
            private set

        var isRunning = false
            private set

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, WakeWordService::class.java).setAction(ACTION_START))
        }
        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, WakeWordService::class.java).setAction(ACTION_STOP))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var commandPhase = false

    private val restart = object : Runnable {
        override fun run() {
            if (!isRunning) return
            startListening()
            handler.postDelayed(this, 4500) // recognizer auto-timeouts; keep the loop warm
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            else -> {
                startForeground(NOTIF_ID, buildNotification())
                isRunning = true
                if (recognizer == null) {
                    recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                        setRecognitionListener(this@WakeWordService)
                    }
                }
                restart.run()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacks(restart)
        recognizer?.destroy(); recognizer = null
        super.onDestroy()
    }

    private fun startListening() {
        val r = recognizer ?: return
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try { r.startListening(i) } catch (_: Exception) {}
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "JARVIS Wake Word",
                NotificationManager.IMPORTANCE_LOW))
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("JARVIS is awake")
            .setContentText("Listening for \"Hey Jarvis\"")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
    }

    /* ---------- RecognitionListener ---------- */

    override fun onResults(results: android.os.Bundle?) {
        val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?: return
        val heard = texts.firstOrNull()?.lowercase()?.trim() ?: return

        if (!commandPhase) {
            // Detection phase: look for the wake phrase
            val triggers = listOf("hey jarvis", "hay jarvis", "hi jarvis", "jervis", "jarvis")
            val hit = triggers.firstOrNull { heard.contains(it) } ?: run {
                status = "Wake word ON — say \"Hey Jarvis\""; return
            }
            status = "⚡ \"Hey Jarvis\" detected — listening…"
            // Switch to command phase: capture the next utterance
            commandPhase = true
            startListening()
        } else {
            // Command phase: this utterance is the command
            commandPhase = false
            val command = heard.ifBlank { null }
            status = "Executing: \"$heard\""
            command?.let { executeCommand(it) }
        }
    }

    /** Runs the command through the shared brain; speaks the reply aloud. */
    private fun executeCommand(cmd: String) {
        val brain = CommandBrain(this)
        val engine = VoiceEngine(this, onHeard = {}, onState = {})
        val result = brain.handle(cmd)
        engine.speak(result.reply)
        Thread { result.action?.invoke() }.start()
        handler.postDelayed({ engine.shutdown() }, result.reply.length * 60L + 1500)
    }

    override fun onError(error: Int) {
        // Busy/reconnect/no-match — the restart loop recovers automatically
    }

    override fun onReadyForSpeech(p0: android.os.Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(p0: Float) {}
    override fun onBufferReceived(p0: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(p0: android.os.Bundle?) {}
    override fun onEvent(p0: Int, p1: android.os.Bundle?) {}
}
