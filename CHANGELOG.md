# Changelog

All notable changes to **Monolith** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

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
