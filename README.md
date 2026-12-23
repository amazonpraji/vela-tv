# Vela TV

A free, ad-free IPTV player for Android TV / Android phones, built from scratch in Kotlin and Jetpack Compose.
TiviMate was used only as a UX and feature reference; no code, assets, or resources from it are included.

Public site and release log: **https://amazonpraji.github.io/vela-tv/** — source code:
https://github.com/amazonpraji/vela-tv. Every release is recorded in
[`CHANGELOG.md`](CHANGELOG.md) and published at
[`docs/log.html`](https://amazonpraji.github.io/vela-tv/log.html).

## Status

**v1.0.0 (versionCode 1) — Google Play submission prepared.** Verified build: `:app:assembleDebug`
produces `app/build/outputs/apk/debug/app-debug.apk`; `:app:assembleRelease` / `:app:bundleRelease`
produce the R8-minified, upload-key-signed `app-release.apk` (≈2.6 MB) and `app-release.aab`
(≈6.3 MB). `:app:testDebugUnitTest` runs 27 unit tests (M3U parser, EPG index, formatting,
local-network host classification, playback error messages, legal Markdown parser and bundled
legal assets).

A semantic end-to-end smoke test passes on the full Android 17.0 emulator image
(`system-images;android-37.0;default;x86_64`, 1080×2340 — status bar, soft keyboard and the
system Settings app included) against **both** the debug APK and the signed release APK (see
`smoke/README.md`): playlist add, the local-network rationale → system prompt → deny →
"Open settings" → Back → grant → resume flow, edge-to-edge insets, channel grid, favorites,
guide, programme dialog, EPG disk cache, in-app legal screen, encrypted preferences, cold-restart
persistence, phone portrait/landscape layouts, player error/retry, in-player channel list and
zapping, and a clean logcat (no `AndroidRuntime` crashes).

## Features

- **Playlists**: M3U / M3U8 URL or Xtream Codes account (server, username, password), stored locally on device
- **M3U parser**: `tvg-id`, `tvg-name`, `tvg-logo`, `group-title`, `tvg-shift`, `#EXTGRP`
- **Xtream Codes client**: `get_live_categories`, `get_live_streams`, `get_short_epg` (base64 title decoding)
- **XMLTV EPG parser**: streaming parser for `programme` / `title` / `desc`; explicit EPG URL or Xtream `xmltv.php` derived automatically
- **EPG guide UI**: now/next info on channel cards, simplified per-channel timeline guide, current programme highlighted, tap or long-press a programme for a detail dialog (time, duration, description, Watch)
- **EPG disk cache**: parsed programmes cached per playlist (`files/epg/*.json`); cached guide is served instantly and refreshed from the network after 12 h, with a manual Refresh button and stale-cache fallback on network errors
- **Channel logos**: Coil 3.7 (`coil-compose` + `coil-network-okhttp`) with monogram fallback
- **Favorites, recents, search**: ★ toggle on channel cards, Recently watched list, live name/category search
- **Player**: AndroidX Media3 (ExoPlayer) with HLS support and standard playback controls, plus:
  - top overlay with channel name, now/next programme and category fallback
  - buffering spinner while connecting, and a readable error card on failure (e.g. "The stream server returned HTTP 404.") with **Retry** and **Channels** actions
  - channel zapping: **◀ / ▶** buttons, TV remote channel up/down and media next/previous keys (wrapping around the list)
  - in-player channel-list overlay (side panel on wide screens, centered sheet on phones) with the playing channel highlighted and now-playing info; Back closes it first
  - aspect-ratio toggle **Fit / Zoom / Stretch**, remembered across sessions
  - on-screen controls rearrange for compact (phone) widths
- **Adaptive UI**: TV/tablet layout (sidebar categories + wide grid when ≥ 720 dp, D-pad focusable, leanback launcher entry, TV banner) and a phone portrait layout (playlist chips, full-width search, horizontal filter/category chips, two-column grid). Every screen draws edge-to-edge (required on Android 15+) and pads its content with `WindowInsets.safeDrawing`, so top bars, lists, the player overlay/controls, the channel sheet and the player error card stay clear of the status bar, navigation bar, display cutouts and the on-screen keyboard
- **Edge-to-edge + keyboard**: `enableEdgeToEdge` with light system bar icons for the dark theme; the playlist form and Home resize above the soft keyboard (`imePadding`)
- **Local network access (Android 17+)**: LAN playlists, guides and streams need the `ACCESS_LOCAL_NETWORK` runtime permission. Vela TV explains why in an in-app dialog before Android's prompt, lets the user decline ("Not now") and keep using remote sources, explains the blocked state on Home, and offers **Open settings** once Android stops showing the prompt — it never jumps to Settings by itself
- **Legal in the app**: bundled Privacy Policy and Terms & Conditions rendered natively (Home → **Legal**), no WebView, no network needed

Still manual (see [`store/PLAY-CONSOLE-CHECKLIST.md`](store/PLAY-CONSOLE-CHECKLIST.md)): creating the
Play Console app and forms, capturing real-device screenshots, the closed test, the trader/non-trader
declaration (due 1 Feb 2027) and the Local Network permission declaration (due 25 Aug 2027),
reviewing the pre-launch report, and verifying real HLS playback on a phone and an Android TV device
(the fixture streams return HTTP 404 by design).

## Roadmap

- [x] EPG guide UI (now / next, timeline grid, programme descriptions)
- [x] Channel logos via image loader (Coil) with monogram fallback
- [x] Favorites and recent channels
- [x] Search across channels
- [x] EPG disk cache with refresh interval and manual refresh
- [x] Programme detail dialog
- [x] Phone-friendly layout
- [x] Android 17 local-network permission handling
- [x] Emulator smoke test (portrait + landscape, UI-driven)
- [x] Player polish: error + retry, in-player channel list, channel zapping, aspect ratio
- [x] Public GitHub repository and Pages site: landing page, release log (`CHANGELOG.md` → `docs/log.html`) and legal pages
- [ ] Catch-up / archive playback (Xtream `tv_archive`)
- [ ] VOD and series sections (Xtream `get_vod_streams`, `get_series`)
- [ ] Multiple EPG sources and per-playlist EPG offset
- [ ] Playlist editing / deletion and refresh
- [ ] Settings: buffer size, decoder preference, user agent, EPG refresh interval
- [ ] Unit tests for Xtream and XMLTV parsers

## Build requirements

- JDK 17 or newer (JDK 21 recommended)
- Android SDK: platform 37.2, build-tools 37.0.0
- Gradle 9.6+ (wrapper is pinned to 9.9.4)
- AGP 9.5.3 with built-in Kotlin, Compose BOM 2026.12.00, Media3 1.11.2, OkHttp 5.5.1

```powershell
# Build a debug APK using the Gradle wrapper and your configured JDK / Android SDK:
.\build.ps1

# Run unit tests:
.\build.ps1 :app:testDebugUnitTest

# Release APK + App Bundle (signed when keystore.properties / VELA_* env vars are present):
.\build.ps1 :app:assembleRelease :app:bundleRelease

# Or use the standard wrapper (downloads Gradle 9.9.4 on first run):
.\gradlew.bat :app:assembleDebug
```

Configure your local Android SDK using `ANDROID_SDK_ROOT`, `ANDROID_HOME`, or the ignored
`local.properties` file. Signing configuration and Play upload keys are local-only:
`keystore.properties`, `keystore/` and `app/release/` are git-ignored. Keep an encrypted offline
backup of the Play upload keystore and its credentials.

## Testing

- Unit tests: `.\build.ps1 :app:testDebugUnitTest` — 27 tests covering the M3U parser, EPG index,
  time formatting, local-network host classification, playback error messages, and the legal
  Markdown parser / bundled legal assets.
- Emulator end-to-end smoke test: see `smoke/README.md` (accepts `-Apk <path>` for the release APK).
  The latest verification runs (2026-12-22) passed: debug 105/0/0 and release 97/0/3 on the full
  Android 17.0 image, debug 103/0/3 on the minimal Android 17.2 `aosp_atd` image. Run logs are
  written to `smoke/results/`, which is git-ignored.

## Legal

Vela TV ships no channels, playlists, or content. You supply your own legally obtained playlist / credentials.
The Privacy Policy and Terms & Conditions are bundled in the app under **Legal** and published from
`docs/legal/`. Publisher: `netrostack` · Contact: `contact@netrostack.com`.
