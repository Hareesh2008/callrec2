package com.callrec.utils

import android.content.Context
import android.os.Environment
import java.io.File

class PrefManager(context: Context) {

    private val prefs = context.getSharedPreferences("callrec_prefs", Context.MODE_PRIVATE)

    var isRecordingEnabled: Boolean
        get()      = prefs.getBoolean("recording_on", false)
        set(value) = prefs.edit().putBoolean("recording_on", value).apply()

    var wifiOnly: Boolean
        get()      = prefs.getBoolean("wifi_only", false)
        set(value) = prefs.edit().putBoolean("wifi_only", value).apply()

    val recordingDir: String
        get() = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "CallRecordings"
        ).absolutePath

    var totalRecorded: Int
        get()      = prefs.getInt("total_recorded", 0)
        set(value) = prefs.edit().putInt("total_recorded", value).apply()

    var totalUploaded: Int
        get()      = prefs.getInt("total_uploaded", 0)
        set(value) = prefs.edit().putInt("total_uploaded", value).apply()

    fun incrementRecorded() { totalRecorded++ }
    fun incrementUploaded() { totalUploaded++ }
}
