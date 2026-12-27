package com.example.services

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.UvApplication
import com.example.data.CharacterId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Foreground service that continuously listens for the wake words "UV", "Radha", or "Keshvi"
 * (and user-edited character names) using Android's SpeechRecognizer with a visible notification.
 * Automatically pauses when the active Gemini Live session owns the microphone.
 */
class WakeWordForegroundService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isDestroyed = false

    private val restartRunnable = Runnable {
        if (!isDestroyed && !isPausedForLiveSession) {
            startRecognitionLoop()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        val app = application as? UvApplication
        app?.container?.repository?.log("INFO", "WakeWord", "WakeWordForegroundService started")

        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }

        mainHandler.post { initRecognizerAndStart() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                (application as? UvApplication)?.container?.prefs?.setWakeWordEnabled(false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                isPausedForLiveSession = true
                mainHandler.post { stopRecognition() }
            }
            ACTION_RESUME -> {
                isPausedForLiveSession = false
                mainHandler.postDelayed(restartRunnable, 600L)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isDestroyed = true
        _isRunning.value = false
        mainHandler.removeCallbacksAndMessages(null)
        stopRecognition()
        speechRecognizer?.destroy()
        speechRecognizer = null
        (application as? UvApplication)?.container?.repository
            ?.log("INFO", "WakeWord", "WakeWordForegroundService stopped")
        super.onDestroy()
    }

    private fun initRecognizerAndStart() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            (application as? UvApplication)?.container?.repository
                ?.log("WARN", "WakeWord", "SpeechRecognizer unavailable on this device")
            return
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { isListening = true }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { isListening = false }
                override fun onError(error: Int) {
                    isListening = false
                    val delayMs = when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1500L
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> 5000L
                        else -> 700L
                    }
                    scheduleRestart(delayMs)
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    if (checkMatchesForWakeWord(matches)) {
                        scheduleRestart(2500L)
                    } else {
                        scheduleRestart(400L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    checkMatchesForWakeWord(matches)
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        startRecognitionLoop()
    }

    private fun startRecognitionLoop() {
        if (isDestroyed || isPausedForLiveSession || isListening) return
        val recognizer = speechRecognizer ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "gu-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "gu-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
        }
        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            scheduleRestart(1500L)
        }
    }

    private fun stopRecognition() {
        isListening = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (!isDestroyed && !isPausedForLiveSession) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun checkMatchesForWakeWord(matches: List<String>): Boolean {
        val app = application as? UvApplication ?: return false
        for (phrase in matches) {
            val lower = phrase.lowercase(Locale.getDefault())
            val matchedChar = app.container.prefs.findCharacterByVoiceName(lower)
            if (matchedChar != null) {
                app.container.repository.log("INFO", "WakeWord", "Wake word detected: \"$phrase\" -> $matchedChar")
                triggerAssistant(matchedChar)
                return true
            }
        }
        return false
    }

    private fun triggerAssistant(characterId: CharacterId) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_WAKE_CHARACTER, characterId.name)
            putExtra(EXTRA_AUTO_START_LIVE, true)
        }
        try {
            startActivity(launchIntent)
        } catch (_: Exception) {
        }
        (application as? UvApplication)?.container?.repository?.postNotification(
            "Wake word heard",
            "Switched to ${characterId.defaultName}"
        )
    }

    private fun buildNotification() = NotificationCompat.Builder(this, UvApplication.CHANNEL_WAKE_WORD)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(getString(R.string.wake_notification_title))
        .setContentText(getString(R.string.wake_notification_text))
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                100,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .addAction(
            0,
            getString(R.string.action_stop),
            PendingIntent.getService(
                this,
                101,
                Intent(this, WakeWordForegroundService::class.java).apply { action = ACTION_STOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    companion object {
        const val NOTIFICATION_ID = 4102
        const val ACTION_STOP = "com.example.action.STOP_WAKE_WORD"
        const val ACTION_PAUSE = "com.example.action.PAUSE_WAKE_WORD"
        const val ACTION_RESUME = "com.example.action.RESUME_WAKE_WORD"
        const val EXTRA_WAKE_CHARACTER = "extra_wake_character"
        const val EXTRA_AUTO_START_LIVE = "extra_auto_start_live"

        @Volatile
        var isPausedForLiveSession = false

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }
}
