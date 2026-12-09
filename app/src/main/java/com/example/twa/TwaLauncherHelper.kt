package com.example.twa

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsCallback
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsServiceConnection
import androidx.browser.trusted.TrustedWebActivityDisplayMode
import androidx.browser.trusted.TrustedWebActivityIntentBuilder
import com.example.R
import com.example.call.CallActionReceiver

class TwaLauncherHelper(private val context: Context) {

    private var activeConnection: CustomTabsServiceConnection? = null
    private var isBound = false

    fun launch(rawUrl: String? = null) {
        val origin = context.getString(R.string.airhub_web_origin).trimEnd('/')
        val safeUrl = sanitizeAirHubUrl(rawUrl, origin)
        val uri = Uri.parse(safeUrl)

        val providerPackage = CustomTabsClient.getPackageName(
            context,
            PREFERRED_BROWSERS,
            false,
        ) ?: CustomTabsClient.getPackageName(context, null)

        if (providerPackage.isNullOrBlank()) {
            launchExternalBrowserFallback(uri)
            return
        }

        unbindIfNeeded()

        val connection = object : CustomTabsServiceConnection() {
            override fun onCustomTabsServiceConnected(name: ComponentName, client: CustomTabsClient) {
                try {
                    client.warmup(0L)
                    val session = client.newSession(CustomTabsCallback())
                    if (session == null) {
                        launchCustomTabsFallback(uri, providerPackage)
                        return
                    }
                    val colorParams = CustomTabColorSchemeParams.Builder()
                        .setToolbarColor(COLOR_OBSIDIAN)
                        .setNavigationBarColor(COLOR_OBSIDIAN)
                        .setNavigationBarDividerColor(COLOR_OBSIDIAN)
                        .build()

                    val twaIntent = TrustedWebActivityIntentBuilder(uri)
                        .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                        .setDefaultColorSchemeParams(colorParams)
                        .setDisplayMode(TrustedWebActivityDisplayMode.DefaultMode())
                        .build(session)

                    twaIntent.launchTrustedWebActivity(context)
                } catch (e: Exception) {
                    Log.w(TAG, "TWA launch failed, falling back to Custom Tabs: ${e.message}")
                    launchCustomTabsFallback(uri, providerPackage)
                }
            }

            override fun onServiceDisconnected(name: ComponentName) {
                isBound = false
            }
        }

        val bound = try {
            CustomTabsClient.bindCustomTabsService(context, providerPackage, connection)
        } catch (e: Exception) {
            Log.w(TAG, "CustomTabs bind failed: ${e.message}")
            false
        }

        if (bound) {
            activeConnection = connection
            isBound = true
        } else {
            launchCustomTabsFallback(uri, providerPackage)
        }
    }

    fun unbindIfNeeded() {
        val conn = activeConnection
        if (isBound && conn != null) {
            try {
                context.unbindService(conn)
            } catch (_: Exception) {
            }
        }
        activeConnection = null
        isBound = false
    }

    private fun launchCustomTabsFallback(uri: Uri, providerPackage: String?) {
        try {
            val colorParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(COLOR_OBSIDIAN)
                .setNavigationBarColor(COLOR_OBSIDIAN)
                .build()

            val customTabsIntent = CustomTabsIntent.Builder()
                .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                .setDefaultColorSchemeParams(colorParams)
                .setShowTitle(true)
                .build()

            if (!providerPackage.isNullOrBlank()) {
                customTabsIntent.intent.setPackage(providerPackage)
            }
            customTabsIntent.launchUrl(context, uri)
        } catch (e: Exception) {
            Log.w(TAG, "CustomTabs launch failed, opening external browser: ${e.message}")
            launchExternalBrowserFallback(uri)
        }
    }

    private fun launchExternalBrowserFallback(uri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "No browser available to open $uri: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "TwaLauncher"
        private const val COLOR_OBSIDIAN = 0xFF0B141A.toInt()
        private val PREFERRED_BROWSERS = listOf(
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.dev",
            "com.sec.android.app.sbrowser",
        )

        fun sanitizeAirHubUrl(rawUrl: String?, origin: String): String {
            val trimmed = rawUrl?.trim().orEmpty()
            if (trimmed.isBlank()) return origin
            val parsed = Uri.parse(trimmed)
            val originUri = Uri.parse(origin)
            return if (parsed.scheme == "https" && parsed.host == originUri.host) {
                trimmed
            } else if (trimmed.startsWith("/")) {
                "$origin$trimmed"
            } else {
                origin
            }
        }

        fun extractTargetUrl(intent: Intent?, origin: String): String? {
            if (intent == null) return null
            val extraUrl = intent.getStringExtra(CallActionReceiver.EXTRA_TARGET_URL)
            if (!extraUrl.isNullOrBlank()) {
                return sanitizeAirHubUrl(extraUrl, origin)
            }

            val dataUri = intent.data
            if (dataUri != null && dataUri.scheme == "https" && dataUri.host == Uri.parse(origin).host) {
                return dataUri.toString()
            }

            val extras = intent.extras ?: return null
            val fcmTargetUrl = extras.getString("targetUrl")
            if (!fcmTargetUrl.isNullOrBlank()) {
                return sanitizeAirHubUrl(fcmTargetUrl, origin)
            }
            val callId = extras.getString("callId")
            if (!callId.isNullOrBlank()) {
                return "$origin/?callId=${Uri.encode(callId)}"
            }
            val groupId = extras.getString("groupId")
            if (!groupId.isNullOrBlank()) {
                return "$origin/?group=${Uri.encode(groupId)}"
            }
            val chatId = extras.getString("chatId") ?: extras.getString("peerUid")
            if (!chatId.isNullOrBlank()) {
                return "$origin/?chatId=${Uri.encode(chatId)}"
            }
            return null
        }
    }
}
