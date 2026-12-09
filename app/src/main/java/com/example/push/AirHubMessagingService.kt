package com.example.push

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.call.CallActionReceiver
import com.example.call.CallAlertAudioController
import com.example.call.IncomingCallActivity
import com.example.call.IncomingCallPayload
import com.example.data.AppPreferences
import com.example.data.PushTokenRepository
import com.example.notifications.NotificationChannels
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AirHubMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val prefs = AppPreferences(applicationContext)
        prefs.setCachedFcmToken(token)

        if (Firebase.auth.currentUser != null) {
            val permState = resolveNotificationPermissionState(applicationContext)
            serviceScope.launch {
                PushTokenRepository(applicationContext)
                    .syncPushToken(explicitFcmToken = token, permissionState = permState)
                    .onFailure { err ->
                        Log.w(TAG, "Failed to sync refreshed FCM token: ${err.message}")
                    }
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        NotificationChannels.ensureCreated(applicationContext)

        val data = message.data
        if (data.isEmpty()) return

        val type = data["type"].orEmpty()
        val kind = data["kind"].orEmpty()
        val eventType = data["eventType"].orEmpty()

        when {
            type == "incoming_call" || (kind == "call" && eventType == "call:ringing") -> {
                handleIncomingCall(data)
            }
            type == "call_ended" || eventType in CALL_END_EVENTS -> {
                CallAlertAudioController.stopRinging(applicationContext)
            }
            type == "missed_call" || eventType == "call:missed" -> {
                CallAlertAudioController.stopRinging(applicationContext)
                postMissedCallNotification(data)
            }
            type == "new_message" || kind == "message" || kind == "group-message" -> {
                postEncryptedMessageNotification(data)
            }
        }
    }

    private fun handleIncomingCall(data: Map<String, String>) {
        val callId = data["callId"].orEmpty()
        val expiresAtMs = data["expiresAtMs"]?.toLongOrNull() ?: (System.currentTimeMillis() + 30_000L)
        if (System.currentTimeMillis() > expiresAtMs) {
            postMissedCallNotification(data)
            return
        }

        val callerName = data["callerName"]?.takeIf { it.isNotBlank() }
            ?: data["title"]?.takeIf { it.isNotBlank() }
            ?: "AirHub Contact"
        val callMode = data["callType"]?.takeIf { it.isNotBlank() }
            ?: data["mode"].orEmpty()
        val isVideo = callMode.equals("video", ignoreCase = true)
        val targetUrl = resolveTargetUrl(data, defaultQuery = if (callId.isNotBlank()) "/?callId=${Uri.encode(callId)}" else "/?section=calls")
        val answerUrl = if (callId.isNotBlank() && !targetUrl.contains("action=")) {
            val separator = if (targetUrl.contains("?")) "&" else "?"
            "${targetUrl}${separator}action=answer"
        } else {
            targetUrl
        }

        val payload = IncomingCallPayload(
            callId = callId,
            callerName = callerName,
            isVideo = isVideo,
            targetUrl = answerUrl,
            expiresAtMs = expiresAtMs,
        )

        CallAlertAudioController.startRinging(applicationContext, payload)

        val fullScreenIntent = Intent(applicationContext, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(IncomingCallActivity.EXTRA_CALL_ID, callId)
            putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, callerName)
            putExtra(IncomingCallActivity.EXTRA_IS_VIDEO, isVideo)
            putExtra(IncomingCallActivity.EXTRA_TARGET_URL, answerUrl)
            putExtra(IncomingCallActivity.EXTRA_EXPIRES_AT_MS, expiresAtMs)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            applicationContext,
            REQ_FULL_SCREEN_CALL,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val answerIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(CallActionReceiver.EXTRA_TARGET_URL, answerUrl)
            putExtra(CallActionReceiver.EXTRA_LAUNCH_TWA_IMMEDIATELY, true)
            putExtra(EXTRA_STOP_RINGING, true)
        }
        val answerPendingIntent = PendingIntent.getActivity(
            applicationContext,
            REQ_ANSWER_CALL,
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val declineIntent = Intent(applicationContext, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_DECLINE_CALL
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            applicationContext,
            REQ_DECLINE_CALL,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val callerPerson = Person.Builder()
            .setName(callerName)
            .setImportant(true)
            .build()

        val subtitle = getString(if (isVideo) R.string.incoming_encrypted_video_call else R.string.incoming_encrypted_voice_call)
        val prefs = AppPreferences(applicationContext)
        val silentMode = !prefs.isSoundEnabled() && !prefs.isVibrationEnabled()

        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_INCOMING_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setColor(AIRHUB_EMERALD_ARGB)
            .setContentTitle(callerName)
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(silentMode)
            .setTimeoutAfter(35_000L)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    callerPerson,
                    declinePendingIntent,
                    answerPendingIntent,
                ),
            )
            .build()

        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NotificationChannels.CALL_NOTIFICATION_ID, notification)
    }

    private fun postMissedCallNotification(data: Map<String, String>) {
        val callerName = data["callerName"]?.takeIf { it.isNotBlank() } ?: "AirHub Contact"
        val isVideo = (data["callType"] ?: data["mode"]).equals("video", ignoreCase = true)
        val targetUrl = resolveTargetUrl(data, defaultQuery = "/?section=calls")

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(CallActionReceiver.EXTRA_TARGET_URL, targetUrl)
            putExtra(CallActionReceiver.EXTRA_LAUNCH_TWA_IMMEDIATELY, true)
        }
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            REQ_MISSED_CALL,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setColor(AIRHUB_EMERALD_ARGB)
            .setContentTitle(if (isVideo) "Missed video call" else "Missed voice call")
            .setContentText("From $callerName")
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NotificationChannels.MISSED_CALL_NOTIFICATION_ID, notification)
    }

    private fun postEncryptedMessageNotification(data: Map<String, String>) {
        val prefs = AppPreferences(applicationContext)
        if (!prefs.isMessageAlertsEnabled()) return

        val powerManager = getSystemService(PowerManager::class.java)
        val wakeLock = runCatching {
            powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AirHubLite::MsgWakeLock")?.apply {
                setReferenceCounted(false)
                acquire(5_000L)
            }
        }.getOrNull()

        try {
            val isGroup = data["kind"] == "group-message" || !data["groupId"].isNullOrBlank()
            val groupId = data["groupId"].orEmpty()
            val chatId = data["chatId"].orEmpty()
            val peerUid = data["peerUid"].orEmpty()

            val defaultRel = when {
                isGroup && groupId.isNotBlank() -> "/?group=${Uri.encode(groupId)}"
                peerUid.isNotBlank() -> "/?chatId=${Uri.encode(peerUid)}"
                chatId.isNotBlank() -> "/?chatId=${Uri.encode(chatId)}"
                else -> "/?section=chats"
            }
            val targetUrl = resolveTargetUrl(data, defaultQuery = defaultRel)

            val title = data["title"]?.takeIf { it.isNotBlank() }
                ?: data["callerName"]?.takeIf { it.isNotBlank() }
                ?: "AirHub"
            // Zero E2EE plaintext exposed in notifications
            val safeBody = if (isGroup) "New encrypted group message" else "New encrypted message"

            val sentAtMs = data["sentAtMs"]?.toLongOrNull() ?: System.currentTimeMillis()
            prefs.advanceLastNotifiedAtMs(sentAtMs)

            val notificationId = (data["eventId"] ?: chatId.ifBlank { groupId.ifBlank { "msg" } }).hashCode()

            val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(CallActionReceiver.EXTRA_TARGET_URL, targetUrl)
                putExtra(CallActionReceiver.EXTRA_LAUNCH_TWA_IMMEDIATELY, true)
            }
            val contentIntent = PendingIntent.getActivity(
                applicationContext,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val publicVersion = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_MESSAGES)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setColor(AIRHUB_EMERALD_ARGB)
                .setContentTitle("AirHub")
                .setContentText(safeBody)
                .build()

            val silentMode = !prefs.isSoundEnabled() && !prefs.isVibrationEnabled()
            val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_MESSAGES)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setColor(AIRHUB_EMERALD_ARGB)
                .setContentTitle(title)
                .setContentText(safeBody)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .setSilent(silentMode)
                .setAutoCancel(true)
                .setGroup(MESSAGE_GROUP_KEY)
                .setContentIntent(contentIntent)
                .build()

            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(notificationId, notification)
        } finally {
            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
        }
    }

    private fun resolveTargetUrl(data: Map<String, String>, defaultQuery: String): String {
        val origin = getString(R.string.airhub_web_origin).trimEnd('/')
        val candidate = data["targetUrl"]?.trim().orEmpty()
        if (candidate.startsWith(origin)) return candidate
        val relUrl = data["url"]?.trim().orEmpty()
        if (relUrl.startsWith("/")) return "$origin$relUrl"
        return "$origin$defaultQuery"
    }

    companion object {
        private const val TAG = "AirHubMessagingSvc"
        private const val AIRHUB_EMERALD_ARGB = 0xFF00A884.toInt()
        const val EXTRA_STOP_RINGING = "extra_stop_ringing"
        private const val MESSAGE_GROUP_KEY = "airhub_messages_group"
        private const val REQ_FULL_SCREEN_CALL = 2001
        private const val REQ_ANSWER_CALL = 2002
        private const val REQ_DECLINE_CALL = 2003
        private const val REQ_MISSED_CALL = 2004
        private val CALL_END_EVENTS = setOf("call:cancelled", "call:ended", "call:expired")

        fun resolveNotificationPermissionState(context: Context): String {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) "granted" else "denied"
            } else {
                "granted"
            }
        }
    }
}
