package com.example.work

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AirHubApplication
import com.example.MainActivity
import com.example.R
import com.example.call.CallActionReceiver
import com.example.data.AppPreferences
import com.example.data.PushTokenRepository
import com.example.notifications.NotificationChannels
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.concurrent.TimeUnit

class UnreadCatchUpWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        // Exit immediately if the app is currently in the foreground
        if (AirHubApplication.isAppInForeground) {
            return Result.success()
        }

        val prefs = AppPreferences(applicationContext)
        if (!prefs.isHourlyCatchUpEnabled()) {
            return Result.success()
        }

        val user = Firebase.auth.currentUser ?: return Result.success()
        if (user.uid.isBlank()) return Result.success()

        NotificationChannels.ensureCreated(applicationContext)

        val lastNotifiedAtMs = prefs.getLastNotifiedAtMs()
        val repo = PushTokenRepository(applicationContext)

        val summaryResult = repo.checkUnreadSince(lastNotifiedAtMs)
        val summary = summaryResult.getOrElse {
            return Result.retry()
        }

        if (summary.unreadCount > 0 && summary.latestMessageAtMs > lastNotifiedAtMs) {
            postGroupedSummaryNotification(
                unreadCount = summary.unreadCount,
                chatCount = summary.chatCount,
                targetUrl = summary.singleTargetUrl
                    ?: "${applicationContext.getString(R.string.airhub_web_origin)}/?section=chats",
            )
            prefs.advanceLastNotifiedAtMs(summary.latestMessageAtMs)
        }

        return Result.success()
    }

    private fun postGroupedSummaryNotification(
        unreadCount: Int,
        chatCount: Int,
        targetUrl: String,
    ) {
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(CallActionReceiver.EXTRA_TARGET_URL, targetUrl)
            putExtra(CallActionReceiver.EXTRA_LAUNCH_TWA_IMMEDIATELY, true)
        }
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            REQ_UNREAD_SUMMARY,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (unreadCount == 1) {
            "1 unread encrypted message"
        } else {
            "$unreadCount unread encrypted messages"
        }
        val body = if (chatCount <= 1) {
            "Tap to open your conversation in AirHub"
        } else {
            "Across $chatCount conversations in AirHub"
        }

        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_UNREAD_SUMMARY)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setColor(0xFF00A884.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setNumber(unreadCount)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setGroup(UNREAD_GROUP_KEY)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .build()

        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        nm?.notify(NotificationChannels.UNREAD_SUMMARY_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val REQ_UNREAD_SUMMARY = 4201
        private const val UNREAD_GROUP_KEY = "airhub_unread_catchup_group"
    }
}

object UnreadCatchUpScheduler {
    private const val UNIQUE_WORK_NAME = "airhub_hourly_unread_catchup"

    fun scheduleHourly(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<UnreadCatchUpWorker>(1L, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun runCheckNow(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<UnreadCatchUpWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }
}
