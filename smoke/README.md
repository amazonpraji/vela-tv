# Emulator smoke test

A semantic end-to-end test that drives the real app through `adb` + `uiautomator` and asserts
on the UI hierarchy, so it does not depend on screenshots or image recognition. The same script
runs against the debug APK and against the signed, R8-minified release APK (`-Apk ...`).

## What it covers

1. Empty state and compact (phone portrait) top bar (Vela TV, Guide/Legal/Add playlist)
2. Add-playlist form: M3U tab, display name, playlist URL, XMLTV URL
3. Android 17 local-network permission flow, in order:
   - saving a LAN playlist shows the **in-app rationale** ("Allow local network access?") first —
     the Android system dialog is not shown before the user chooses **Continue**
   - **Not now** dismisses it without any system prompt and leaves Home usable with an
     explanation ("Local network access needed" + **Allow access**), no channels loaded
   - **Allow access** → rationale → **Continue** → Android permission dialog → **Deny** keeps the
     blocked state with **Allow access** and does not jump to Settings by itself
   - repeated denials make Android stop offering the prompt; Home then switches to
     **Open settings** instead of launching the dialog again
   - **Open settings** opens the system Settings app (`com.android.settings` in the foreground);
     **Back** without granting keeps the blocked state. On the minimal ATD image (no
     `com.android.settings`) the script instead asserts the graceful fallback — no crash, Vela TV
     stays in front with the blocked state — and reports the three Settings steps as `SKIP`
   - granting the permission in Settings (simulated with `pm grant`), leaving and resuming the
     app → `ON_RESUME` picks the grant up and the channels load
4. Channel grid: 4 channels, category chips with counts, filter chips, now/next from the guide,
   channel without EPG falls back to its category
5. Favorite toggle and favorites filter
6. Guide: playlist name + cache age, programme titles, "No programme information" placeholder
7. Programme detail dialog: description, time range + duration, Watch/Close
8. Manual guide refresh
9. EPG disk cache file written under `files/epg/` (debug APK only: release builds refuse `run-as`)
10. Landscape: layout switches to the wide (TV/tablet) variant, guide renders
11. Player: channel overlay + now-playing programme; the fixture stream 404s, so the readable
    error card appears with Retry and Channels; Retry retries and reports again
12. Aspect ratio button cycles Fit → Zoom → Stretch and the choice is persisted in preferences
    (debug: read back from `vela_user_data.xml`; release: verified after a cold restart)
13. In-player channel list: playing channel highlighted, Back closes the overlay without leaving
    the player, tapping another channel switches the stream (no-EPG channel shows its category)
14. Zapping: ▶ wraps to the first channel, TV remote CHANNEL_UP / CHANNEL_DOWN keys zap both ways
15. Back from the player returns home
16. Rotating back to portrait restores the compact layout
17. Portrait (phone) player: compact controls + error card, channel sheet opens, tapping a
    channel switches the stream and closes the sheet, Back returns home
18. **Legal screen**: opened from the Home top bar; Privacy Policy opens at the top, scrolls
    through the whole generated policy + the "Additional Disclosures for Vela TV" addendum
    (on-device Keystore storage, effective date, contact e-mail, generator attribution); the
    Terms & Conditions chip switches document and starts at the top again, contains the
    "Additional Terms for Vela TV" addendum (player only, free / no in-app purchases, effective
    date); no raw Markdown syntax (`**`, backticks, `](http`) leaks into any rendered text; Back
    returns Home
19. **Encrypted preferences** (debug APK only): `shared_prefs/vela_playlists.xml` and
    `shared_prefs/vela_user_data.xml` hold `v1:<iv>:<ciphertext>` values for the playlist JSON,
    favourites and recents, contain no plaintext playlist name / URL / guide URL / stream URLs, and
    keep `video_scale_mode` readable
20. **Cold restart**: after `am force-stop` + relaunch the playlist, channels, cached guide (now /
    next), favourites, recents and the saved aspect ratio (Zoom) are restored; the aspect button
    keeps cycling and Back returns Home
21. No `AndroidRuntime` crashes in logcat

## Prerequisites

- An Android 17 emulator. Two images work:
  - **Recommended — full Android 17.0 image** `system-images;android-37.0;default;x86_64`
    (AVD `vela_smoke37` in 1080×2340 portrait): has a status bar, the soft keyboard and the
    system Settings app, so it also exercises edge-to-edge insets, keyboard handling and the
    **Open settings** path.
  - **Lightweight** `system-images;android-37.2;aosp_atd;x86_64` (AVD `vela_smoke`): no status
    bar, no soft keyboard, no Settings app (the three Settings steps are skipped).
- Node.js (fixture server)
- The APK to test (debug and/or release):
  `app\build\outputs\apk\debug\app-debug.apk`,
  `app\build\outputs\apk\release\app-release.apk`

## Run

```powershell
# 1. fixture server (playlist, XMLTV guide, one logo, one 404 logo) on :8765
node .\smoke\server\server.js

# 2. boot the emulator (headless is fine; UI hierarchy is read over adb)
& "$env:ANDROID_HOME\emulator\emulator.exe" -avd vela_smoke37 -no-window -no-snapshot -no-boot-anim -no-audio -gpu swiftshader_indirect

# 3. drive the app — debug APK (default)
powershell -NoProfile -ExecutionPolicy Bypass -File .\smoke\ui-smoke.ps1

#    or the signed release APK (run-as steps are skipped automatically)
powershell -NoProfile -ExecutionPolicy Bypass -File .\smoke\ui-smoke.ps1 `
  -Apk .\app\build\outputs\apk\release\app-release.apk
```

The script uninstalls any previous install first (debug and release APKs are signed with different
keys), installs the requested APK, clears app data and revokes the local-network permission, so
every run starts from a fresh install.

The emulator reaches the host fixture server at `http://10.0.2.2:8765`.

## Recorded runs (2026-12-22)

Run logs are written to `smoke/results/`, which is git-ignored (not committed).

| Log file (under `smoke/results/`) | Device image | APK | Result |
| --- | --- | --- | --- |
| `smoke-debug-android17.log` | Android 17.0 full image, AVD `vela_smoke37` | `app-debug.apk` | 105 passed, 0 failed, 0 skipped |
| `smoke-release-android17.log` | Android 17.0 full image, AVD `vela_smoke37` | `app-release.apk` (R8, upload-key signed) | 97 passed, 0 failed, 3 skipped (`run-as` checks) |
| `smoke-debug-atd.log` | Android 17.2 `aosp_atd`, AVD `vela_smoke` | `app-debug.apk` | 103 passed, 0 failed, 3 skipped (no Settings app → fallback checked instead) |

Each log ends with `=== RESULT: failures=N skipped=N ===`; the skipped lines name the reason.

## Notes

- This host's emulator cannot produce readable framebuffer captures (`screencap` returns a black
  frame because of a host GPU/`UpdateLayeredWindowIndirect` failure), so the test asserts on
  `uiautomator` text and bounds instead. That is stricter than comparing pixels.
- Fixture stream URLs return HTTP 404 on purpose, which exercises the player's error path
  (error code → message, Retry). Actual HLS decoding is not asserted here and needs a real stream.
- The app draws edge-to-edge (`enableEdgeToEdge` + `WindowInsets.safeDrawing` on every screen,
  player overlay and sheet), so on the full image the top bar sits below the status bar and
  taps on it land on the app. When the soft keyboard opens for a form field the script closes
  it (`HideIme`, BACK only while `mInputShown=true`) before moving to the next field or button.
- On the full image the script also verifies the app stays in the foreground after `Open
  settings` → **Back** and after the first permission denial; on ATD those checks are replaced
  by the graceful-fallback check described above.
- The EPG cache test also runs a cold restart manually: after relaunch only `playlist.m3u` is
  fetched, the guide renders from `files/epg/*.json`, and **Refresh** fetches `epg.xml` again.
