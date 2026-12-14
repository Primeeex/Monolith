# Privacy Policy — Monolith

*Last updated: November 30, 2026*

**Monolith** (`me.preonic.monolith`) is a local-first Android study lock application. Your privacy is fundamental to how the app is built.

## 1. Data Collected & Stored Locally
Monolith stores the following information **strictly on your device** using Android Room and Jetpack DataStore:
- Study session records (duration, start/end timestamps, study intention, checklist task counts, and blocked notification counts)
- Unlocked Focus Badges, Focus XP, and streak statistics
- Whitelisted VIP phone numbers that you explicitly add for call bypass during study locks
- App preferences (theme colors, Battery Saver setting, reminder schedule, and lock strictness settings)

Monolith contains **no advertising SDKs, no third-party analytics, no crash trackers, and no developer-operated backend servers**. We do not collect, sell, or share your personal data.

## 2. Optional Spotify Integration
If you choose to connect your Spotify account inside **Shield & Calls → Spotify Focus Bridge**:
- Monolith authenticates directly with **Spotify** (`https://accounts.spotify.com` and `https://api.spotify.com`) using **OAuth 2.0 PKCE** with the public Spotify Developer Client ID you configure.
- Monolith requests only playback control and playlist-reading scopes (`user-read-playback-state`, `user-modify-playback-state`, `user-read-currently-playing`, `playlist-read-private`, `playlist-read-collaborative`, `user-read-private`).
- Your Spotify access and refresh tokens remain exclusively on your device in app-private storage, are excluded from Android cloud backups and device transfers, and are deleted immediately when you tap **Disconnect Spotify Account** or uninstall the app.
- Your use of Spotify is governed by [Spotify's Privacy Policy](https://www.spotify.com/legal/privacy-policy/).

## 3. Android Permissions Usage
- **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)**: Used solely to display your active study lock screen over distracting apps while a session is running.
- **Do Not Disturb Access (`ACCESS_NOTIFICATION_POLICY`)**: Silences distracting alerts during study sessions while allowing your chosen calls and music.
- **Notification Listener (`BIND_NOTIFICATION_LISTENER_SERVICE`)**: Dismisses distracting alerts during locks and reads currently playing media metadata for song controls. Notification content is never uploaded or persisted outside the active session summary.
- **Post Notifications (`POST_NOTIFICATIONS`)**: Displays the active lock timer notification, return-to-study alerts, and optional gentle study reminders.
- **Internet & Network State (`INTERNET`, `ACCESS_NETWORK_STATE`)**: Used solely for direct HTTPS requests to Spotify's API when you choose to connect Spotify.
- **Boot Completed (`RECEIVE_BOOT_COMPLETED`)**: Restores an active study lock or scheduled study reminders after a device reboot.

## 4. Data Deletion
You can disconnect Spotify or clear your Client ID at any time in **Shield & Calls → Spotify Focus Bridge**, remove whitelisted numbers in the **Call Bypass Whitelist Manager**, or clear all local app data via Android **Settings → Apps → Monolith → Storage → Clear Data** (or by uninstalling the app).

## 5. Contact
For privacy questions or requests, please open an issue or private security report on the [Monolith GitHub repository](https://github.com/Primeeex/Monolith).
