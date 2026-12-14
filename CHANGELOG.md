# Changelog

All notable changes to **Monolith** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [2.1.0] - 2026-11-30

### Fixed
- **All Spotify Playlists Loaded**: Updated `SpotifyAuthAndApiClient.fetchUserPlaylists()` to paginate across Spotify's `/v1/me/playlists` pages (`limit=50`, following validated `https://api.spotify.com/v1/...` `next` links up to 1,000 playlists) and removed the hardcoded 5–6 playlist UI caps in both **Shield & Calls → Spotify Focus Bridge** and the **Focus Jukebox** drawer, adding scrollable virtualized lists and instant local playlist filtering.
- **Spotify Track Count Display (`0 tracks` Bug)**: Added compatibility for Spotify's 2026 Web API playlist schema (`items.total`) alongside legacy `tracks.total` in both library loading and Spotify search results, and formatted omitted counts cleanly instead of displaying `0 tracks`.
- **In-Place APK Update Conflicts**: Incremented `versionCode` to `3` (`versionName = "2.1.0"`) and hardened `.github/workflows/release.yml` so release builds never silently generate a random ephemeral keystore, normalizing Base64 decoding and publishing the signing certificate's SHA-256 fingerprint in release notes.

## [2.0.0] - 2026-11-30

### Added
- **In-App Spotify Client ID Settings & 2-Minute Setup Guide**: Configure your free Spotify Developer Client ID right inside **Shield & Calls → Spotify Focus Bridge** with a collapsible 3-step setup tutorial, 1-tap Redirect URI copy (`monolith://spotify-callback`), and direct link to the Spotify Developer Dashboard — no client secret or rebuild required.
- **Upgraded Distraction-Free Music Player & Spotify Account Integration**: Full transport controls including **Shuffle**, **Repeat (Off / All / Track)**, **`-10s` / `+10s` Quick Seek**, and a live seekable track scrubber with timestamps across both the Lock Vault and Overlay Lock screens.
- **Spotify OAuth 2.0 PKCE Focus Jukebox**: Connect your Spotify account to browse pinned study playlists or search and play tracks directly inside Monolith with a calm monochrome, text-only UI, 3-pick per-session focus budget, 10-second settle cooldown, auto-collapse on play, and an optional **Pinned Playlists Only While Locked** mode.
- **Hardened Anti-Bypass Security**: Enforced a 15-second Call Mode grace window with zero-permission active-call audio detection (`AudioManager.mode`), 30-second anti-spam Call Mode cooldown, in-overlay guarded dialer, monotonic `elapsedRealtime` timer immune to system clock tampering, split-screen lockout, overlay self-healing, and persistent Friction Guard wrong-answer cooldowns.
- **Call Bypass Whitelist Management, Battery Saver, Room Focus Badges, Weekly Study Summary Bar Chart, Custom Theme Studio, Motivational Study Quotes & Celebration Particles**.
- **Release & Publishing Readiness**: Added `PRIVACY.md`, excluded Spotify OAuth session tokens from Android Auto Backup and device transfer (`backup_rules.xml`, `data_extraction_rules.xml`), added Room/OkHttp ProGuard/R8 rules (`proguard-rules.pro`), updated GitHub Release workflow defaults to `v2.0.0`, and expanded unit/Robolectric release tests.

## [1.0.0] - 2026-11-29

### Added
- **Unbypassable Study Vault & Anti-Bypass Tiers**: Lock your phone for focused study blocks with **Ironclad**, **Friction Guard** (3 math challenges + 5-second hold), **Partner PIN** (SHA-256 hashed), Android Screen Pinning, and reboot recovery via `BootCompletedReceiver`.
- **Zero-Escape Mode ("Remove Emergency End")**: Removes all emergency override buttons until the session countdown reaches `00:00`, while respecting user-chosen exceptions for music controls and phone calls.
- **System Alert Window Overlay Lock (`StudyOverlayLockService`)**: Persistent overlay lock screen that stays on top of other apps with live countdown, media controls, Call Mode minimization, and optional emergency exit.
- **Notification Shield & Caught-While-Studying Digest**: Do Not Disturb enforcement and `StudyNotificationBlockerService` that silences distracting notifications during locks and summarizes blocked apps afterward.
- **Permitted Music Controls & VIP Calling**: Live `MediaSessionManager`/`AudioManager` controls for external music players plus VIP quick-call contacts, built-in 911/112 emergency buttons, and an in-vault dialpad.
- **Background Ambient Noise Player (`FocusSoundEngine`)**: Real-time stereo synthesized **White Noise**, **Rain**, and **Forest** focus soundscapes that keep playing during lock sessions with live volume control.
- **Daily Study Target & 7-Day Insights**: Customizable daily focus goal with a live progress bar on the Vault screen and a dashed daily target line on the 7-day Insights rhythm chart.
- **Gentle Study Reminders**: Play-compliant scheduled reminders during preferred study hours and active days that only notify if no study session has been started yet that day, with quick **Start Studying** and **Snooze 1h** actions.
- **Focus Momentum & Dopamine Conditioning Engine**: Focus XP, 8 **Scholar Ranks**, daily streak flame & XP multipliers, live Vault **Flow Momentum Stages**, `+25 XP` task micro-wins, 8 unlockable **Mastery Relics**, celebratory confetti, haptics, harmonic chimes, and interactive **Mystery Focus Sparks**.
- **Open-Source Release Automation**: MIT License, GitHub Actions CI & Release workflows, issue/PR templates, and contributor documentation.

[Unreleased]: https://github.com/Primeeex/Monolith/compare/v2.1.0...HEAD
[2.1.0]: https://github.com/Primeeex/Monolith/releases/tag/v2.1.0
[2.0.0]: https://github.com/Primeeex/Monolith/releases/tag/v2.0.0
[1.0.0]: https://github.com/Primeeex/Monolith/releases/tag/v1.0.0
