# Security Policy

## Privacy & Local-First Design

Monolith is designed as a **local-first** Android application:
- Study sessions, VIP quick-call contacts, daily goals, and XP progress are stored locally on the device using **Room** and **Jetpack DataStore**.
- Partner PINs are hashed locally with **SHA-256** and never stored in plaintext.
- No personal study logs, contacts, or notification contents are transmitted to external servers.

## Supported Versions

| Version | Supported |
| :--- | :--- |
| `1.x` | Yes |

## Reporting a Vulnerability

If you discover a security or privacy vulnerability (for example, an unintended bypass of lock protections, unsafe intent handling, or sensitive data exposure):

1. **Please do not open a public GitHub issue** with exploit details.
2. Use GitHub's **Private Vulnerability Reporting** ("Security" tab → "Report a vulnerability") on this repository, or contact the repository maintainer directly.
3. Include steps to reproduce, affected Android version/device model, and any suggested mitigation.

We aim to acknowledge reports within 72 hours and provide a fix or mitigation plan as quickly as possible.
