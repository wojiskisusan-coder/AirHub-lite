package com.example.call

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.R

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_DECLINE_CALL -> {
                CallAlertAudioController.stopRinging(context)
            }
            ACTION_ANSWER_CALL -> {
                CallAlertAudioController.stopRinging(context)
                val targetUrl = intent.getStringExtra(EXTRA_TARGET_URL)
                    ?: context.getString(R.string.airhub_web_origin)
                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_TARGET_URL, targetUrl)
                    putExtra(EXTRA_LAUNCH_TWA_IMMEDIATELY, true)
                }
                context.startActivity(launchIntent)
            }
        }
    }

    companion object {
        const val ACTION_ANSWER_CALL = "com.relayline.airhub.lite.ACTION_ANSWER_CALL"
        const val ACTION_DECLINE_CALL = "com.relayline.airhub.lite.ACTION_DECLINE_CALL"
        const val EXTRA_TARGET_URL = "extra_target_url"
        const val EXTRA_LAUNCH_TWA_IMMEDIATELY = "extra_launch_twa_immediately"
    }
}
