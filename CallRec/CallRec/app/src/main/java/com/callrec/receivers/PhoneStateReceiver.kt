package com.callrec.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log
import com.callrec.services.CallRecordingService
import com.callrec.utils.PrefManager

class PhoneStateReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "PhoneStateReceiver"
        private var lastState = TelephonyManager.CALL_STATE_IDLE
        private var isIncoming = false
        private var savedNumber: String? = null
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (!PrefManager(context).isRecordingEnabled) return

        val action = intent.action ?: return

        // Capture outgoing number
        if (action == Intent.ACTION_NEW_OUTGOING_CALL) {
            savedNumber = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER)
            isIncoming = false
            return
        }

        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val number   = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        val state = when (stateStr) {
            TelephonyManager.EXTRA_STATE_RINGING -> TelephonyManager.CALL_STATE_RINGING
            TelephonyManager.EXTRA_STATE_OFFHOOK -> TelephonyManager.CALL_STATE_OFFHOOK
            else                                  -> TelephonyManager.CALL_STATE_IDLE
        }

        onCallStateChanged(context, state, number)
        lastState = state
    }

    private fun onCallStateChanged(context: Context, state: Int, number: String?) {
        when {
            // Incoming ringing
            lastState == TelephonyManager.CALL_STATE_IDLE &&
            state == TelephonyManager.CALL_STATE_RINGING -> {
                isIncoming  = true
                savedNumber = number
                Log.d(TAG, "Incoming call from: $savedNumber")
            }

            // Call answered / outgoing placed → START recording
            (lastState == TelephonyManager.CALL_STATE_RINGING ||
             lastState == TelephonyManager.CALL_STATE_IDLE) &&
            state == TelephonyManager.CALL_STATE_OFFHOOK -> {
                Log.d(TAG, "Call active — starting recording")
                context.startForegroundService(
                    Intent(context, CallRecordingService::class.java).apply {
                        action = CallRecordingService.ACTION_START
                        putExtra(CallRecordingService.EXTRA_NUMBER, savedNumber ?: "Unknown")
                        putExtra(CallRecordingService.EXTRA_INCOMING, isIncoming)
                    }
                )
            }

            // Call ended → STOP recording
            state == TelephonyManager.CALL_STATE_IDLE &&
            lastState != TelephonyManager.CALL_STATE_IDLE -> {
                Log.d(TAG, "Call ended — stopping recording")
                context.startService(
                    Intent(context, CallRecordingService::class.java).apply {
                        action = CallRecordingService.ACTION_STOP
                    }
                )
                isIncoming  = false
                savedNumber = null
            }
        }
    }
}
