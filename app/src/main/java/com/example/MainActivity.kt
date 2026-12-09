package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.call.CallActionReceiver
import com.example.call.CallAlertAudioController
import com.example.data.AppPreferences
import com.example.data.PushTokenRepository
import com.example.push.AirHubMessagingService
import com.example.twa.TwaLauncherHelper
import com.example.ui.AirHubHomeScreen
import com.example.ui.AirHubViewModel
import com.example.ui.theme.AirHubLiteTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private lateinit var twaLauncher: TwaLauncherHelper
    private var pendingTargetUrl by mutableStateOf<String?>(null)
    private var launchImmediately by mutableStateOf(false)
    private var openAlertSettings by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        twaLauncher = TwaLauncherHelper(this)
        handleIncomingIntent(intent)

        setContent {
            AirHubLiteTheme {
                AirHubRootContent(
                    pendingTargetUrl = pendingTargetUrl,
                    launchImmediately = launchImmediately,
                    openAlertSettings = openAlertSettings,
                    onConsumeLaunch = {
                        pendingTargetUrl = null
                        launchImmediately = false
                    },
                    onLaunchTwa = { url ->
                        openAlertSettings = false
                        twaLauncher.launch(url)
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        twaLauncher.unbindIfNeeded()
        super.onDestroy()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(AirHubMessagingService.EXTRA_STOP_RINGING, false)) {
            CallAlertAudioController.stopRinging(this)
        }

        if (intent.action == ACTION_OPEN_ALERT_SETTINGS ||
            intent.getBooleanExtra(EXTRA_OPEN_ALERT_SETTINGS, false)
        ) {
            openAlertSettings = true
            launchImmediately = false
            pendingTargetUrl = null
            return
        }

        val origin = getString(R.string.airhub_web_origin)
        val extractedUrl = TwaLauncherHelper.extractTargetUrl(intent, origin)
        val shouldLaunchNow = intent.getBooleanExtra(CallActionReceiver.EXTRA_LAUNCH_TWA_IMMEDIATELY, false) ||
            (intent.action == Intent.ACTION_VIEW && extractedUrl != null)

        if (extractedUrl != null) {
            pendingTargetUrl = extractedUrl
            launchImmediately = shouldLaunchNow
        } else if (shouldLaunchNow) {
            pendingTargetUrl = origin
            launchImmediately = true
        }
    }

    companion object {
        const val ACTION_OPEN_ALERT_SETTINGS = "com.relayline.airhub.lite.ACTION_OPEN_ALERT_SETTINGS"
        const val EXTRA_OPEN_ALERT_SETTINGS = "extra_open_alert_settings"
    }
}

@Composable
private fun AirHubRootContent(
    pendingTargetUrl: String?,
    launchImmediately: Boolean,
    openAlertSettings: Boolean,
    onConsumeLaunch: () -> Unit,
    onLaunchTwa: (String?) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences(context) }
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var didInitialAutoLaunch by rememberSaveable { mutableStateOf(false) }

    // First-time launch opens the animated Welcome/Setup page ONCE.
    // Every subsequent launch opens AirHub directly in TWA unless Alert Settings or deep links override it.
    LaunchedEffect(pendingTargetUrl, launchImmediately, openAlertSettings) {
        if (launchImmediately && pendingTargetUrl != null) {
            didInitialAutoLaunch = true
            onLaunchTwa(pendingTargetUrl)
            onConsumeLaunch()
        } else if (!openAlertSettings &&
            !didInitialAutoLaunch &&
            prefs.hasCompletedSetup() &&
            prefs.isAutoLaunchTwaEnabled()
        ) {
            didInitialAutoLaunch = true
            onLaunchTwa(pendingTargetUrl)
            onConsumeLaunch()
        }
    }

    val user = currentUser
    val accountKey = user?.uid ?: "twa_web_session"
    key(accountKey) {
        val viewModel: AirHubViewModel = viewModel(
            key = accountKey,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    AirHubViewModel(
                        repository = PushTokenRepository(app),
                        prefs = AppPreferences(app),
                        uid = user?.uid,
                        email = user?.email.orEmpty(),
                        displayName = user?.displayName.orEmpty(),
                    )
                }
            },
        )
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val isAlertSettingsMode = openAlertSettings || uiState.hasCompletedSetup

        AirHubHomeScreen(
            viewModel = viewModel,
            isAlertSettingsMode = isAlertSettingsMode,
            onContinueToAirHub = {
                viewModel.completeSetup()
                didInitialAutoLaunch = true
                onLaunchTwa(null)
            },
        )
    }
}
