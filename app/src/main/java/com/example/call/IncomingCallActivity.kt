package com.example.call

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.R
import com.example.ui.components.AirHubVerifiedBadge
import com.example.ui.components.AirHubWorkspaceEmblem
import com.example.ui.components.TelegramDoodleBackdrop
import com.example.ui.theme.AirHubLiteTheme
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.RoseDecline
import com.example.ui.theme.SquircleCyan
import com.example.ui.theme.SquircleEmerald
import com.example.ui.theme.SquircleTeal

class IncomingCallActivity : ComponentActivity() {

    private var initialPayload: IncomingCallPayload? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWakeFlags()

        initialPayload = extractPayloadFromIntent(intent)

        setContent {
            AirHubLiteTheme {
                val activeCall by CallAlertAudioController.activeCall.collectAsStateWithLifecycle()
                val displayed = activeCall ?: initialPayload

                LaunchedEffect(activeCall) {
                    if (activeCall == null && initialPayload != null) {
                        finishAndRemoveTask()
                    }
                }

                if (displayed != null) {
                    IncomingCallScreen(
                        payload = displayed,
                        onAnswer = { answerCall(displayed.targetUrl) },
                        onDecline = { declineCall() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        initialPayload = extractPayloadFromIntent(intent)
    }

    private fun configureLockScreenWakeFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun extractPayloadFromIntent(intent: Intent?): IncomingCallPayload? {
        if (intent == null) return null
        val callerName = intent.getStringExtra(EXTRA_CALLER_NAME).orEmpty().ifBlank { "AirHub Contact" }
        val callId = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
        val isVideo = intent.getBooleanExtra(EXTRA_IS_VIDEO, false)
        val targetUrl = intent.getStringExtra(EXTRA_TARGET_URL)
            ?: getString(R.string.airhub_web_origin)
        val expiresAtMs = intent.getLongExtra(EXTRA_EXPIRES_AT_MS, System.currentTimeMillis() + 30_000L)
        return IncomingCallPayload(
            callId = callId,
            callerName = callerName,
            isVideo = isVideo,
            targetUrl = targetUrl,
            expiresAtMs = expiresAtMs,
        )
    }

    private fun answerCall(targetUrl: String) {
        CallAlertAudioController.stopRinging(this)
        val launchMain = {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(CallActionReceiver.EXTRA_TARGET_URL, targetUrl)
                putExtra(CallActionReceiver.EXTRA_LAUNCH_TWA_IMMEDIATELY, true)
            }
            startActivity(intent)
            finishAndRemoveTask()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val km = getSystemService(KeyguardManager::class.java)
            if (km != null && km.isKeyguardLocked) {
                km.requestDismissKeyguard(
                    this,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() = launchMain()
                        override fun onDismissCancelled() = launchMain()
                        override fun onDismissError() = launchMain()
                    },
                )
                return
            }
        }
        launchMain()
    }

    private fun declineCall() {
        CallAlertAudioController.stopRinging(this)
        finishAndRemoveTask()
    }

    companion object {
        const val EXTRA_CALL_ID = "extra_call_id"
        const val EXTRA_CALLER_NAME = "extra_caller_name"
        const val EXTRA_IS_VIDEO = "extra_is_video"
        const val EXTRA_TARGET_URL = "extra_target_url"
        const val EXTRA_EXPIRES_AT_MS = "extra_expires_at_ms"
    }
}

/**
 * Exact native clone of `CallOverlay.tsx` incoming ringing stage from airhub-ai-studio:
 * - `.airhub-call-stage[data-call-bg="telegram-pattern"]` backdrop
 * - Top floating pill with AirHub emblem + "Incoming Encrypted Video/Voice Call"
 * - Rounded-[36dp] squircle avatar with animated emerald pulse ring
 * - Wide rounded-full Decline (rose) & Accept (emerald) pill buttons
 */
@Composable
private fun IncomingCallScreen(
    payload: IncomingCallPayload,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val transition = rememberInfiniteTransition(label = "airhubCallPulse")
    val pulseScale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(1750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseScale",
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseAlpha",
    )

    TelegramDoodleBackdrop(isCallStage = true) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.98f, animationSpec = tween(220)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top floating status pill matching CallOverlay.tsx
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AirHubWorkspaceEmblem(size = 20.dp, floating = false)
                        Text(
                            text = stringResource(
                                if (payload.isVideo) R.string.incoming_encrypted_video_call
                                else R.string.incoming_encrypted_voice_call,
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White,
                        )
                    }
                }

                // Center Squircle Avatar & Caller Identity matching CallOverlay.tsx
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.widthIn(max = 360.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        // Animated .pulse-ring squircle
                        Box(
                            modifier = Modifier
                                .size(152.dp)
                                .scale(pulseScale)
                                .alpha(pulseAlpha)
                                .border(2.dp, EmeraldPrimary, RoundedCornerShape(42.dp)),
                        )
                        // Static outer glass ring (-inset-2.5 rounded-[40px])
                        Box(
                            modifier = Modifier
                                .size(164.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(40.dp)),
                        )
                        // Rounded-[36dp] Squircle Avatar
                        Box(
                            modifier = Modifier
                                .size(144.dp)
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = listOf(SquircleEmerald, SquircleTeal, SquircleCyan),
                                    ),
                                    shape = RoundedCornerShape(36.dp),
                                )
                                .border(2.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(36.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val initial = payload.callerName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontSize = 48.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = payload.callerName,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = PlusJakartaSansFamily,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        AirHubVerifiedBadge(color = EmeraldOnline, size = 20.dp)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = EmeraldOnline,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Zero-trust P2P verification",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = EmeraldPrimary.copy(alpha = 0.16f),
                        modifier = Modifier.border(
                            1.dp,
                            EmeraldPrimary.copy(alpha = 0.35f),
                            RoundedCornerShape(50),
                        ),
                    ) {
                        Text(
                            text = "RINGING · AIRHUB",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                letterSpacing = 1.sp,
                            ),
                            color = EmeraldOnline,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                // Bottom wide pill action buttons matching CallOverlay.tsx grid-cols-2
                Row(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onDecline,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoseDecline.copy(alpha = 0.92f),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("decline_call_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.call_decline_label),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }

                    Button(
                        onClick = onAnswer,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SquircleEmerald,
                            contentColor = ObsidianBg,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("answer_call_button"),
                    ) {
                        Icon(
                            imageVector = if (payload.isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.call_answer_label),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }
        }
    }
}
