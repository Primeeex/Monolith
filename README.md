# Monolith — Distraction-Free Android Study Lock

[![License: MIT](https://img.shields.io/badge/License-MIT-F0A830.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-38C69A.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20M3-6EA8FE.svg)](https://kotlinlang.org)
[![Version](https://img.shields.io/badge/Version-2.1.0-informational.svg)](CHANGELOG.md)
[![GitHub](https://img.shields.io/badge/GitHub-Primeeex%2FMonolith-181717.svg?logo=github)](https://github.com/Primeeex/Monolith)

**Monolith** (`me.preonic.monolith`) is an open-source, local-first Android application built with Kotlin and Jetpack Compose that locks away phone distractions during study sessions while keeping **music controls (plus distraction-free Spotify integration)**, **whitelisted phone calls**, and **ambient focus soundscapes** accessible. Designed around an **Obsidian Sanctuary** dark theme and neuroscience-backed habit reinforcement, Monolith helps train your brain to look forward to deep study sessions.

---

## Download & Install (Android APK)

Want to use Monolith right away without compiling from source?

1. Open the **[Releases](https://github.com/Primeeex/Monolith/releases)** page on GitHub and pick the **Latest** release (`v2.1.0` or `Monolith Latest`).
2. Under **Assets**, download **`Monolith-latest.apk`** (or **`Monolith-v2.1.0.apk`**) onto your Android phone (Android 7.0 / API 24+).
3. Tap the downloaded APK and allow **Install unknown apps** if Android prompts you.
4. Open **Monolith**, go to the **Shield** tab, and grant **Display Over Other Apps** and **Do Not Disturb** (plus keep **Screen Pinning** enabled) so the lock overlay and notification shield work at full strength.

*(SHA-256 checksums and the APK signing certificate fingerprint are published alongside every release. If Android says "package conflicts with an existing package" when updating from an older build signed with a different key, uninstall that older copy once before installing the new APK so future updates install in-place.)*

---

## Core Features (v2.1.0)

### 1. Hardened Anti-Bypass Study Phone Lock
- **System Alert Window Overlay Lock (`StudyOverlayLockService`)**: Stays on top of other apps as the primary lock screen with live countdown, motivational study quotes, music controls, Call Mode protection, and optional emergency exit.
- **Anti-Bypass Watchdog**:
  - **15-Second Call Mode Grace Window & Active-Call Verification**: Uses zero-permission `AudioManager.mode` detection so exiting the dialer without placing a real call immediately re-seals the overlay and triggers a 30-second Call Mode cooldown.
  - **Monotonic Clock Guard**: Uses `SystemClock.elapsedRealtime()` so changing system date/time cannot shorten an active lock.
  - **Split-Screen Lockout & Self-Healing Overlay**: Prevents multi-window bypasses and re-asserts the overlay if backgrounded.
- **Zero-Escape Mode ("Remove Emergency End")**: Removes every early-exit button from both the in-app Vault and the overlay lock until `00:00`.
- **Three Anti-Bypass Strictness Tiers**:
  - **Ironclad**: No early exit until the timer finishes.
  - **Friction Guard**: Requires solving 3 escalating math challenges in a row (with persistent wrong-answer cooldown) plus a 5-second hold to unlock early.
  - **Partner PIN**: A friend sets a 4-digit SHA-256 hashed PIN required for early override.
- **Android Screen Pinning, Reboot Recovery & OLED Desk Mode**: Engages `startLockTask()`, restores locks automatically after reboot (`BootCompletedReceiver`), and includes a low-glare OLED Desk Clock mode.

### 2. Upgraded Music Player & Distraction-Free Spotify Focus Bridge
- **Full Transport Controls**: **Shuffle**, **Repeat (Off / All / Track)**, live seekable track scrubber with elapsed/total timestamps, **`-10s` / `+10s` quick seek**, Previous/Play-Pause/Next, and volume control in both the Lock Vault and Overlay Lock.
- **Spotify Account Connection (OAuth 2.0 PKCE — No Client Secret)**:
  - Enter your free Spotify Developer **Client ID** right inside **Shield → Spotify Focus Bridge** using the built-in **3-step tutorial**, one-tap Redirect URI copy (`monolith://spotify-callback`), and direct link to the Spotify Developer Dashboard.
  - **Monochrome Focus Jukebox**: Text-only playlists & search with zero colorful thumbnails or recommendation feeds.
  - **Anti-Distraction Focus Guard**: Auto-collapses after tapping a track/playlist, caps locked sessions to **3 intentional picks** with a **10-second settle cooldown**, and supports a **Pinned Playlists Only While Locked** mode that hides search completely during deep work.
  - *(Standard media controls work with Spotify, YouTube Music, and any Android audio player with zero setup; Spotify's Web API requires Spotify Premium for remote playback, shuffle, and repeat.)*

### 3. Notification Shield & Call Bypass Whitelist Manager
- **Hardened Do Not Disturb & Anti-Escape Shield**: Suppresses incoming sounds, heads-up pop-up banners, full-screen notification takeovers, status bar icons, and notification shade items, and continuously re-seals DND and the full-screen overlay if an escape or notification tap is attempted.
- **Dedicated Call Bypass Whitelist Screen**: Whitelist specific phone numbers (with quick-add, contact picker import, and per-contact pause/resume toggles) that can bypass the lock, plus always-open `911` / `112` emergency access.

### 4. Background Ambient Noise, Battery Saver & Custom Theme Studio
- **Built-in Ambient Soundscapes (`FocusSoundEngine`)**: Real-time stereo synthesized **White Noise**, **Rain**, and **Forest** audio with matching adaptive Material 3 color palettes and animated Canvas backdrops.
- **Battery Saver Mode**: Reduces ambient audio synthesis to low-power 11 kHz eco pulses, updates the study progress ring every 15 seconds, and switches backdrops to static low-power rendering for marathon sessions.
- **Custom Theme Studio**: Full in-app HSV color picker and palette studio in **Shield & Calls** to define custom primary/secondary/canvas colors beyond the environment presets.

### 5. Focus Momentum, Weekly Summary Chart & Room Focus Badges
- **Weekly Study Summary Bar Chart**: Reactive Room date-range bar graph in **Insights** visualizing daily focus hours against your customizable daily target with week-by-week navigation.
- **Unlockable Focus Badges & Scholar Ranks**: 8 Room-persisted Focus Badges, Focus XP, 8 Scholar Ranks, study streak flame & multipliers, live Vault Flow Momentum stages, motivational study quotes on lock start, interactive **Mystery Focus Sparks**, and a particle celebration burst on session completion.
- **Gentle Study Reminders**: Play-policy-compliant scheduled reminders during your preferred study hours that only notify if you haven't started studying yet today.

---

## Setting Up Spotify Inside Monolith (2 Minutes)

No developer build tools required — every user can configure Spotify directly inside the published app:

1. Open **Monolith → Shield → Spotify Focus Bridge** and expand **"How to get your free Spotify Client ID (2 min)"**.
2. Tap **Open Spotify Developer Dashboard** (`https://developer.spotify.com/dashboard`) and sign in with your Spotify account.
3. Click **Create app**, name it `Monolith`, check **Web API**, and paste Redirect URI:
   ```text
   monolith://spotify-callback
   ```
4. Save, open **Settings**, copy your 32-character **Client ID** (no Client Secret needed), paste it into Monolith, tap **Save Client ID**, and tap **Connect Spotify Account**.

---

## Tech Stack & Architecture

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, custom Canvas graphics, bundled Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`)
- **Architecture**: MVVM (`MonolithViewModel` + `StateFlow` / `collectAsStateWithLifecycle`) + Repository pattern
- **Networking**: OkHttp (`SpotifyAuthAndApiClient` using OAuth 2.0 PKCE + HTTPS Spotify Web API)
- **Local-First Persistence**:
  - **Room** (`MonolithDatabase`): Study session history, Focus Badges, and whitelisted VIP contacts
  - **Jetpack DataStore Preferences** (`LockStateStore`): Active lock snapshot, preferences, custom theme, Battery Saver, daily target, reminder schedule, and bonus Focus XP
- **Android System Services**: `StudyLockService`, `StudyOverlayLockService`, `StudyReminderScheduler`, `StudyReminderReceiver`, `BootCompletedReceiver`

---

## Building Locally

### Prerequisites
- **Android Studio** (Ladybug or newer)
- **JDK 21** and **Android SDK 36.1** (`minSdk = 24`, `targetSdk = 36`)
- **Gradle 9.3.1** (see `gradle/wrapper/gradle-wrapper.properties`)

### Build & Test Commands
```bash
# 1. Decode local debug keystore (first time only)
base64 --decode debug.keystore.base64 > debug.keystore

# 2. Build debug APK
gradle :app:assembleDebug

# 3. Run unit & Robolectric tests
gradle :app:testDebugUnitTest
```

*(Optional for self-hosted builds: you may also provide a default `SPOTIFY_CLIENT_ID` in `.env` — see `.env.example` — or leave it unset so users enter their own Client ID in Settings.)*

---

## Publishing Online (GitHub Releases & Google Play)

This repository includes automated **Android CI** (`.github/workflows/android-ci.yml`) and **GitHub Releases** (`.github/workflows/release.yml`) workflows.

### Automatic Rolling Builds (`latest`)
Every push to `main` automatically runs unit tests, builds an installable APK, generates `SHA256SUMS.txt`, and updates the **`Monolith Latest`** release on GitHub.

### Release Signing Secrets (Play Store `.aab` & Signed `.apk`)
For Google Play Store bundles (`.aab`) or production-signed APKs, go to **GitHub → Settings → Secrets and variables → Actions** and add:

| Secret Name | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded Android upload keystore (`.jks`) with key alias `upload` |
| `STORE_PASSWORD` | Password for the upload keystore |
| `KEY_PASSWORD` | Password for the `upload` key alias |

### Publish `v2.1.0` Release
```bash
git tag -a v2.1.0 -m "Release v2.1.0"
git push origin v2.1.0
```
You can also trigger a versioned release manually anytime from **[Actions → Release Android App](https://github.com/Primeeex/Monolith/actions/workflows/release.yml) → Run workflow**.

---

## Permissions Overview

| Permission | Purpose |
| :--- | :--- |
| `SYSTEM_ALERT_WINDOW` | Displays the primary study lock overlay on top of other apps. |
| `ACCESS_NOTIFICATION_POLICY` | Enables Do Not Disturb and suppresses pop-up/shade notifications during study locks while allowing selected calls & music. |
| `POST_NOTIFICATIONS` | Shows active lock status, return alerts, and gentle study reminders (runtime permission on Android 13+). |
| `FOREGROUND_SERVICE` (`specialUse`, `mediaPlayback`) | Keeps the lock timer, overlay, and ambient soundscapes running reliably. |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Used solely when the user connects their Spotify account to communicate with Spotify's HTTPS OAuth & Web API. |
| `RECEIVE_BOOT_COMPLETED` | Preserves active locks across reboots and restores scheduled study reminders. |
| `VIBRATE`, `WAKE_LOCK` | Tactile haptics and reliable active session keepalive. |

---

## Documentation & Policies

- [Privacy Policy](PRIVACY.md) — Data handling, permissions, and Spotify integration disclosures
- [Changelog](CHANGELOG.md) — Version history and release highlights
- [Security Policy](SECURITY.md) — Local-first security model and vulnerability reporting
- [Contributing Guide](CONTRIBUTING.md) — Local setup, style guidelines, and PR checklist
- [Code of Conduct](CODE_OF_CONDUCT.md) — Community standards

---

## License

Distributed under the **MIT License**. See [LICENSE](LICENSE) for details.
