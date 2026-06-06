package com.callrec.services

import android.app.*
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.callrec.R
import com.callrec.ui.MainActivity
import com.callrec.utils.PrefManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class CallRecordingService : Service() {

    companion object {
        const val ACTION_START   = "ACTION_START"
        const val ACTION_STOP    = "ACTION_STOP"
        const val EXTRA_NUMBER   = "extra_number"
        const val EXTRA_INCOMING = "extra_incoming"

        private const val TAG           = "CallRecordingService"
        private const val NOTIF_ID      = 1001
        private const val CHANNEL_ID    = "rec_channel"
    }

    private var recorder: MediaRecorder? = null
    private var outputFile: File?        = null
    private var recording = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val number   = intent.getStringExtra(EXTRA_NUMBER) ?: "Unknown"
                val incoming = intent.getBooleanExtra(EXTRA_INCOMING, false)
                startRecording(number, incoming)
            }
            ACTION_STOP -> stopRecording()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopRecording()
        super.onDestroy()
    }

    // ── Recording ────────────────────────────────────────────────────────────

    private fun startRecording(number: String, incoming: Boolean) {
        if (recording) return

        val prefs     = PrefManager(this)
        val dir       = File(prefs.recordingDir).also { it.mkdirs() }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val direction = if (incoming) "IN" else "OUT"
        val safeNum   = number.replace("[^0-9+]".toRegex(), "")
        outputFile    = File(dir, "CALL_${direction}_${safeNum}_$timestamp.m4a")

        try {
            recorder = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                MediaRecorder(this)
            else
                @Suppress("DEPRECATION") MediaRecorder()
            ).apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128_000)
                setOutputFile(outputFile!!.absolutePath)
                prepare()
                start()
            }
            recording = true
            prefs.incrementRecorded()
            Log.d(TAG, "Recording started → ${outputFile!!.name}")
            startForeground(NOTIF_ID, buildNotif("● Recording call…"))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start: ${e.message}", e)
            releaseRecorder()
        }
    }

    private fun stopRecording() {
        if (!recording) return
        try {
            recorder?.stop()
            recorder?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Stop error: ${e.message}")
        } finally {
            releaseRecorder()
        }

        outputFile?.let { file ->
            if (file.exists() && file.length() > 0) {
                Log.d(TAG, "Saved: ${file.name} (${file.length() / 1024} KB)")
                DriveUploadService.enqueue(this, file.absolutePath)
            } else {
                file.delete()
            }
        }
        outputFile = null
        stopForeground(true)
        stopSelf()
    }

    private fun releaseRecorder() {
        recorder?.release()
        recorder  = null
        recording = false
    }

    // ── Notification ─────────────────────────────────────────────────────────

    private fun buildNotif(text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Call Recorder")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setOngoing(true)
            .build()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID, "Call Recording", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Active while a call is being recorded" }
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }
}
