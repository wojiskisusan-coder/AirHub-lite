package com.example.data

import android.content.Context
import java.util.UUID

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOrCreateDeviceTokenId(): String {
        val existing = prefs.getString(KEY_DEVICE_TOKEN_ID, null)
        if (!existing.isNullOrBlank() && TOKEN_ID_REGEX.matches(existing)) {
            return existing
        }
        val created = "android_" + UUID.randomUUID().toString().replace("-", "").take(24)
        prefs.edit().putString(KEY_DEVICE_TOKEN_ID, created).apply()
        return created
    }

    fun getCachedFcmToken(): String? = prefs.getString(KEY_CACHED_FCM_TOKEN, null)

    fun setCachedFcmToken(token: String) {
        prefs.edit().putString(KEY_CACHED_FCM_TOKEN, token).apply()
    }

    fun getLastSyncedUid(): String? = prefs.getString(KEY_LAST_SYNCED_UID, null)

    fun setLastSyncedUid(uid: String?) {
        prefs.edit().putString(KEY_LAST_SYNCED_UID, uid).apply()
    }

    fun getLastNotifiedAtMs(): Long {
        val stored = prefs.getLong(KEY_LAST_NOTIFIED_AT_MS, 0L)
        if (stored <= 0L) {
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_LAST_NOTIFIED_AT_MS, now).apply()
            return now
        }
        return stored
    }

    fun advanceLastNotifiedAtMs(timestampMs: Long) {
        if (timestampMs <= 0L) return
        val current = prefs.getLong(KEY_LAST_NOTIFIED_AT_MS, 0L)
        if (timestampMs > current) {
            prefs.edit().putLong(KEY_LAST_NOTIFIED_AT_MS, timestampMs).apply()
        }
    }

    fun hasCompletedSetup(): Boolean = prefs.getBoolean(KEY_HAS_COMPLETED_SETUP, false)

    fun setHasCompletedSetup(completed: Boolean) {
        prefs.edit().putBoolean(KEY_HAS_COMPLETED_SETUP, completed).apply()
    }

    fun isAutoLaunchTwaEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_LAUNCH_TWA, true)

    fun setAutoLaunchTwaEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_LAUNCH_TWA, enabled).apply()
    }

    fun isSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    fun isVibrationEnabled(): Boolean = prefs.getBoolean(KEY_VIBRATION_ENABLED, true)

    fun setVibrationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, enabled).apply()
    }

    fun isMessageAlertsEnabled(): Boolean = prefs.getBoolean(KEY_MESSAGE_ALERTS_ENABLED, true)

    fun setMessageAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MESSAGE_ALERTS_ENABLED, enabled).apply()
    }

    fun isHourlyCatchUpEnabled(): Boolean = prefs.getBoolean(KEY_HOURLY_CATCHUP_ENABLED, true)

    fun setHourlyCatchUpEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HOURLY_CATCHUP_ENABLED, enabled).apply()
    }

    fun hasAskedNotifications(): Boolean = prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)

    fun setHasAskedNotifications(asked: Boolean) {
        prefs.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, asked).apply()
    }

    private companion object {
        const val PREFS_NAME = "airhub_lite_prefs"
        const val KEY_DEVICE_TOKEN_ID = "device_token_id"
        const val KEY_CACHED_FCM_TOKEN = "cached_fcm_token"
        const val KEY_LAST_SYNCED_UID = "last_synced_uid"
        const val KEY_LAST_NOTIFIED_AT_MS = "last_notified_at_ms"
        const val KEY_HAS_COMPLETED_SETUP = "has_completed_setup"
        const val KEY_AUTO_LAUNCH_TWA = "auto_launch_twa"
        const val KEY_SOUND_ENABLED = "alert_sound_enabled"
        const val KEY_VIBRATION_ENABLED = "alert_vibration_enabled"
        const val KEY_MESSAGE_ALERTS_ENABLED = "message_alerts_enabled"
        const val KEY_HOURLY_CATCHUP_ENABLED = "hourly_catchup_enabled"
        const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"
        val TOKEN_ID_REGEX = Regex("^[a-zA-Z0-9_-]{8,64}$")
    }
}
