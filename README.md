# Phone Helper (Android)

A lightweight, **100% offline** (no `INTERNET` permission) Android utility app built with Kotlin and Jetpack Compose (Material 3).

## Features
- **1-Click Notification Shield (+ Quick Settings Tile):** Filter non-VIP notifications in real time while keeping Calls, SMS, WhatsApp, and Messenger allowed. Add or remove any app in the VIP list anytime.
- **Heavy App Control Hub:** View your most active apps (last 24h) and jump directly to each app's Battery Restriction or Notification settings in 1 tap.
- **Safe Storage Finder (60+ Days):** Scans for files older than 60 days (>1 MB or `.apk` installers). Never auto-deletes — always asks with a clear warning dialog first.
- **Device Health & Reboot Reminder:** Live Free RAM, Storage %, Battery temperature, Uptime counter, and a "What's Remaining" checklist.

## Building the APK via GitHub Actions
1. Push this folder to a GitHub repository (`main` branch).
2. Open the **Actions** tab → **Build Android APK**.
3. Download **`PhoneHelper-debug-apk`** from the workflow run artifacts.
