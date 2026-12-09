package com.example.call

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.R
import com.example.data.AppPreferences
import com.example.notifications.NotificationChannels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IncomingCallPayload(
    val callId: String,
    val callerName: String,
    val isVideo: Boolean,
    val targetUrl: String,
    val expiresAtMs: Long,
)

object CallAlertAudioController {
    private const val TAG = "CallAlertAudio"
    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    private var chimePlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val _activeCall = MutableStateFlow<IncomingCallPayload?>(null)
    val activeCall: StateFlow<IncomingCallPayload?> = _activeCall.asStateFlow()

    fun startRinging(context: Context, payload: IncomingCallPayload) {
        val appContext = context.applicationContext
        val prefs = AppPreferences(appContext)
        val soundEnabled = prefs.isSoundEnabled()
        val vibrationEnabled = prefs.isVibrationEnabled()

        synchronized(lock) {
            stopMediaAndVibrationLocked()
            _activeCall.value = payload

            try {
                val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                if (powerManager != null) {
                    val wl = powerManager.newWakeLock(
                        PowerManager.PARTIAL_WAKE_LOCK,
                        "AirHubLite::IncomingCallWakeLock",
                    )
                    wl.setReferenceCounted(false)
                    wl.acquire(35_000L)
                    wakeLock = wl
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to acquire wake lock: ${e.message}")
            }

            if (soundEnabled) {
                try {
                    val player = MediaPlayer()
                    player.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    val afd = appContext.resources.openRawResourceFd(R.raw.airhub_call_ringtone)
                    if (afd != null) {
                        afd.use {
                            player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                        }
                    } else {
                        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                        if (fallbackUri != null) {
                            player.setDataSource(appContext, fallbackUri)
                        }
                    }
                    player.isLooping = true
                    player.prepare()
                    player.start()
                    mediaPlayer = player
                } catch (e: Exception) {
                    Log.w(TAG, "Unable to play AirHub call ringtone: ${e.message}")
                }
            }

            if (vibrationEnabled) {
                try {
                    val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                        vm?.defaultVibrator
                    } else {
                        @Suppress("DEPRECATION")
                        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    }
                    vibrator = vib
                    if (vib != null && vib.hasVibrator()) {
                        val pattern = longArrayOf(0L, 800L, 600L)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
                        } else {
                            @Suppress("DEPRECATION")
                            vib.vibrate(pattern, 0)
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Unable to start vibration: ${e.message}")
                }
            }
        }
    }

    fun playMessageChime(context: Context) {
        val appContext = context.applicationContext
        synchronized(lock) {
            try {
                chimePlayer?.release()
            } catch (_: Exception) {
            } finally {
                chimePlayer = null
            }

            try {
                val player = MediaPlayer()
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                appContext.resources.openRawResourceFd(R.raw.airhub_message_chime).use { afd ->
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
                player.setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    synchronized(lock) {
                        if (chimePlayer === mp) chimePlayer = null
                    }
                }
                player.prepare()
                player.start()
                chimePlayer = player
            } catch (e: Exception) {
                Log.w(TAG, "Unable to play AirHub message chime: ${e.message}")
            }
        }
    }

    fun stopRinging(context: Context) {
        val appContext = context.applicationContext
        synchronized(lock) {
            stopMediaAndVibrationLocked()
            _activeCall.value = null
        }
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(NotificationChannels.CALL_NOTIFICATION_ID)
    }

    private fun stopMediaAndVibrationLocked() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }

        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        } finally {
            vibrator = null
        }

        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
    }
}
