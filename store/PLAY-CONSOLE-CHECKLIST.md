# Google Play submission checklist — Vela TV 1.0.0

Everything in the **Done in the repository** section is already implemented and verified by the
automated checks. The **Manual steps in Play Console** section lists what only the account owner
can do (forms, uploads, screenshots, testers, payments profile, declarations).

Compliance tooling used for this round:

- `mjmirza/app-store-compliance` (rule pack v2.5.7) — pre-submission scan. The final scan reports
  `critical=0 high=0 medium=1`; the single medium is the manual `GOOGLE-12-TESTER-RULE` reminder
  (see [Closed testing](#closed-testing-new-personal-developer-accounts) below).
- `nisrulz/app-privacy-policy-generator` (v5.1.0) — Privacy Policy and Terms & Conditions, driven
  through its real web wizard by `store/legal/generate-legal.mjs`. See `store/legal/README.md`.

---

## Done in the repository

| Item | Where | Notes |
| --- | --- | --- |
| Application ID / version | `app/build.gradle.kts` | `dev.velatv.app`, versionCode `1`, versionName `1.0.0` |
| SDK levels | `app/build.gradle.kts` | `compileSdk 37.2`, `targetSdk 37` (meets the API 36 floor and the API 36/37 roadmap), `minSdk 24` |
| R8 + resource shrinking | `app/build.gradle.kts`, `app/proguard-rules.pro` | `isMinifyEnabled = true`, `isShrinkResources = true`; `mapping.txt` written to `app/build/outputs/mapping/release/` |
| Release signing | `app/build.gradle.kts`, local `keystore.properties` + `keystore/vela-upload.jks` | Both files are git-ignored. CI can use `VELA_KEYSTORE_FILE`, `VELA_KEYSTORE_PASSWORD`, `VELA_KEY_ALIAS`, `VELA_KEY_PASSWORD` |
| Upload artifacts | `app/build/outputs/bundle/release/app-release.aab`, `.../apk/release/app-release.apk` | Signed with the upload key, zipaligned, 16 KB page-size compatible |
| Encrypted local storage | `data/KeystoreCipher.kt`, `data/PlaylistStore.kt`, `data/UserDataStore.kt` | AES-256-GCM with an Android Keystore key (`vela_secure_store`); playlists, Xtream credentials, favourites and recents are stored as `v1:<iv>:<ciphertext>`; legacy plaintext data is sealed on first read |
| Backup disabled | `AndroidManifest.xml`, `res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml` | `allowBackup="false"` plus explicit exclusions for cloud backup and device transfer |
| Runtime permission UX | `MainActivity.kt` (`LocalNetworkRationaleDialog`, `showPermissionRationale`, `openAppSettings`) | In-app explanation before the Android 17 `ACCESS_LOCAL_NETWORK` prompt, "Not now" keeps the app usable, permanently denied shows **Open settings** instead of auto-jumping to Settings; if a device image has no Settings app the tap shows an instruction toast instead of crashing |
| Edge-to-edge layout | `MainActivity.kt` (`enableEdgeToEdge`), `ui/*Screen.kt` (`WindowInsets.safeDrawing`, `imePadding`) | Android 15+ always draws apps edge-to-edge; every screen, player overlay, channel sheet and error card pads around the status bar, navigation bar, cutout and keyboard, with light system bar icons for the dark theme |
| In-app legal documents | `ui/LegalScreen.kt`, `ui/LegalMarkdown.kt`, `assets/legal/*.md` | Privacy Policy and Terms & Conditions rendered natively, reachable from the Home top bar (**Legal**) |
| Public site, release log & legal pages | `docs/index.html`, `docs/log.html`, `docs/legal/*.html`, `docs/legal/*.md`, `docs/assets/`, `docs/.nojekyll` | Published on GitHub Pages from `main` / `docs`: <https://amazonpraji.github.io/vela-tv/> — release log at `/log.html`, legal pages at `/legal/` (see [§1](#1-host-the-privacy-policy-and-terms)). `docs/index.html` and `docs/log.html` are generated from `CHANGELOG.md` by `store/site/generate-site.mjs` |
| Launcher icons / TV banner | `res/mipmap-*`, `res/drawable*`, `res/values/colors.xml` | Adaptive icon (API 26+) with themed monochrome layer, legacy PNGs (API 24–25), 320×180 TV banner |
| Store graphics | `store/graphics/` | `play-icon-512.png`, `feature-graphic-1024x500.png`, `tv-banner-320x180.png` (regenerate with `store/graphics/generate-assets.ps1`) |
| Listing text | `store/listing.md` | Title, short and full description |
| Data Safety answers | `store/data-safety.md` | Question-by-question answers with evidence |
| Reviewer notes | `store/review-notes.md` | Tap paths, a public test playlist, permission notes (paste into App access / review notes) |
| Manual attestations | `.app-review-readiness.json` | Read by the compliance guard; update after real-device screenshot capture |
| Tests | `app/src/test/**` (27 JVM unit tests), `smoke/ui-smoke.ps1` | Unit tests + semantic emulator smoke run against both the debug and the signed release APK |

Verified locally on 2026-12-22:

- `:app:testDebugUnitTest` — 27/27 passed.
- `:app:assembleRelease :app:bundleRelease` — APK 2.6 MB, AAB 6.3 MB; `apksigner verify` passes (v2
  scheme, `CN=Vela TV`, SHA-256 `05:0E:…:2B:FC:57`); `zipalign -c -P 16 -v 4` passes;
  `jarsigner -verify` passes on the AAB.
- `smoke/ui-smoke.ps1` on the **full Android 17.0 image** (AVD `vela_smoke37`, 1080×2340 — status
  bar, soft keyboard and the system Settings app included):
  - debug APK: 105 passed, 0 failed, 0 skipped;
  - signed `app-release.apk`: 97 passed, 0 failed, 3 skipped (the `run-as`-only cache / preference
    inspections).
  Covered: edge-to-edge insets and soft keyboard, channel grid, favorites, guide, programme dialog,
  EPG disk cache (debug), the rationale → system prompt → deny → **Open settings** in the real
  Settings app → Back → grant → resume flow, player error/retry, aspect ratio, channel overlay and
  zapping, the legal screen, cold-restart persistence and encrypted preferences (debug).
- `smoke/ui-smoke.ps1` on the lightweight **Android 17.2 `aosp_atd` image** (AVD `vela_smoke`, no
  status bar / soft keyboard / Settings app), debug APK: 103 passed, 0 failed, 3 skipped — the
  **Open settings** tap is verified there as a graceful fallback (no crash, blocked state stays).
- Smoke logs: written to `smoke/results/` (git-ignored; not committed).
- Compliance guard on the clean tree — `critical=0 high=0 medium=1` (only `GOOGLE-12-TESTER-RULE`);
  manual attestations 6/7 (`screenshots_match_build` stays open until real-device screenshots are
  captured; `enforce` is `false` so this is reported, not blocking).

---

## 1. Host the Privacy Policy and Terms

Play requires a **publicly reachable URL** for the Privacy Policy; the same host serves the Terms.

GitHub Pages (free, HTTPS) — **live**:

- Repository: public [`amazonpraji/vela-tv`](https://github.com/amazonpraji/vela-tv), `main` branch.
- GitHub Pages: "Deploy from a branch → `main` / `/docs`"; `docs/.nojekyll` is present so the
  folder is served verbatim.
- Public URLs:
  - Site: `https://amazonpraji.github.io/vela-tv/`
  - Release log: `https://amazonpraji.github.io/vela-tv/log.html`
  - Legal index: `https://amazonpraji.github.io/vela-tv/legal/`
  - **Privacy Policy**: `https://amazonpraji.github.io/vela-tv/legal/privacy-policy.html`
  - Terms & Conditions: `https://amazonpraji.github.io/vela-tv/legal/terms-and-conditions.html`

Paste the **Privacy Policy** URL into Play Console → App content → Privacy Policy.

When `CHANGELOG.md`, `store/legal/` or `store/site/` changes, regenerate
(`node store/legal/generate-legal.mjs`, `node store/site/generate-site.mjs`) and commit `docs/`.
Any other static host (Netlify, Cloudflare Pages, S3 + CloudFront, a custom domain) works the same
way: upload the contents of `docs/`.

> The URLs are also referenced from the in-app addendum wording ("available inside the app under
> Legal and at the public URL listed on Vela TV's Google Play listing"). The Play listing field is
> the one Play checks at review time.

## 2. Publisher details

The legal documents name **`netrostack`** as the developer/publisher (`developerName` in
`store/legal/config.json`) and **`contact@netrostack.com`** as the contact (`contactEmail`). Both
are set in the generated pages (`docs/legal/`), the in-app legal assets and the public site. If
either changes before submission:

1. Edit `store/legal/config.json` (and `effectiveDate` if the publication date changes).
2. Run `node store/legal/generate-legal.mjs` and `node store/site/generate-site.mjs`.
3. Run the unit tests and rebuild the app so the in-app **Legal** screen matches.
4. Update `store/listing.md` and Play Console (developer name, store contact e-mail), the hard-coded
   contact assertion in `app/src/test/java/dev/velatv/app/ui/LegalMarkdownTest.kt` and
   `smoke/ui-smoke.ps1` if the e-mail changes, then commit `docs/` and the regenerated assets.

`contact@netrostack.com` is the address Play and users will use for privacy and data-deletion
requests.

## 3. Create the app in Play Console

1. Play Console → **Create app**: name **Vela TV – IPTV Player** (see `store/listing.md`), language,
   **App**, **Free**.
2. **App content** (left menu → Policy → App content):
   - **Privacy Policy**: paste the public privacy-policy URL from step 1.
   - **App access**: *All functionality is available without special access* — Vela TV has no
     login, no account and no subscription.
   - **Ads**: *No, my app does not contain ads.*
   - **Content declarations / Content rating**: complete the IARC questionnaire. Vela TV is a
     utility / media player that ships no content; answer "No" to all categories (violence,
     sexuality, language, substances, gambling, user interaction, sharing location, digital
     purchases, unrestricted web access). Expected result: everyone / 3+ or PEGI 3, "Utility".
   - **Target audience and content**: 13+ (not designed for children; no Families programme).
   - **Data safety**: answers in `store/data-safety.md`.
   - **Government apps / Financial features / Health**: No.
   - **News / TV / Video**: the app is a general-purpose player, not a broadcaster.
   - **Local Network Access** declaration (see below).
3. **Store settings**: category **Video Players & Editors**, tags (e.g. "Video player",
   "IPTV"), contact e-mail (the real one), website (optional, can be the legal host), privacy
   policy URL.

### Local Network Access declaration

Vela TV targets API 37 and declares `ACCESS_LOCAL_NETWORK` (required on Android 17+ for LAN
connections). From **25 August 2027** Google restricts this permission to apps whose core
functionality needs it and requires a Play Console declaration. Paste-ready rationale:

> Vela TV is a media player for playlists the user adds. Some users host their own playlist
> (.m3u), XMLTV programme guide or HLS streams on a device in their home network (NAS, router,
> TV headend, local IPTV server). Without local network access those sources cannot be loaded.
> The permission is requested only when the user adds or opens a local-network source, after an
> in-app explanation, and can be declined while remote sources keep working. Vela TV contacts
> only the addresses in the user's own playlists; it does not scan or discover devices on the
> network.

### Data Safety mismatch warning

The Data Safety form is the top rejection cause for new apps. Fill it exactly as written in
`store/data-safety.md`, then re-read it against the permissions in the merged release manifest
(`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_LOCAL_NETWORK`, plus `WAKE_LOCK` contributed by
Media3 ExoPlayer and the signature-level
`dev.velatv.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` from `androidx.core`) and the
dependency list in `app/build.gradle.kts` / `gradle/libs.versions.toml` before submitting. If you later add an SDK
(analytics, crash reporting, ads), the form must change in the same release.

## 4. Store listing and graphics

Copy the text from `store/listing.md`. Upload:

| Asset | File | Play requirement |
| --- | --- | --- |
| App icon | `store/graphics/play-icon-512.png` | 512×512, 32-bit PNG |
| Feature graphic | `store/graphics/feature-graphic-1024x500.png` | 1024×500, JPEG or 24-bit PNG |
| Phone screenshots | capture on a real phone (see note below) | 2–8 screenshots, 16:9 or 9:16, min 1080 px on the short side |
| Android TV screenshots | capture on a TV / emulator at 1920×1080 | required for the Android TV form factor |
| Tablet screenshots | optional (7"+) | required only if you want the tablet form-factor listing |

This host cannot produce readable emulator screenshots (black frame; see `smoke/README.md`), so
screenshots must be captured on real devices. Suggested set: home channel grid (phone portrait and
TV landscape), guide with programme dialog, player with channel overlay, Legal screen.

Android TV form factor: release the same bundle to the **Android TV** track. The manifest already
declares the leanback launcher intent filter, `android.software.leanback` (not required), touchscreen
(not required) and the 320×180 banner.

## 5. Release with Google Play App Signing

1. Generate an **upload key** (already generated locally at `keystore/vela-upload.jks`, alias
   `vela-upload`, password in git-ignored `keystore.properties`; the same data is in the
   `VELA_*` environment variables if you prefer CI).
2. Build: `.\build.ps1 :app:bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`.
3. Play Console → **Testing → Internal testing** (or directly Production if you have no
   12-tester requirement) → upload the AAB → review the pre-launch report.
4. Register the upload key certificate (Play Console shows the upload certificate SHA-256) and
   let Google manage the **app signing key**.
5. **Back up** `keystore/vela-upload.jks`, `keystore.properties` and the Play Console recovery
   codes in a password manager or encrypted offline storage. Losing the upload key without the
   Play recovery flow means you can no longer update the app. Never commit them — both paths are
   already in `.gitignore`.
6. Keep `app/build/outputs/mapping/release/mapping.txt` for every release; upload via Play
   Console → **App bundle explorer → Deobfuscation file** so crash reports stay readable.

## 6. Closed testing (new personal developer accounts)

A **new personal** developer account must run a closed test with **at least 12 testers for 14
consecutive days** before applying for production access. New organisation accounts are exempt.
Plan for: create the closed track, add 12+ testers by e-mail (they must accept the invite and
install the build from Google Play), keep the release live for 14 days, then apply for production
access. The compliance guard prints `MEDIUM GOOGLE-12-TESTER-RULE` until this is done; it cannot
be proven from code.

## 7. Dates to watch

| Date | Requirement | What it means for Vela TV |
| --- | --- | --- |
| 1 Feb 2027 | Trader / non-trader declaration for EEA and UK distribution (Play Console → Account settings) | Declare honestly. A non-trader (individual/hobby) omits address/phone from the listing; a trader shows contact details, and from 1 Mar 2027 an individual trader shows name and address. Missing it can block updates. |
| Feb 2027 | Technical quality: R8 optimisation ≥ 25 % for uploads over 10 MB of DEX code | Already using R8 with full mode-style shrinking; release APK is 2.6 MB. Re-check the Play Console technical quality / pre-launch report on every release. |
| 25 Aug 2027 | Local Network permission restricted to core functionality with declaration (API 37+) | Submit the declaration above with the first release, keep the rationale in the listing review notes. |
| Apr 2027 | Foldables Tier 3 + 3 foldable screenshots | Vela TV already uses window-size breakpoints (720 dp) and keeps state across configuration changes; add foldable screenshots when the listing gets tablet/foldable form factors. |
| Aug 2027 | API 37 required | Already targeting API 37; raise `targetSdk` each year. |

The compliance guard's deadline report (`docs/GOOGLE-PLAY.md` in the app-store-compliance repo)
lists additional jurisdictional rules; none of the non-Play items are triggered by an app that
ships no content and collects no data, but re-run the guard before every submission.

## 8. Re-run the checks before every release

```powershell
# Unit tests + debug APK
.\build.ps1 :app:testDebugUnitTest :app:assembleDebug

# Release APK + App Bundle (uses keystore.properties when present)
.\build.ps1 :app:assembleRelease :app:bundleRelease

# Compliance guard (rule pack v2.5.7) — run from Git Bash
#   bash <app-store-compliance>/agent-os/hooks/app-store-compliance-guard.sh "$PWD"

# Semantic emulator smoke test (debug, then release)
powershell -NoProfile -ExecutionPolicy Bypass -File .\smoke\ui-smoke.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\smoke\ui-smoke.ps1 -Apk .\app\build\outputs\apk\release\app-release.apk
```

The compliance guard needs a real `python3` on `PATH` to read `.app-review-readiness.json` and the
regulatory deadline list (the Windows Store `python3` alias is not an interpreter). Without one
the guard reports `critical MANUAL-READINESS-UNREAD` for the readiness file and skips the deadline
report. Run the guard from the repository root with `$PWD` as its repository path. If using a
non-standard Python installation, add its `bin` directory to `PATH`. Either install Python 3 or
keep that interpreter available; if you cannot, delete
`.app-review-readiness.json` and the guard falls back to the non-blocking "Manual checks … Not
attested" note.

Before upload, also do a manual pass on a real device with a real HLS playlist: the fixture server
intentionally returns HTTP 404 for streams, so the smoke test exercises the error path, not video
decoding.

## Not covered by automation (manual)

- [ ] Real contact e-mail and publisher name chosen and regenerated (`store/legal/config.json`).
- [ ] `docs/` published over HTTPS; privacy policy URL opens without login.
- [ ] Play Console app created; all **App content** forms submitted (privacy policy, app access,
      ads, content rating, target audience, data safety, local network declaration).
- [ ] Store listing text, icon, feature graphic and screenshots uploaded (phone + Android TV).
- [ ] AAB uploaded (with `mapping.txt`), pre-launch report reviewed, no crashes.
- [ ] Closed test with 12 testers / 14 days completed (new personal accounts only).
- [ ] Trader / non-trader declaration (due 1 Feb 2027).
- [ ] `keystore/vela-upload.jks` + `keystore.properties` backed up offline.
- [ ] Real HLS playback and full-screen video verified on a phone and on an Android TV device.
