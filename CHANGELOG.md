# Changelog

All notable changes to Vela TV are recorded here, newest first. The same entries are published
on the [Vela TV release log](https://amazonpraji.github.io/vela-tv/log.html).

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/). The web page `docs/log.html` is generated from this
file by `node store/site/generate-site.mjs` — edit this file, then regenerate.

## [1.0.0] - 2026-12-22

First public release of Vela TV, a free and ad-free IPTV player for Android TV and Android
phones (package `dev.velatv.app`, versionCode `1`).

### Added

- **M3U / M3U8 playlists by URL** with `tvg-id`, `tvg-name`, `tvg-logo`, `group-title`, `tvg-shift` and `#EXTGRP` support.
- **Xtream Codes accounts** (server, username, password) loaded through `get_live_categories`, `get_live_streams` and `get_short_epg`.
- **XMLTV TV guide**: streaming parser, explicit guide URL or Xtream `xmltv.php` derived automatically, now/next on channel cards, per-channel timeline, programme detail dialog, and a 12-hour on-device guide cache with manual refresh and stale-cache fallback.
- **Channel browser**: category sidebar or filter chips, live search, favourites and recently watched channels.
- **Channel logos** loaded with Coil and a monogram fallback.
- **Player** built on AndroidX Media3 (ExoPlayer) with HLS playback, a buffering indicator, readable error messages with Retry, an in-player channel list, channel zapping from on-screen buttons or TV remote keys, and a Fit / Zoom / Stretch aspect ratio toggle that is remembered between sessions.
- **Android TV and phone layouts**: sidebar-and-grid TV/tablet UI with D-pad focus and a 320×180 TV banner; two-column portrait layout for phones. Every screen draws edge-to-edge and keeps clear of system bars, cutouts and the soft keyboard.
- **Android 17 local-network permission flow**: in-app explanation before the system prompt, "Not now" keeps remote sources working, and an **Open settings** action once Android stops showing the prompt.
- **In-app legal documents**: Privacy Policy and Terms & Conditions rendered natively under **Legal**, with no WebView and no network connection.

### Privacy and security

- No advertising, no accounts, no analytics and no crash-reporting SDKs; Vela TV runs no servers of its own and connects only to the sources you add.
- Playlists, Xtream credentials, favourites and recents are encrypted on device with AES-256-GCM using a non-exportable Android Keystore key (`v1:<iv>:<ciphertext>`).
- Cloud backup and device-to-device transfer are disabled (`allowBackup="false"`).
- Only four permissions are requested: Internet, network state, Android 17 local network access and the wake lock used by the media library.

### Release engineering

- R8 code shrinking and resource shrinking for release builds, with the deobfuscation mapping kept.
- Signed release APK and Android App Bundle; target SDK 37, minimum SDK 24.
- 27 JVM unit tests and a semantic emulator smoke test run against both the debug and the signed release builds.
- Google Play compliance guard (rule pack v2.5.7): `critical=0 high=0 medium=1`, where the single medium is the closed-testing reminder for new personal developer accounts.
