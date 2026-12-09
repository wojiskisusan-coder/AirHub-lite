# If you are the first agent, read this after switching

## Summary of Completed Work (AirHub Lite Android Companion)
Updated, restyled, and packaged the lightweight native Kotlin + Jetpack Compose **AirHub Lite** (`com.relayline.airhub.lite`) TWA + native notification/call-wake app for `https://air-hub-chats.vercel.app`, with the freshly built APK saved in `apk/AirHub-Lite-debug.apk`.

### Features Implemented
1. **Cloned AirHub Styling, Typography & Telegram Backdrop:**
   - Bundled AirHub's exact web fonts locally in `app/src/main/res/font/`: `Plus Jakarta Sans`, `Manrope`, and `JetBrains Mono` (`ui/theme/Type.kt`).
   - Cloned `src/index.css` dark theme tokens (`#0B141A` canvas, `#111B21` card, `#202C33` secondary, `#222E35` hairline border, `#00A884`/`#25D366` emerald, `#EAB308` gold CTA) into `ui/theme/Color.kt`, `ui/theme/Theme.kt`, and `res/values/themes.xml`.
   - Extracted `src/assets/pattern.svg` into `res/drawable/ic_telegram_pattern.xml` and built `TelegramDoodleBackdrop` + animated `AirHubWorkspaceEmblem` + `AirHubVerifiedBadge` in `ui/components/AirHubVisuals.kt`.
2. **One-Time Setup Flow, Direct TWA Launch & Alert Settings Shortcut:**
   - First-time install (`hasCompletedSetup == false` in `AppPreferences.kt`) opens the animated **Welcome to AirHub** setup panel (`AirHubHomeScreen.kt`) cloning `BackgroundPermissionModal.tsx` and `SettingsDialog.tsx`, automatically prompts `POST_NOTIFICATIONS` on Android 13+, checks `NotificationManagerCompat.areNotificationsEnabled()`, and provides Manage/Settings fallbacks for Notifications, Full-Screen Call Alerts, and Unrestricted Battery.
   - Tapping **Continue to AirHub** marks setup complete; every subsequent launch opens `https://air-hub-chats.vercel.app` directly in Chrome TWA (`TwaLauncherHelper.kt`).
   - Added a launcher App Shortcut (**Alert Settings**, `res/xml/shortcuts.xml` + `MainActivity.ACTION_OPEN_ALERT_SETTINGS`) so users can reopen permissions anytime and tap **Open AirHub** to return straight to the web app.
3. **Exact Cloned Incoming Call Screen (`IncomingCallActivity.kt`):**
   - Cloned `CallOverlay.tsx` incoming ringing stage with the `telegram-pattern` backdrop, floating `"Incoming Encrypted Voice/Video Call"` pill, animated pulsing `36.dp` squircle caller emblem, and wide rounded-full **Decline** (rose) & **Accept** (emerald) buttons.
4. **Instant Message & Call Alerts (`AirHubMessagingService.kt`, `CallAlertAudioController.kt`):**
   - Uses bundled `Glass_Chime_Notification_Audio` (`res/raw/airhub_call_ringtone.mp3`) and `AirHub_Chime` (`res/raw/airhub_message_chime.mp3`) with high-priority wake locks, `FullScreenIntent` + `CallStyle`, zero-plaintext E2EE message alerts, and WorkManager hourly catch-up honoring user toggles.

## Pending / Next Steps
- **Vercel (`air-hub-chats.vercel.app`)**: Add this `debug.keystore` SHA-256 fingerprint (`6F:78:3F:49:AD:28:3D:77:AB:C1:1C:E6:1E:D5:1F:88:BF:A8:13:63:38:E7:2E:2E:84:D8:68:2D:9E:76:7E:8C`) to `public/.well-known/assetlinks.json` for `com.relayline.airhub.lite` so TWA launches bar-less.
- **Firebase Console (`gen-lang-client-0843911933`)**: Optional native Google Sign-In linking requires registering `com.relayline.airhub.lite` with SHA-1 `FB:97:79:9A:0B:B9:4D:B9:43:F7:07:AC:AB:9B:F5:C8:35:50:45:DF` and updating `app/google-services.json` (web sign-in inside TWA already works directly).
- **Vercel Readiness**: This repository is the native Android companion app (`AirHub Lite`), not the web repo; the web repo remains ready for Vercel (`air-hub-chats.vercel.app`).
