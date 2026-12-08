package com.ahmer.airassistant.assistant

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ahmer.airassistant.AirAssistantApp
import com.ahmer.airassistant.R

@RequiresApi(Build.VERSION_CODES.S)
class WakePhraseService : Service(), RecognitionListener {
    private val handler = Handler(Looper.getMainLooper())
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private var recognizer: SpeechRecognizer? = null
    private var headsetId: Int? = null
    private var started = false
    private var stopping = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finish()
            return START_NOT_STICKY
        }
        if (started) return START_NOT_STICKY
        started = true

        val stopIntent = PendingIntent.getService(
            this, 0, Intent(this, WakePhraseService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        try {
            startForeground(
                1002,
                NotificationCompat.Builder(this, AirAssistantApp.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("AirPods voice test")
                    .setContentText("Listening for “Hey Google” for up to one minute")
                    .setOngoing(true)
                    .addAction(0, "Stop", stopIntent)
                    .build(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
            startRouting()
        } catch (_: RuntimeException) {
            finish("Couldn't start the AirPods voice test.")
        }
        return START_NOT_STICKY
    }

    private fun startRouting() {
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            finish("On-device speech recognition is unavailable.")
            return
        }
        val headset = audio.availableCommunicationDevices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO &&
                it.productName.contains("AirPods", ignoreCase = true)
        }
        if (headset == null || !audio.setCommunicationDevice(headset)) {
            finish("Connect your AirPods and enable Phone calls for them.")
            return
        }
        headsetId = headset.id
        handler.postDelayed({ finish("AirPods voice test ended.") }, 60_000)
        waitForRoute(20)
    }

    private fun waitForRoute(attempts: Int) {
        if (audio.communicationDevice?.id == headsetId) {
            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this).apply {
                setRecognitionListener(this@WakePhraseService)
            }
            listen()
        } else if (attempts == 0) {
            finish("Android couldn't select the AirPods audio route.")
        } else {
            handler.postDelayed({ waitForRoute(attempts - 1) }, 150)
        }
    }

    private fun listen() {
        if (stopping) return
        if (audio.communicationDevice?.id != headsetId) {
            finish("The AirPods audio route changed.")
            return
        }
        recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
        })
    }

    override fun onResults(results: Bundle?) {
        if (stopping) return
        val phrases = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        if (phrases.any { WAKE_PHRASE.containsMatchIn(it) }) {
            finish()
            AssistantLauncher(this).launchAssistant()
        } else {
            retry()
        }
    }

    override fun onError(error: Int) {
        if (stopping) return
        when (error) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> retry()
            else -> finish("On-device speech recognition stopped (error $error).")
        }
    }

    private fun retry() {
        handler.postDelayed({ listen() }, 250)
    }

    private fun finish(message: String? = null) {
        releaseListener()
        if (message != null) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        stopSelf()
    }

    private fun releaseListener() {
        stopping = true
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        if (headsetId != null) audio.clearCommunicationDevice()
        headsetId = null
    }

    override fun onDestroy() {
        releaseListener()
        super.onDestroy()
    }

    override fun onReadyForSpeech(params: Bundle?) = Unit
    override fun onBeginningOfSpeech() = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEndOfSpeech() = Unit
    override fun onPartialResults(partialResults: Bundle?) = Unit
    override fun onEvent(eventType: Int, params: Bundle?) = Unit

    companion object {
        private const val ACTION_STOP = "com.ahmer.airassistant.STOP_WAKE_TEST"
        private val WAKE_PHRASE = Regex("""^\s*hey[\s,]+google\b""", RegexOption.IGNORE_CASE)

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) {
                Toast.makeText(context, "Enable Display over other apps first.", Toast.LENGTH_SHORT).show()
                return
            }
            ContextCompat.startForegroundService(context, Intent(context, WakePhraseService::class.java))
        }
    }
}
