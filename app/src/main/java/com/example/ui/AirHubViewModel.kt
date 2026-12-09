package com.example.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.call.CallAlertAudioController
import com.example.call.IncomingCallActivity
import com.example.call.IncomingCallPayload
import com.example.data.AppPreferences
import com.example.data.PushTokenRepository
import com.example.push.AirHubMessagingService
import com.example.work.UnreadCatchUpScheduler
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TokenSyncState {
    data object Idle : TokenSyncState
    data object Syncing : TokenSyncState
    data class Synced(val tokenId: String) : TokenSyncState
    data class Error(val message: String) : TokenSyncState
}

data class AirHubUiState(
    val uid: String?,
    val email: String,
    val displayName: String,
    val deviceTokenId: String,
    val fcmTokenPreview: String,
    val tokenSyncState: TokenSyncState = TokenSyncState.Idle,
    val hasNotificationPermission: Boolean = true,
    val canUseFullScreenIntent: Boolean = true,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val hasCompletedSetup: Boolean = false,
    val autoLaunchTwa: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val messageAlertsEnabled: Boolean = true,
    val hourlyCatchUpEnabled: Boolean = true,
    val statusMessage: String? = null,
)

class AirHubViewModel(
    private val repository: PushTokenRepository,
    private val prefs: AppPreferences,
    private val uid: String?,
    email: String,
    displayName: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AirHubUiState(
            uid = uid,
            email = email,
            displayName = displayName,
            deviceTokenId = prefs.getOrCreateDeviceTokenId(),
            fcmTokenPreview = maskToken(prefs.getCachedFcmToken()),
            hasCompletedSetup = prefs.hasCompletedSetup(),
            autoLaunchTwa = prefs.isAutoLaunchTwaEnabled(),
            soundEnabled = prefs.isSoundEnabled(),
            vibrationEnabled = prefs.isVibrationEnabled(),
            messageAlertsEnabled = prefs.isMessageAlertsEnabled(),
            hourlyCatchUpEnabled = prefs.isHourlyCatchUpEnabled(),
        ),
    )
    val uiState: StateFlow<AirHubUiState> = _uiState.asStateFlow()

    fun refreshSystemAndSync(context: Context) {
        val appContext = context.applicationContext
        val systemNotificationsEnabled = NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val hasNotif = systemNotificationsEnabled && runtimeGranted

        val canFullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = appContext.getSystemService(NotificationManager::class.java)
            nm?.canUseFullScreenIntent() ?: true
        } else {
            true
        }

        val batteryUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = appContext.getSystemService(PowerManager::class.java)
            pm?.isIgnoringBatteryOptimizations(appContext.packageName) ?: false
        } else {
            true
        }

        _uiState.update {
            it.copy(
                hasNotificationPermission = hasNotif,
                canUseFullScreenIntent = canFullScreen,
                isIgnoringBatteryOptimizations = batteryUnrestricted,
            )
        }

        if (Firebase.auth.currentUser != null) {
            syncPushToken(appContext)
        }
    }

    fun hasAskedNotifications(): Boolean = prefs.hasAskedNotifications()

    fun markNotificationsAsked() {
        prefs.setHasAskedNotifications(true)
    }

    fun syncPushToken(context: Context) {
        if (Firebase.auth.currentUser == null) return
        val permState = AirHubMessagingService.resolveNotificationPermissionState(context.applicationContext)
        _uiState.update { it.copy(tokenSyncState = TokenSyncState.Syncing, statusMessage = null) }

        viewModelScope.launch {
            val result = repository.syncPushToken(permissionState = permState)
            result.fold(
                onSuccess = { tokenId ->
                    _uiState.update {
                        it.copy(
                            deviceTokenId = tokenId,
                            fcmTokenPreview = maskToken(prefs.getCachedFcmToken()),
                            tokenSyncState = TokenSyncState.Synced(tokenId),
                            statusMessage = null,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            tokenSyncState = TokenSyncState.Error(
                                error.localizedMessage ?: "Unable to sync FCM push token",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun completeSetup() {
        prefs.setHasCompletedSetup(true)
        _uiState.update { it.copy(hasCompletedSetup = true) }
    }

    fun setAutoLaunchTwa(enabled: Boolean) {
        prefs.setAutoLaunchTwaEnabled(enabled)
        _uiState.update { it.copy(autoLaunchTwa = enabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefs.setSoundEnabled(enabled)
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        prefs.setVibrationEnabled(enabled)
        _uiState.update { it.copy(vibrationEnabled = enabled) }
    }

    fun setMessageAlertsEnabled(enabled: Boolean) {
        prefs.setMessageAlertsEnabled(enabled)
        _uiState.update { it.copy(messageAlertsEnabled = enabled) }
    }

    fun setHourlyCatchUpEnabled(enabled: Boolean) {
        prefs.setHourlyCatchUpEnabled(enabled)
        _uiState.update { it.copy(hourlyCatchUpEnabled = enabled) }
    }

    fun testMessageChime(context: Context) {
        CallAlertAudioController.playMessageChime(context)
        _uiState.update { it.copy(statusMessage = "Playing AirHub Chime message tone") }
    }

    fun testIncomingCallAlert(context: Context) {
        val origin = context.getString(R.string.airhub_web_origin)
        val payload = IncomingCallPayload(
            callId = "preview_call",
            callerName = "AirHub Call Test",
            isVideo = true,
            targetUrl = origin,
            expiresAtMs = System.currentTimeMillis() + 30_000L,
        )
        CallAlertAudioController.startRinging(context, payload)
        val intent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(IncomingCallActivity.EXTRA_CALL_ID, payload.callId)
            putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, payload.callerName)
            putExtra(IncomingCallActivity.EXTRA_IS_VIDEO, payload.isVideo)
            putExtra(IncomingCallActivity.EXTRA_TARGET_URL, payload.targetUrl)
            putExtra(IncomingCallActivity.EXTRA_EXPIRES_AT_MS, payload.expiresAtMs)
        }
        context.startActivity(intent)
    }

    fun triggerCatchUpCheck(context: Context) {
        UnreadCatchUpScheduler.runCheckNow(context)
        _uiState.update {
            it.copy(statusMessage = "Catch-up check queued (runs when app is backgrounded).")
        }
    }

    private fun maskToken(token: String?): String {
        if (token.isNullOrBlank()) return "Ready"
        return if (token.length <= 16) token else "${token.take(8)}…${token.takeLast(6)}"
    }
}
