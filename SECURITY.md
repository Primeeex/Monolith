# Security Policy

## Privacy & Local-First Design

Monolith is designed as a **local-first** Android application:
- Study sessions, Focus Badges, whitelisted call contacts, custom theme colors, daily goals, and XP progress are stored locally on the device using **Room** and **Jetpack DataStore**.
- Partner PINs are hashed locally with **SHA-256** and never stored in plaintext.
- Optional Spotify integration uses **OAuth 2.0 PKCE** (public client flow with SHA-256 code challenge and constant-time single-use CSRF `state` verification) — no Spotify client secret is ever requested or stored.
- Spotify access/refresh tokens are stored exclusively in app-private `MODE_PRIVATE` storage, excluded from Android Auto Backup and device transfer (`backup_rules.xml`, `data_extraction_rules.xml`), sent only over HTTPS to Spotify's official endpoints, and never written to logs.
- No personal study logs, contacts, or notification contents are transmitted to external servers.

## Supported Versions

| Version | Supported |
| :--- | :--- |
| `2.x` | Yes |
| `1.x` | Security fixes only |

## Reporting a Vulnerability

If you discover a security or privacy vulnerability (for example, an unintended bypass of lock protections, unsafe intent handling, or sensitive data exposure):

1. **Please do not open a public GitHub issue** with exploit details.
2. Use GitHub's **[Private Vulnerability Reporting](https://github.com/Primeeex/Monolith/security/advisories/new)** ("Security" tab → "Report a vulnerability") on [github.com/Primeeex/Monolith](https://github.com/Primeeex/Monolith), or contact the repository maintainer directly.
3. Include steps to reproduce, affected Android version/device model, and any suggested mitigation.

We aim to acknowledge reports within 72 hours and provide a fix or mitigation plan as quickly as possible.
