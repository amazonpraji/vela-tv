# Data Safety form answers — Vela TV 1.0.0

Paste these answers into Play Console → **App content → Data safety**. They describe the release
build (`app-release.aab`, versionName 1.0.0, versionCode 1) exactly as verified on 2026-12-22.

> A Data Safety form that does not match what the release build really does at runtime is the
> number one Play rejection cause. If you add an SDK, a backend, analytics, crash reporting, ads,
> a login or any new permission, update this form in the same release.

## Section 1 — Data collection and security

| Question | Answer |
| --- | --- |
| Does your app collect or share any of the required user data types? | **No** |
| Is all of the user data collected by your app encrypted in transit? | Not shown (no data collected). Do **not** claim "encrypted in transit": users may configure `http://` streams; the privacy addendum warns about this. |
| Do you provide a way for users to request that their data is deleted? | No account or developer-held data exists. Users delete everything locally via Android Settings → Apps → Vela TV → Storage → Clear storage, or by uninstalling (stated in the Privacy Policy). |

When "No" is selected for collection, Play skips the per-data-type questions. Do **not** tick any
data type in section 2 (location, personal info, financial info, health, messages, photos/videos,
audio, files and docs, calendar, contacts, app activity, web browsing, app info and performance,
device or other IDs).

## Section 2 — Why "No data collected" is accurate

Google's Data Safety definitions treat data as "collected" when the app transmits it off the
device in a way the developer can access or that is not solely on-device processing. For Vela TV:

| What happens | Why it is not "collection" for Play |
| --- | --- |
| Playlists, Xtream server/username/password, favourites, recents, video aspect ratio | Stored only in the app's private SharedPreferences on the device. Playlists, credentials, favourites and recents are AES-256-GCM encrypted with a non-exportable Android Keystore key. Nothing is sent anywhere. |
| EPG programme guide | Downloaded from the guide URL the user configured and cached in the app's private files directory (`files/epg/*.json`). Not uploaded. |
| HTTP requests for playlists, guides, logos, streams | Sent directly from the device to the server address the user typed into the app. The developer operates no server, receives nothing, and there is no SDK/backend of ours in the path. The third-party provider the user chose may see the request like any web server (IP address, user agent, credentials in the URL) — the Privacy Policy says so. |
| Crash reports, analytics, ads, device IDs | None. There is no advertising, analytics, crash-reporting, attribution or social SDK. |

## Evidence to keep in the repository

- **Manifest permissions** (`app/src/main/AndroidManifest.xml`): `INTERNET`,
  `ACCESS_NETWORK_STATE`, `ACCESS_LOCAL_NETWORK`. The merged release manifest also contains
  `WAKE_LOCK`, contributed by `androidx.media3:media3-exoplayer` (Vela TV does not enable
  ExoPlayer's wake mode; the player screen uses `keepScreenOn` instead) and the signature-level
  `dev.velatv.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` added by `androidx.core` for its own
  internal broadcast receivers. Neither grants access to user data. No location, storage, camera,
  microphone, contacts, phone, advertising ID (`com.google.android.gms.permission.AD_ID`) or
  package-query permissions. Check the merged manifest with
  `aapt2 dump badging app/build/outputs/apk/release/app-release.apk | findstr uses-permission`.
- **Dependencies** (`gradle/libs.versions.toml`, `app/build.gradle.kts`): AndroidX / Compose,
  Media3 (ExoPlayer + HLS), OkHttp, Kotlin coroutines/serialization-free stdlib, Coil 3 (image
  loader), JUnit (tests only). No Google Play services, Firebase, Ads, Analytics, Crashlytics,
  Facebook, AppsFlyer, Adjust or any other data-collecting library.
- **Network destinations in code**: `CatalogRepository` (user's playlist/EPG URL), `XtreamClient`
  (user's server), `PlayerScreen` (channel `streamUrl`), Coil image loading (channel `logoUrl`
  from the user's playlist). There is no other endpoint, no telemetry and no hard-coded host.
- **Backup**: `android:allowBackup="false"` with `data_extraction_rules.xml` / `backup_rules.xml`
  excluding every domain, so local data is not copied into cloud backups or device transfers.
- **Release-build runtime check** (semantic emulator smoke run against the signed release APK):
  the fixture server on the LAN only ever receives the requests the test user configured
  (`/playlist.m3u`, `/epg.xml`, `/stream*.m3u8`); no unexpected hosts are contacted; the app
  works fully with no account.

## Security practices section

- **Data encrypted in transit**: answer only if you are comfortable making it a claim about the
  app's own connections. Vela TV cannot guarantee encryption because playlists may use `http://`.
  The honest Play answer when asked is **No**, with the privacy policy explaining why (prefer
  `https://` sources).
- **Data deletion**: no developer-held data. In-app addendum: "We do not hold any personal data
  about you… You can erase all data Vela TV stores on your device at any time by clearing the
  app's storage". Do not enrol in the "Data deletion" URL option: there is no account to delete.
- **Committed to follow the Play Families Policy**: not applicable (target audience 13+).
- **Independent security review**: not performed (not required).
