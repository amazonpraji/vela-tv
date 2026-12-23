# Legal documents (Privacy Policy + Terms & Conditions)

The privacy policy and terms are **generated**, not hand-written, so they can be regenerated
consistently whenever the app's permissions or the publisher details change.

## How they are produced

| Input | Purpose |
| --- | --- |
| `store/legal/config.json` | Publisher name, contact e-mail, app name, effective date, and the wizard answers (platform Android, app type, "No Tracking" policy, no ads/analytics, etc.) |
| `store/legal/privacy-addendum.md` | Vela TV-specific privacy disclosures appended inside the generated policy (before the generator attribution): on-device Keystore-encrypted storage, user-configured network requests, permissions, children, deletion, changes |
| `store/legal/terms-addendum.md` | Vela TV-specific terms appended to the generated Terms & Conditions: player only, user responsibility for sources, third-party sources, no fees/accounts, no warranty, changes |
| `store/legal/generate-legal.mjs` | Node script that serves the `nisrulz/app-privacy-policy-generator` web app locally, drives its real wizard in headless Chrome/Edge over the DevTools protocol, exports the generated HTML and Markdown, substitutes placeholders, adds the addenda and writes the outputs |

The generator used is [`nisrulz/app-privacy-policy-generator`](https://github.com/nisrulz/app-privacy-policy-generator)
v5.1.0 (AGPL-3.0). The script only drives the tool's own web interface and keeps the generator's
attribution line in the output; the generator itself is not part of Vela TV.

## Outputs (do not edit by hand — regenerate)

| File | Used by |
| --- | --- |
| `docs/legal/privacy-policy.html`, `docs/legal/terms-and-conditions.html`, `docs/legal/index.html` | Public legal pages, published with GitHub Pages (the `docs/` folder is the Pages site; `docs/.nojekyll` is included) |
| `docs/legal/privacy-policy.md`, `docs/legal/terms-and-conditions.md` | Markdown copies for hosting elsewhere |
| `docs/index.html`, `docs/log.html`, `docs/assets/` | Not written by this script: the site landing page and release log are generated from `CHANGELOG.md` by `store/site/generate-site.mjs` (`docs/log.html` is at `../log.html` relative to these legal pages) |
| `app/src/main/assets/legal/privacy-policy.md`, `app/src/main/assets/legal/terms-and-conditions.md` | Bundled in the APK and rendered natively by `ui/LegalScreen.kt` (no WebView, works offline and on Android TV) |

## Regenerate

Requirements: Node.js 18+ (tested on v26), a local clone of the generator with its built `public/`
folder, and Chrome or Edge installed.

```powershell
# One-time: get the generator next to the other tools (or anywhere on disk)
git clone --depth 1 https://github.com/nisrulz/app-privacy-policy-generator `
  "$env:TEMP\opencode\play-tools\app-privacy-policy-generator"

# Regenerate after editing store/legal/config.json or either addendum
node .\store\legal\generate-legal.mjs
```

Optional environment variables:

- `VELA_LEGAL_GENERATOR` — path to the generator checkout (defaults to
  `%TEMP%\opencode\play-tools\app-privacy-policy-generator`)
- `VELA_LEGAL_BROWSER` — path to Chrome/Edge
- `VELA_LEGAL_DEBUG=1` — verbose CDP/wizard logging

After regenerating:

1. Check the effective date, publisher name (`developerName`) and contact e-mail in
   `docs/legal/privacy-policy.html` and in the app's **Legal** screen.
2. Rebuild (`.\build.ps1 :app:testDebugUnitTest :app:assembleDebug`); `LegalMarkdownTest` asserts
   that the bundled assets still contain the generator policy plus the Vela TV addendum headings,
   the effective date and the contact e-mail.
3. Re-run the compliance guard — `GOOGLE-MISSING-PRIVACY-POLICY` and the store metadata checks
   read these files.

## Publisher details

`config.json` sets the developer/publisher to **`netrostack`** (`developerName`) and the contact
e-mail to **`contact@netrostack.com`** (`contactEmail`). The generated policy names `netrostack`
as the Service Provider and operator, and `{{developerName}}` in the addendum (for example in
`privacy-addendum.md`) is replaced with the same value. `effectiveDate` is `2026-12-22`.

To change these details, edit `store/legal/config.json`, run
`node store/legal/generate-legal.mjs` and `node store/site/generate-site.mjs`, then run the tests,
rebuild the app, and update the matching strings in `store/listing.md`, Play Console (developer
name, store contact e-mail) and the hard-coded assertions in
`app/src/test/java/dev/velatv/app/ui/LegalMarkdownTest.kt` and `smoke/ui-smoke.ps1`.

## Publishing the pages

Published with GitHub Pages from the public repository
[`amazonpraji/vela-tv`](https://github.com/amazonpraji/vela-tv) (`main` branch, `/docs` folder):

- Site: `https://amazonpraji.github.io/vela-tv/`
- Release log: `https://amazonpraji.github.io/vela-tv/log.html`
- Legal index: `https://amazonpraji.github.io/vela-tv/legal/`
- Privacy Policy: `https://amazonpraji.github.io/vela-tv/legal/privacy-policy.html`
- Terms & Conditions: `https://amazonpraji.github.io/vela-tv/legal/terms-and-conditions.html`

Paste `https://amazonpraji.github.io/vela-tv/legal/privacy-policy.html` into Play Console → App
content → Privacy Policy. After regenerating, commit the changed files under `docs/` (and
`app/src/main/assets/legal/` if the addenda or contact changed). The site landing page and release
log are generated separately from `CHANGELOG.md` with `node store/site/generate-site.mjs`. Full
hosting notes are in `store/PLAY-CONSOLE-CHECKLIST.md` §1.
