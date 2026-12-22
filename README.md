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

## Google Play readiness

Everything automated lives in the repository; the step-by-step Play Console instructions are in
[`store/PLAY-CONSOLE-CHECKLIST.md`](store/PLAY-CONSOLE-CHECKLIST.md).

- **Release build**: `versionName "1.0.0"`, `versionCode 1`, `targetSdk 37`, R8
  (`isMinifyEnabled = true`) + resource shrinking, `SourceFile`/`LineNumberTable` kept for
  deobfuscation. `mapping.txt` is written to `app/build/outputs/mapping/release/`.
- **Signing**: `app/build.gradle.kts` reads the git-ignored root `keystore.properties`
  (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) or the `VELA_KEYSTORE_FILE`,
  `VELA_KEYSTORE_PASSWORD`, `VELA_KEY_ALIAS`, `VELA_KEY_PASSWORD` environment variables. A local
  upload key was generated at `keystore/vela-upload.jks` (alias `vela-upload`, RSA 4096, valid
  10,000 days) — **back it up offline**; without `keystore.properties` release outputs stay unsigned.
- **Encrypted local storage** (`data/KeystoreCipher.kt`): playlist JSON (M3U URLs, Xtream servers,
  usernames, passwords, guide URLs), favourites and recents (stream URLs that can embed credentials)
  are sealed with AES-256-GCM using a non-exportable Android Keystore key (`vela_secure_store`,
  `v1:<iv>:<ciphertext>`). Plaintext data from older builds is sealed on first read. Only the
  aspect-ratio preference stays readable.
- **Backup disabled**: `android:allowBackup="false"` plus `res/xml/data_extraction_rules.xml`
  (Android 12+) and `res/xml/backup_rules.xml` (Android 6–11) excluding every domain.
- **Permission rationale**: in-app `LocalNetworkRationaleDialog` + `showPermissionRationale` gate
  the Android 17 prompt; never auto-jumps to Settings.
- **Icons & graphics**: adaptive launcher icon with themed monochrome layer, legacy PNG mipmaps,
  320×180 Android TV banner; Play icon (512×512), feature graphic (1024×500) and TV banner under
  `store/graphics/` (regenerate with `store/graphics/generate-assets.ps1`).
- **Legal documents** (`store/legal/`): generated by driving
  [`nisrulz/app-privacy-policy-generator`](https://github.com/nisrulz/app-privacy-policy-generator)
  ("No Tracking" policy + Terms & Conditions) and merging the Vela TV addenda
  (`privacy-addendum.md`, `terms-addendum.md`). Outputs: `docs/legal/*.html` + `*.md` for public
  hosting (published with GitHub Pages from `docs/`, `.nojekyll` included — live at
  <https://amazonpraji.github.io/vela-tv/legal/>) and `app/src/main/assets/legal/*.md`
  bundled in the APK. Regenerate with `node store/legal/generate-legal.mjs` — see
  [`store/legal/README.md`](store/legal/README.md).
  > The publisher name **Vela TV** and contact **`privacy@velatv.app`** are placeholders; replace
  > them in `store/legal/config.json`, regenerate and rebuild before publishing.
- **Public site & release log**: [`CHANGELOG.md`](CHANGELOG.md) is the source for the release log;
  `node store/site/generate-site.mjs` renders it into `docs/log.html` and rebuilds the landing page
  `docs/index.html` (copies the app icon and feature graphic to `docs/assets/`). GitHub Pages
  serves `docs/` from `main` at <https://amazonpraji.github.io/vela-tv/>. Add a
  `## [version] - YYYY-MM-DD` section to `CHANGELOG.md`, run the script, and commit `docs/` for
  each release.
- **Store docs**: [`store/listing.md`](store/listing.md) (title/short/full description),
  [`store/data-safety.md`](store/data-safety.md) (Data Safety answers + evidence),
  [`store/review-notes.md`](store/review-notes.md) (reviewer notes and a public test playlist),
  [`store/PLAY-CONSOLE-CHECKLIST.md`](store/PLAY-CONSOLE-CHECKLIST.md).
- **Compliance scan**: [`mjmirza/app-store-compliance`](https://github.com/mjmirza/app-store-compliance)
  guard (rule pack v2.5.7) on the final tree: `critical=0 high=0 medium=1` — the remaining medium
  is the manual `GOOGLE-12-TESTER-RULE` reminder (closed test with 12 testers / 14 days for new
  personal developer accounts). Manual checks are recorded in `.app-review-readiness.json` (the
  guard needs a real `python3` to read it — see the checklist for how it was run here).

Still manual (see the checklist): creating the Play Console app and forms, replacing the placeholder
owner and contact and republishing the pages, capturing real-device screenshots, the closed test, the
trader/non-trader declaration (due 1 Feb 2027) and the Local Network permission declaration (due
25 Aug 2027), reviewing the pre-launch report, and verifying real HLS playback on a phone and an
Android TV device (the fixture streams return HTTP 404 by design).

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
- [x] Google Play readiness: R8 + signing, Keystore-encrypted storage, backup off, permission rationale, in-app legal docs, store assets/docs, compliance scan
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
# Build a debug APK with the portable toolchain in D:\tools\android-toolchain:
.\build.ps1

# Run unit tests:
.\build.ps1 :app:testDebugUnitTest

# Release APK + App Bundle (signed when keystore.properties / VELA_* env vars are present):
.\build.ps1 :app:assembleRelease :app:bundleRelease

# Or use the standard wrapper (downloads Gradle 9.9.4 on first run):
.\gradlew.bat :app:assembleDebug
```

`local.properties` points Gradle at the local Android SDK (`D:\tools\android-toolchain\sdk`) and is
git-ignored, as are `keystore.properties`, `keystore/` and the upload keystore.

## Testing

- Unit tests: `.\build.ps1 :app:testDebugUnitTest` — 27 tests covering the M3U parser, EPG index,
  time formatting, local-network host classification, playback error messages, and the legal
  Markdown parser / bundled legal assets.
- Emulator end-to-end smoke test: see `smoke/README.md` (accepts `-Apk <path>` for the release APK).
  Latest recorded runs are in `smoke/results/`: debug 105/0/0 and release 97/0/3 on the full
  Android 17.0 image, debug 103/0/3 on the minimal Android 17.2 `aosp_atd` image.

## Legal

Vela TV ships no channels, playlists, or content. You supply your own legally obtained playlist / credentials.
The Privacy Policy and Terms & Conditions are bundled in the app under **Legal** and published from
`docs/legal/`.
