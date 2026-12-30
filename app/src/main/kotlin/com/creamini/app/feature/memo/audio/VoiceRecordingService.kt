package com.creamini.app.feature.memo.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val outputPath: String? = null,
    val elapsedMs: Long = 0L,
    val amplitudeNormalized: Float = 0f,
    val completedFilePath: String? = null,
    val completedDurationMs: Long = 0L
)

/**
 * Foreground microphone service so voice memo recording continues cleanly
 * even when the screen locks or the user switches apps.
 */
class VoiceRecordingService : Service() {
    private var recorder: MediaRecorder? = null
    private var tickerJob: Job? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var startMillis: Long = 0L
    private var activeFilePath: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val path = intent.getStringExtra(EXTRA_OUTPUT_PATH)
                if (!path.isNullOrBlank()) startRecording(path)
            }
            ACTION_STOP -> stopRecordingAndFinish()
        }
        return START_NOT_STICKY
    }

    private fun startRecording(outputPath: String) {
        if (_state.value.isRecording) return
        ensureNotificationChannel()
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Creamini · 正在录音")
            .setContentText("录音进行中，切后台或锁屏不会中断")
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notification)
        }

        val outFile = File(outputPath).apply { parentFile?.mkdirs() }
        activeFilePath = outFile.absolutePath

        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        runCatching {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setAudioEncodingBitRate(96_000)
            mediaRecorder.setAudioSamplingRate(44_100)
            mediaRecorder.setOutputFile(outFile.absolutePath)
            mediaRecorder.prepare()
            mediaRecorder.start()
            recorder = mediaRecorder
            startMillis = System.currentTimeMillis()
            _state.value = VoiceRecordingState(isRecording = true, outputPath = outFile.absolutePath)
            startTicker()
        }.onFailure {
            runCatching { mediaRecorder.release() }
            stopSelf()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive && _state.value.isRecording) {
                val amp = runCatching { (recorder?.maxAmplitude ?: 0) / 32767f }.getOrDefault(0f)
                _state.value = _state.value.copy(
                    elapsedMs = System.currentTimeMillis() - startMillis,
                    amplitudeNormalized = amp.coerceIn(0f, 1f)
                )
                delay(120)
            }
        }
    }

    private fun stopRecordingAndFinish() {
        tickerJob?.cancel()
        val elapsed = (System.currentTimeMillis() - startMillis).coerceAtLeast(500L)
        val path = activeFilePath
        runCatching {
            recorder?.stop()
        }
        runCatching {
            recorder?.release()
        }
        recorder = null
        _state.value = VoiceRecordingState(
            isRecording = false,
            completedFilePath = path,
            completedDurationMs = elapsed
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (_state.value.isRecording) stopRecordingAndFinish()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Voice Recording · 语音录制", NotificationManager.IMPORTANCE_LOW)
        )
    }

    companion object {
        private const val CHANNEL_ID = "creamini_voice_recording"
        private const val NOTIF_ID = 4102
        const val ACTION_START = "com.creamini.voice.START"
        const val ACTION_STOP = "com.creamini.voice.STOP"
        const val EXTRA_OUTPUT_PATH = "output_path"

        private val _state = MutableStateFlow(VoiceRecordingState())
        val state: StateFlow<VoiceRecordingState> = _state.asStateFlow()

        fun clearCompleted() {
            _state.value = _state.value.copy(completedFilePath = null, completedDurationMs = 0L)
        }

        fun start(context: Context, outputPath: String) {
            val intent = Intent(context, VoiceRecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_OUTPUT_PATH, outputPath)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, VoiceRecordingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
