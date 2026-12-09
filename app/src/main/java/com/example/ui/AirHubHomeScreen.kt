package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.RingVolume
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutCleanly
import com.example.ui.components.AirHubVerifiedBadge
import com.example.ui.components.AirHubWorkspaceEmblem
import com.example.ui.components.TelegramDoodleBackdrop
import com.example.ui.theme.AccentTealBg
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldAccentDeep
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.RoseDecline
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun AirHubHomeScreen(
    viewModel: AirHubViewModel,
    isAlertSettingsMode: Boolean,
    onContinueToAirHub: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var nativeAuthError by remember { mutableStateOf<String?>(null) }

    // Staggered entrance animations matching AirHub Framer Motion choreography
    var showHero by remember { mutableStateOf(false) }
    var showBackgroundPanel by remember { mutableStateOf(false) }
    var showSoundPanel by remember { mutableStateOf(false) }
    var manualNotificationTap by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.markNotificationsAsked()
        viewModel.refreshSystemAndSync(context)
        val wasManual = manualNotificationTap
        manualNotificationTap = false
        if (!granted && wasManual && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val activity = context.findActivity()
            val canPromptAgain = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS,
            )
            if (!canPromptAgain) {
                openAppNotificationSettings(context)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshSystemAndSync(context)
        showHero = true
        delay(90)
        showBackgroundPanel = true
        delay(90)
        showSoundPanel = true

        if (!isAlertSettingsMode &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !viewModel.uiState.value.hasNotificationPermission &&
            !viewModel.hasAskedNotifications()
        ) {
            delay(280)
            viewModel.markNotificationsAsked()
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemAndSync(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    TelegramDoodleBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar matching AirHub screenshot rail header
            Surface(
                color = SlateSurface.copy(alpha = 0.94f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = HairlineBorder),
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        AirHubWorkspaceEmblem(size = 34.dp, floating = false)
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "AirHub",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = TextPrimary,
                                )
                                AirHubVerifiedBadge(color = GoldAccent, size = 15.dp)
                            }
                            Text(
                                text = if (isAlertSettingsMode) "Alert Settings" else "First-Time Setup",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.uid != null) {
                            IconButton(
                                onClick = { signOutCleanly(context, credentialManager, scope) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("sign_out_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = stringResource(R.string.sign_out_button),
                                    tint = TextSecondary,
                                )
                            }
                        }

                        Button(
                            onClick = onContinueToAirHub,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = ObsidianBg,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("header_open_airhub_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.open_airhub_button),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 1. Cloned AirHub Workspace Welcome Card (matching screenshot center card + App.tsx)
                AnimatedVisibility(
                    visible = showHero,
                    enter = fadeIn(tween(280)) +
                        slideInVertically(
                            initialOffsetY = { 28 },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        ) +
                        scaleIn(initialScale = 0.96f, animationSpec = tween(280)),
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = SlateSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            AirHubWorkspaceEmblem(size = 78.dp, floating = true)

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (isAlertSettingsMode) R.string.alert_settings_title
                                        else R.string.welcome_setup_title,
                                    ),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = stringResource(
                                        if (isAlertSettingsMode) R.string.alert_settings_subtitle
                                        else R.string.welcome_setup_subtitle,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            // 2-column pill row cloned straight from screenshot Workspace card
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.testIncomingCallAlert(context) },
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = SlateCard,
                                        contentColor = TextPrimary,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("test_call_ring_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RingVolume,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(
                                        text = "Test Call",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }

                                Button(
                                    onClick = onContinueToAirHub,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldAccent,
                                        contentColor = Color(0xFF1C1917),
                                    ),
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .height(48.dp)
                                        .testTag("open_airhub_button"),
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (isAlertSettingsMode) R.string.open_airhub_button
                                            else R.string.continue_to_airhub_button,
                                        ),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }

                            // Gold-shield encrypted note matching screenshot bottom label
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = GoldAccentDeep,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Your personal messages & calls are end-to-end encrypted",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                // 2. Cloned BackgroundPermissionModal Card ("Run in Background & Wake Calls")
                AnimatedVisibility(
                    visible = showBackgroundPanel,
                    enter = fadeIn(tween(320)) +
                        slideInVertically(
                            initialOffsetY = { 34 },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        ),
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = SlateSurface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Run in Background & Wake Calls",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = TextPrimary,
                                )
                            }

                            Text(
                                text = "Enable these device permissions once so encrypted messages and incoming call ringtones pop up instantly—even when AirHub is minimized or your screen is locked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )

                            // Cloned bg-secondary/50 diagnostic container with uppercase badges
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SlateCardElevated.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ClonedPermissionRow(
                                        icon = Icons.Filled.NotificationsActive,
                                        title = "High-Priority Push Alerts",
                                        subtitle = if (state.hasNotificationPermission) {
                                            "Notifications enabled · tap Manage to inspect channels"
                                        } else {
                                            "Required to show instant call & message alerts"
                                        },
                                        granted = state.hasNotificationPermission,
                                        grantedBadge = "Allowed",
                                        pendingBadge = "Required",
                                        actionLabel = "Allow",
                                        manageLabel = "Manage",
                                        buttonTag = "request_notifications_button",
                                        onAction = {
                                            if (!state.hasNotificationPermission &&
                                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                            ) {
                                                manualNotificationTap = true
                                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                openAppNotificationSettings(context)
                                            }
                                        },
                                    )

                                    ClonedPermissionRow(
                                        icon = Icons.Filled.PhoneInTalk,
                                        title = "Full-Screen Lock Wake",
                                        subtitle = "Opens incoming call screen over lock screen",
                                        granted = state.canUseFullScreenIntent,
                                        grantedBadge = "Allowed",
                                        pendingBadge = "Enable",
                                        actionLabel = "Enable",
                                        manageLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) "Manage" else null,
                                        buttonTag = "request_fullscreen_intent_button",
                                        onAction = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                                val intent = Intent(
                                                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                                    Uri.parse("package:${context.packageName}"),
                                                )
                                                runCatching { context.startActivity(intent) }
                                            } else {
                                                openAppNotificationSettings(context)
                                            }
                                        },
                                    )

                                    ClonedPermissionRow(
                                        icon = Icons.Filled.BatteryChargingFull,
                                        title = "Battery: Unrestricted",
                                        subtitle = "Prevents Doze from delaying call ringtones",
                                        granted = state.isIgnoringBatteryOptimizations,
                                        grantedBadge = "Protected",
                                        pendingBadge = "Recommended",
                                        actionLabel = "Allow",
                                        manageLabel = "Settings",
                                        buttonTag = "request_battery_unrestricted_button",
                                        onAction = {
                                            val directIntent = if (!state.isIgnoringBatteryOptimizations) {
                                                Intent(
                                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                                    Uri.parse("package:${context.packageName}"),
                                                )
                                            } else {
                                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                            }
                                            val opened = runCatching { context.startActivity(directIntent) }.isSuccess
                                            if (!opened) {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                                                    )
                                                }
                                            }
                                        },
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Wifi,
                                                contentDescription = null,
                                                tint = EmeraldPrimary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = "Native Background Listener",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = TextPrimary,
                                            )
                                        }
                                        StatusBadge(text = "Active", granted = true)
                                    }
                                }
                            }

                            // Primary cloned BackgroundPermissionModal CTA button
                            Button(
                                onClick = {
                                    when {
                                        !state.hasNotificationPermission &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                                            manualNotificationTap = true
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        !state.hasNotificationPermission -> {
                                            openAppNotificationSettings(context)
                                        }
                                        !state.canUseFullScreenIntent &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                                            val intent = Intent(
                                                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                                Uri.parse("package:${context.packageName}"),
                                            )
                                            runCatching { context.startActivity(intent) }
                                        }
                                        !state.isIgnoringBatteryOptimizations -> {
                                            val directIntent = Intent(
                                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                                Uri.parse("package:${context.packageName}"),
                                            )
                                            val opened = runCatching { context.startActivity(directIntent) }.isSuccess
                                            if (!opened) {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                                                    )
                                                }
                                            }
                                        }
                                        else -> {
                                            openAppNotificationSettings(context)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = ObsidianBg,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("allow_background_alerts_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = when {
                                        !state.hasNotificationPermission -> "Allow Push Notifications"
                                        !state.canUseFullScreenIntent -> "Allow Full-Screen Call Wake"
                                        !state.isIgnoringBatteryOptimizations -> "Allow Unrestricted Battery Alerts"
                                        else -> "Manage Android Notification Settings"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }

                            // Android background guidance callout matching BackgroundPermissionModal.tsx
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = AccentTealBg.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Smartphone,
                                            contentDescription = null,
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Android: Keep Ringing After Closing Tabs",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary,
                                        )
                                    }
                                    Text(
                                        text = "All chat UI runs seamlessly inside AirHub in Chrome while high-priority native FCM alerts wake your screen and sound Glass Chime immediately. Long-press the app icon anytime to reopen Alert Settings.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Cloned SettingsDialog Panel ("Call & Message Alerts + Sync")
                AnimatedVisibility(
                    visible = showSoundPanel,
                    enter = fadeIn(tween(340)) +
                        slideInVertically(
                            initialOffsetY = { 40 },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        ),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = SlateSurface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Text(
                                        text = "Call & Message Alerts (AirHub Chime + Glass Chime)",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = PlusJakartaSansFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = TextPrimary,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.testMessageChime(context) },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, HairlineBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = SlateCardElevated.copy(alpha = 0.65f),
                                            contentColor = TextPrimary,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("test_message_chime_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.NotificationsActive,
                                            contentDescription = null,
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("AirHub Chime", maxLines = 1)
                                    }

                                    OutlinedButton(
                                        onClick = { viewModel.testIncomingCallAlert(context) },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, HairlineBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = SlateCardElevated.copy(alpha = 0.65f),
                                            contentColor = TextPrimary,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("test_glass_chime_call_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.RingVolume,
                                            contentDescription = null,
                                            tint = EmeraldOnline,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Glass Chime", maxLines = 1)
                                    }
                                }

                                SettingsToggleRow(
                                    icon = Icons.Filled.NotificationsActive,
                                    label = "Direct & group message push alerts",
                                    checked = state.messageAlertsEnabled,
                                    tag = "toggle_message_alerts",
                                    onCheckedChange = { viewModel.setMessageAlertsEnabled(it) },
                                )
                                SettingsToggleRow(
                                    icon = Icons.Filled.VolumeUp,
                                    label = "Ringtone & alert sound",
                                    checked = state.soundEnabled,
                                    tag = "toggle_sound",
                                    onCheckedChange = { viewModel.setSoundEnabled(it) },
                                )
                                SettingsToggleRow(
                                    icon = Icons.Filled.Vibration,
                                    label = "Call & message vibrations",
                                    checked = state.vibrationEnabled,
                                    tag = "toggle_vibration",
                                    onCheckedChange = { viewModel.setVibrationEnabled(it) },
                                )
                                SettingsToggleRow(
                                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                                    label = "Open AirHub directly after setup",
                                    checked = state.autoLaunchTwa,
                                    tag = "auto_launch_twa_switch",
                                    onCheckedChange = { viewModel.setAutoLaunchTwa(it) },
                                )

                                // Segmented Message Alert Cycle matching SettingsDialog.tsx
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SlateCardElevated.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Schedule,
                                                    contentDescription = null,
                                                    tint = EmeraldPrimary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = "Unread Catch-Up Cycle",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = TextPrimary,
                                                )
                                            }
                                            Text(
                                                text = "Test Cycle",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = EmeraldPrimary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { viewModel.triggerCatchUpCheck(context) }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                                    .testTag("run_catchup_now_button"),
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CycleOptionPill(
                                                label = "Off",
                                                selected = !state.hourlyCatchUpEnabled,
                                                modifier = Modifier.weight(1f),
                                                onClick = { viewModel.setHourlyCatchUpEnabled(false) },
                                            )
                                            CycleOptionPill(
                                                label = "Hourly",
                                                selected = state.hourlyCatchUpEnabled,
                                                modifier = Modifier.weight(1f),
                                                onClick = { viewModel.setHourlyCatchUpEnabled(true) },
                                            )
                                        }

                                        if (state.statusMessage != null) {
                                            Text(
                                                text = state.statusMessage.orEmpty(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EmeraldOnline,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Native FCM / Web Push Diagnostics box matching SettingsDialog.tsx
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = SlateSurface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Shield,
                                            contentDescription = null,
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "Native Wake Sync",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = PlusJakartaSansFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = TextPrimary,
                                        )
                                    }
                                    SyncBadge(state.tokenSyncState, isSignedIn = state.uid != null)
                                }

                                if (state.uid != null) {
                                    Text(
                                        text = "Token: ${state.deviceTokenId} · platform: android",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                        ),
                                        color = TextSecondary,
                                    )
                                    OutlinedButton(
                                        onClick = { viewModel.syncPushToken(context) },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, HairlineBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("sync_token_button"),
                                    ) {
                                        Text("Re-sync Native FCM Token")
                                    }
                                } else {
                                    Text(
                                        text = "Google sign-in works directly inside AirHub in Chrome. Optionally link native device sync here for standalone Firestore catch-up.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                    if (nativeAuthError != null) {
                                        Text(
                                            text = nativeAuthError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = RoseDecline,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            nativeAuthError = null
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = { viewModel.refreshSystemAndSync(context) },
                                                onAuthError = { msg -> nativeAuthError = msg },
                                                scope = scope,
                                            )
                                        },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, HairlineBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("optional_native_signin_button"),
                                    ) {
                                        Text("Link Native Google Sync (Optional)")
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ClonedPermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    grantedBadge: String,
    pendingBadge: String,
    actionLabel: String,
    manageLabel: String? = null,
    buttonTag: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) EmeraldPrimary else AmberAlert,
            modifier = Modifier.size(19.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                )
                StatusBadge(text = if (granted) grantedBadge else pendingBadge, granted = granted)
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = TextSecondary,
            )
        }
        if (granted) {
            if (manageLabel != null) {
                OutlinedButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, HairlineBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(buttonTag),
                ) {
                    Text(
                        text = manageLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "$title granted",
                    tint = EmeraldOnline,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = ObsidianBg,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(buttonTag),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

private fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        )
    }
    runCatching { context.startActivity(intent) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun StatusBadge(text: String, granted: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (granted) EmeraldPrimary.copy(alpha = 0.16f) else AmberAlert.copy(alpha = 0.16f),
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = if (granted) EmeraldOnline else AmberAlert,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = EmeraldPrimary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = TextPrimary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = EmeraldPrimary,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SlateCardElevated,
                uncheckedBorderColor = HairlineBorder,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun CycleOptionPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmeraldPrimary.copy(alpha = 0.16f) else ObsidianBg.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, if (selected) EmeraldPrimary else HairlineBorder),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) TextPrimary else TextSecondary,
            )
        }
    }
}

@Composable
private fun SyncBadge(syncState: TokenSyncState, isSignedIn: Boolean) {
    if (!isSignedIn) {
        StatusBadge(text = "Web Active", granted = true)
        return
    }
    when (syncState) {
        TokenSyncState.Syncing -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = EmeraldPrimary,
                )
                Text("Syncing", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
            }
        }
        is TokenSyncState.Synced -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(modifier = Modifier.size(8.dp).background(EmeraldOnline, CircleShape))
                Text("Synced", style = MaterialTheme.typography.labelSmall, color = EmeraldOnline)
            }
        }
        is TokenSyncState.Error -> {
            Text("Retry needed", style = MaterialTheme.typography.labelSmall, color = RoseDecline)
        }
        TokenSyncState.Idle -> {
            Text("Ready", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}
