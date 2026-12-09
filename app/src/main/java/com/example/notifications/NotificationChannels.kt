package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import com.example.R

object NotificationChannels {
    const val CHANNEL_INCOMING_CALLS = "incoming_calls_v2"
    const val CHANNEL_MESSAGES = "messages_v2"
    const val CHANNEL_UNREAD_SUMMARY = "unread_summary_v2"

    const val CALL_NOTIFICATION_ID = 4100
    const val MISSED_CALL_NOTIFICATION_ID = 4101
    const val UNREAD_SUMMARY_NOTIFICATION_ID = 4200

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val callRingtoneUri = Uri.parse(
            "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.airhub_call_ringtone}",
        )
        val ringAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val messageChimeUri = Uri.parse(
            "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.airhub_message_chime}",
        )
        val msgAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val callsChannel = NotificationChannel(
            CHANNEL_INCOMING_CALLS,
            context.getString(R.string.channel_incoming_calls_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_incoming_calls_desc)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 800L, 400L, 800L)
            setSound(callRingtoneUri, ringAudioAttrs)
            setBypassDnd(true)
        }

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            context.getString(R.string.channel_messages_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_messages_desc)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            enableVibration(true)
            setSound(messageChimeUri, msgAudioAttrs)
        }

        val summaryChannel = NotificationChannel(
            CHANNEL_UNREAD_SUMMARY,
            context.getString(R.string.channel_unread_summary_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_unread_summary_desc)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            setSound(messageChimeUri, msgAudioAttrs)
        }

        manager.createNotificationChannels(listOf(callsChannel, messagesChannel, summaryChannel))
    }
}
