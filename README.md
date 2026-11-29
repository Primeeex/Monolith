# Monolith — Distraction-Free Android Study Lock

[![License: MIT](https://img.shields.io/badge/License-MIT-F0A830.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-38C69A.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20M3-6EA8FE.svg)](https://kotlinlang.org)
[![Changelog](https://img.shields.io/badge/Version-1.0.0-informational.svg)](CHANGELOG.md)

**Monolith** is an open-source, local-first Android application built with Kotlin and Jetpack Compose that locks away phone distractions during study sessions while keeping **song controls**, **permitted phone calls**, and **ambient focus soundscapes** accessible. Designed around an **Obsidian Sanctuary** dark theme and neuroscience-backed habit reinforcement, Monolith helps train your brain to look forward to deep study sessions.

---

## Download & Install (Android APK)

Want to use Monolith right away without compiling from source?

1. Open the **[Releases](../../releases)** page on GitHub and pick the **Latest** release.
2. Under **Assets**, download **`Monolith-latest.apk`** (or the latest versioned **`Monolith-vX.Y.Z.apk`**) onto your Android phone (Android 7.0 / API 24+).
3. Tap the downloaded APK and allow **Install unknown apps** if Android prompts you.
4. Open **Monolith**, go to the **Shield** tab, and grant **Display Over Other Apps**, **Do Not Disturb**, and **Notification Access** so the lock overlay and notification shield work at full strength.

*(SHA-256 checksums are published alongside every release in `SHA256SUMS.txt`.)*

---

## Core Features

### 1. Unbypassable Study Phone Lock
- **System Alert Window Overlay Lock (`StudyOverlayLockService`)**: Stays on top of other apps as the primary lock screen with live countdown, media playback controls, Call Mode minimization, and an optional emergency exit.
- **Zero-Escape Mode ("Remove Emergency End")**: Removes every early-exit button from both the in-app Vault and the overlay lock until the countdown reaches `00:00`, leaving only user-selected exceptions (music controls and/or phone calls).
- **Three Anti-Bypass Strictness Tiers**:
  - **Ironclad**: No early exit until the timer finishes.
  - **Friction Guard**: Requires solving 3 math challenges in a row plus a 5-second hold to unlock early.
  - **Partner PIN**: A friend sets a 4-digit SHA-256 hashed PIN required for early override.
- **Android Screen Pinning & Reboot Recovery**: Engages `startLockTask()` to block Home/Recents navigation and persists active locks in DataStore so `BootCompletedReceiver` restores the lock automatically if the device restarts.
- **OLED Desk Mode**: One-tap low-glare dimmed desk clock view while studying.

### 2. Notification Shield & Permitted Exceptions
- **Do Not Disturb Enforcement**: Silences distracting app alerts while preserving calls and music according to your chosen call policy (**All Calls**, **Starred & Repeat Callers**, or **Repeat Callers Only**).
- **Notification Blocker & Caught-While-Studying Digest (`StudyNotificationBlockerService`)**: Dismisses distracting notifications during locks and summarizes blocked apps once your session completes.
- **Permitted Song Controls**: Real-time `MediaSessionManager` / `AudioManager` controls (play/pause, next, previous, volume) for Spotify, YouTube Music, and other audio apps without leaving the lock screen.
- **VIP Quick-Call Contacts & Emergency Dialer**: One-tap calling for trusted contacts plus built-in 911/112 emergency buttons and an in-vault dialpad.

### 3. Background Ambient Noise Player & Dynamic Environments
- Built-in stereo real-time audio synthesizer (`FocusSoundEngine` via `AudioTrack`) running inside `StudyLockService` with **White Noise**, **Rain**, and **Forest** soundscapes.
- **Adaptive Ambient Themes & Animated Backdrops**: Selecting an ambient soundscape smoothly transitions the entire Material 3 color palette and renders matching animated Canvas patterns across the app, Lock Vault, and overlay lock—cobalt-azure with falling raindrops & ripples for **Rain**, deep pine emerald with swaying woodland ridges & glowing fireflies for **Forest**, and arctic ice-cyan with flowing harmonic sound waves for **White Noise**.
- Toggleable before locking or live inside the Vault with a dedicated volume slider.

### 4. Daily Study Target & Gentle Reminders
- **Daily Study Target**: Customizable daily focus goal (15m–12h) with a live progress bar on the Vault screen and a dashed target line on the 7-day Insights rhythm chart.
- **Gentle Study Reminders**: Play-policy-compliant scheduled reminders (`AlarmManager.setAndAllowWhileIdle` + `StudyReminderReceiver`) during your preferred study hours and active days that notify **only if you haven't started a session yet today**, with **Start Studying** and **Snooze 1h** actions.

### 5. Focus Momentum & Dopamine Conditioning Engine
- **Focus XP & 8 Scholar Ranks**: Earn XP for focused minutes, strictness commitment, checklist tasks (`+25 XP`), and streak multipliers (up to `2.0x`), climbing from **Initiate** to **Grand Monolith**.
- **Live Flow Momentum Stages**: Real-time progression inside the Lock Vault (**Ignition → Locked In → Deep Flow → Monolith State**) with live accruing XP readout.
- **Mystery Focus Spark (Variable Reward)**: Completing an unbroken session unlocks an interactive **Tap to Claim Focus Spark** card with confetti, celebratory haptics, a synthesized harmonic chime, and surprise bonus XP tiers (**Steady Spark**, **Bright Momentum**, **Golden Flow Spark**, **Mythic Focus Surge**).
- **Study Streak Flame & Mastery Relics**: Tracks current/best study streaks and 8 unlockable badges in the **Insights** tab.

---

## Tech Stack & Architecture

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, custom Canvas graphics, bundled Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`)
- **Architecture**: MVVM (`MonolithViewModel` + `StateFlow` / `collectAsStateWithLifecycle`) + Repository pattern
- **Local-First Persistence**:
  - **Room** (`MonolithDatabase`): Study session history & VIP quick-call contacts
  - **Jetpack DataStore Preferences** (`LockStateStore`): Active lock snapshot, preferences, daily target, reminder schedule, and bonus Focus XP
- **Android System Services**: `StudyLockService`, `StudyOverlayLockService`, `StudyNotificationBlockerService`, `StudyReminderScheduler`, `StudyReminderReceiver`, `BootCompletedReceiver`

---

## Building Locally

### Prerequisites
- **Android Studio** (Ladybug or newer)
- **JDK 21** (required for AGP 9.1 and Robolectric Android SDK 36 tests) and **Android SDK 36.1** (`minSdk = 24`, `targetSdk = 36`)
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

On first launch, open the **Shield** tab to grant **Display Over Other Apps**, **Do Not Disturb Access**, and **Notification Listener** permissions for full lock protection.

---

## Publishing GitHub Releases

This repository includes automated **Android CI** (`.github/workflows/android-ci.yml`) and **GitHub Releases** (`.github/workflows/release.yml`) workflows.

### Automatic Rolling Builds (`latest`)
Every push to `main` automatically runs unit tests, builds an installable APK, generates `SHA256SUMS.txt`, and publishes/updates the **`Monolith Latest`** release on the GitHub **Releases** page so anyone can download and install the app immediately.

### Optional: Configure Release Signing Secrets
For Play Store bundles (`.aab`) or custom upload-key signing, go to **Settings → Secrets and variables → Actions** and add:

| Secret Name | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded Android upload keystore (`.jks`) with key alias `upload` |
| `STORE_PASSWORD` | Password for the upload keystore |
| `KEY_PASSWORD` | Password for the `upload` key alias |

*(If these secrets are not configured, the release workflow automatically builds and publishes an installable APK signed with the repository debug key + `SHA256SUMS.txt` so downloads work immediately out of the box.)*

### Create a Versioned Release (`v*.*.*`)
```bash
git tag -a v1.0.0 -m "Release v1.0.0"
git push origin v1.0.0
```
You can also trigger a versioned release manually anytime from the **Actions → Release Android App → Run workflow** button.

---

## Permissions Overview

| Permission | Purpose |
| :--- | :--- |
| `SYSTEM_ALERT_WINDOW` | Displays the primary study lock overlay on top of other apps. |
| `ACCESS_NOTIFICATION_POLICY` | Enables Do Not Disturb during study locks while allowing selected calls & music. |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Dismisses distracting alerts during locks and reads live track info. |
| `POST_NOTIFICATIONS` | Shows active lock status, return alerts, and gentle study reminders (runtime permission on Android 13+). |
| `FOREGROUND_SERVICE` (`specialUse`, `mediaPlayback`) | Keeps the lock timer, overlay, and ambient soundscapes running reliably. |
| `RECEIVE_BOOT_COMPLETED` | Preserves active locks across reboots and restores scheduled study reminders. |
| `VIBRATE` | Tactile haptics for lock interactions and study reward celebrations. |

---

## Community & Governance

- [Changelog](CHANGELOG.md) — Version history and release highlights
- [Contributing Guide](CONTRIBUTING.md) — Local setup, style guidelines, and PR checklist
- [Code of Conduct](CODE_OF_CONDUCT.md) — Community standards
- [Security Policy](SECURITY.md) — Privacy model and vulnerability reporting

---

## License

Distributed under the **MIT License**. See [LICENSE](LICENSE) for details.
