# Semantic end-to-end smoke test driven through adb + uiautomator.
# Prerequisite: an emulator is online and smoke\server\server.js is serving fixtures on :8765.
#
# Usage:
#   .\smoke\ui-smoke.ps1
#   .\smoke\ui-smoke.ps1 -Apk .\app\build\outputs\apk\release\app-release.apk
#
# Debug builds are debuggable, so the script also inspects SharedPreferences through `run-as`
# (to prove playlists, favourites and recents are stored as Keystore ciphertext). On a release
# APK `run-as` is refused and those steps are skipped; everything else (UI, permission flow,
# legal screen, persistence across a cold restart) runs the same way.
param(
    [string]$Apk
)
$ErrorActionPreference = 'Continue'
$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($Apk)) {
    $Apk = Join-Path $repoRoot 'app/build/outputs/apk/debug/app-debug.apk'
}
if (-not (Test-Path -LiteralPath $Apk -PathType Leaf)) {
    throw "APK not found: $Apk"
}
$apk = (Resolve-Path -LiteralPath $Apk).Path
$out = $PSScriptRoot
$adb = $null
$adbCommand = Get-Command adb -ErrorAction SilentlyContinue
if ($adbCommand -and $adbCommand.CommandType -eq 'Application') {
    $adb = $adbCommand.Source
}
if (-not $adb) {
    $sdk = if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { $env:ANDROID_HOME }
    if ($sdk) {
        $sdkAdb = Join-Path $sdk 'platform-tools/adb.exe'
        if (Test-Path -LiteralPath $sdkAdb -PathType Leaf) {
            $adb = $sdkAdb
        }
    }
}
if (-not $adb) {
    throw 'adb was not found on PATH or under ANDROID_SDK_ROOT / ANDROID_HOME.'
}
$script:failures = 0
$script:skipped = 0

function Adb { param([Parameter(ValueFromRemainingArguments = $true)][string[]]$a) return ((& $adb @a 2>&1 | Out-String).Trim()) }

function Dump([string]$name) {
    $xmlPath = Join-Path $out "$name.xml"
    $ok = $false
    for ($i = 0; $i -lt 5 -and -not $ok; $i++) {
        & $adb shell uiautomator dump /sdcard/ui.xml | Out-Null
        & $adb pull /sdcard/ui.xml $xmlPath 2>&1 | Out-Null
        if ((Test-Path $xmlPath) -and ((Get-Item $xmlPath).Length -gt 200)) { $ok = $true } else { Start-Sleep -Milliseconds 800 }
    }
    if (-not $ok) { throw "uiautomator dump failed for $name" }
    return [xml](Get-Content $xmlPath -Raw)
}
function Texts($x) { return @($x.SelectNodes('//*[@text!=""]') | ForEach-Object { $_.text }) }
function FindText($x, [string]$text, [bool]$contains = $false) {
    foreach ($n in $x.SelectNodes('//*[@text!=""]')) {
        if ($contains) { if ($n.text.Contains($text)) { return $n } } elseif ($n.text -eq $text) { return $n }
    }
    return $null
}
function Center($node) {
    if ($node.bounds -notmatch '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') { throw "Bad bounds: $($node.bounds)" }
    return @([int](([int]$Matches[1] + [int]$Matches[3]) / 2), [int](([int]$Matches[2] + [int]$Matches[4]) / 2))
}
function TapText([string]$text, [bool]$contains = $false, [int]$index = 0) {
    $x = Dump 'tmp-tap'
    $matches2 = @()
    foreach ($n in $x.SelectNodes('//*[@text!=""]')) {
        if (($contains -and $n.text.Contains($text)) -or (-not $contains -and $n.text -eq $text)) { $matches2 += $n }
    }
    if ($matches2.Count -le $index) { throw "Cannot tap '$text' (index $index) - on screen: $((Texts $x) -join ' | ')" }
    $c = Center $matches2[$index]
    & $adb shell input tap $c[0] $c[1] | Out-Null
    Start-Sleep -Milliseconds 1000
}
function Check([string]$label, [bool]$cond) {
    if ($cond) { "PASS  $label" } else { $script:failures++; "FAIL  $label" }
}
function Skip([string]$label, [string]$why) {
    $script:skipped++; "SKIP  $label ($why)"
}
function ForegroundPackage {
    $r = Adb shell "dumpsys activity activities | grep -m 1 topResumedActivity"
    if ($r -match '([A-Za-z0-9_.]+)/[A-Za-z0-9_.$]+') { return $Matches[1] }
    return ''
}
function ScrollToText([string]$text, [int]$maxSwipes = 30) {
    # Slow drags instead of quick flicks: a 250 ms swipe flings through several screens and can
    # jump past the target in long legal documents, so each swipe is a 900 px drag over 1.5 s.
    for ($i = 0; $i -lt $maxSwipes; $i++) {
        $x = Dump 'tmp-scroll'
        if (HasText $x $text $true) { return $x }
        & $adb shell input swipe 540 1700 540 800 1500 | Out-Null
        Start-Sleep -Milliseconds 500
    }
    return (Dump 'tmp-scroll-end')
}
function HasRawMarkdown($x) {
    # The renderer must never leak raw Markdown syntax (**bold**, `code`, [text](url)).
    return (@(Texts $x | Where-Object { $_ -match '\*\*|`|\]\(http' }).Count -gt 0)
}
function HasText($x, [string]$text, [bool]$contains = $false) {
    if ($contains) { return (@(Texts $x | Where-Object { $_.Contains($text) }).Count -gt 0) }
    return (@(Texts $x | Where-Object { $_ -eq $text }).Count -gt 0)
}
function HideIme {
    # Full Android images show the soft keyboard when a text field is tapped; close it before
    # looking for the next field or button (BACK only dismisses the keyboard while it is shown).
    for ($i = 0; $i -lt 4; $i++) {
        $im = Adb shell "dumpsys input_method | grep -m 1 mInputShown"
        if ($im -notmatch 'mInputShown=true') { return }
        & $adb shell input keyevent 4 | Out-Null
        Start-Sleep -Milliseconds 600
    }
}
function TypeInto([string]$label, [string]$value) {
    TapText $label
    & $adb shell input text $value | Out-Null
    Start-Sleep -Milliseconds 500
    HideIme
    Start-Sleep -Milliseconds 300
}

# --- setup: portrait, fresh install, server reachable? ---
"--- APK: $apk"
& $adb uninstall dev.velatv.app 2>&1 | Out-Null
& $adb install $apk 2>&1 | Select-Object -Last 1
& $adb shell wm user-rotation lock 0 | Out-Null
& $adb shell pm clear dev.velatv.app | Out-Null
& $adb shell pm revoke dev.velatv.app android.permission.ACCESS_LOCAL_NETWORK 2>&1 | Out-Null
$runAsProbe = Adb shell run-as dev.velatv.app id
$canRunAs = ($runAsProbe -match 'uid=')
"--- run-as available: $canRunAs ($runAsProbe)"
# Minimal ATD images ship without com.android.settings, so the "Open settings" intent cannot be
# resolved there. The script then verifies the graceful fallback instead (no crash, app stays put).
$settingsProbe = Adb shell "cmd package resolve-activity --brief -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:dev.velatv.app"
$hasSettings = ($settingsProbe -match '/') -and ($settingsProbe -notmatch 'No activity found')
"--- system Settings app available: $hasSettings ($($settingsProbe -split "`n" | Select-Object -Last 1))"
& $adb logcat -c | Out-Null
& $adb shell am start -W -n dev.velatv.app/.MainActivity 2>&1 | Select-String -Pattern 'Status|TotalTime'
Start-Sleep -Seconds 2

# 1. Empty state (portrait -> compact layout)
$x = Dump '01-home-empty-portrait'
"--- 01 empty home (portrait): $((Texts $x) -join ' | ')"
Check 'empty state shows No playlist yet' (HasText $x 'No playlist yet')
Check 'compact top bar shows Add playlist' (HasText $x 'Add playlist')
$title = FindText $x 'Vela TV'; $add = FindText $x 'Add playlist'
$t = Center $title; $a = Center $add
"  Vela TV at ($($t[0]),$($t[1]))  Add playlist at ($($a[0]),$($a[1]))"
Check 'compact top bar: title on the left, Add playlist on the right' ($t[0] -lt 300 -and $a[0] -gt 700)

# 2. Add playlist form + typing
TapText 'Add playlist'
$x = Dump '02-add-playlist'
"--- 02 add playlist: $((Texts $x) -join ' | ')"
Check 'form shows M3U + Xtream options' ((HasText $x 'Xtream Codes') -and (HasText $x 'M3U / M3U8 URL'))
TypeInto 'Display name (optional)' 'Demo'
TypeInto 'Playlist URL (http:// or https://)' 'http://10.0.2.2:8765/playlist.m3u'
TypeInto 'XMLTV EPG URL (optional)' 'http://10.0.2.2:8765/epg.xml'
HideIme
Start-Sleep -Milliseconds 800
$x = Dump '03-add-filled'
"--- 03 filled form: $((Texts $x) -join ' | ')"
Check 'name field typed' (HasText $x 'Demo')
Check 'playlist URL typed' (HasText $x 'http://10.0.2.2:8765/playlist.m3u')
Check 'EPG URL typed' (HasText $x 'http://10.0.2.2:8765/epg.xml')

function FindSystemDialog([string]$name) {
    # Returns the permission dialog (allow/deny nodes) while it is on screen, otherwise $null.
    # First prompt: deny button id is permission_deny_button. Once Android has recorded one denial
    # the button becomes permission_deny_and_dont_ask_again_button ("DON'T ALLOW" = stop asking).
    for ($i = 0; $i -lt 6; $i++) {
        Start-Sleep -Milliseconds 600
        & $adb shell uiautomator dump /sdcard/ui.xml | Out-Null
        $p = Join-Path $out "$name.xml"
        & $adb pull /sdcard/ui.xml $p 2>$null | Out-Null
        if (-not (Test-Path $p)) { continue }
        $dx = [xml](Get-Content $p -Raw)
        $allow = $dx.SelectSingleNode('//*[@resource-id="com.android.permissioncontroller:id/permission_allow_button"]')
        if ($allow -and $allow.bounds -match '^\[\d+,\d+\]\[\d+,\d+\]$') {
            $deny = $dx.SelectSingleNode('//*[@resource-id="com.android.permissioncontroller:id/permission_deny_button" or @resource-id="com.android.permissioncontroller:id/permission_deny_and_dont_ask_again_button"]')
            if (-not $deny -or $deny.bounds -notmatch '^\[\d+,\d+\]\[\d+,\d+\]$') { continue }
            return @{ xml = $dx; allow = $allow; deny = $deny }
        }
        if (@($dx.SelectNodes('//*[@package="dev.velatv.app"]')).Count -gt 0) { return $null }
    }
    return $null
}
function TapNode($node) {
    $c = Center $node
    & $adb shell input tap $c[0] $c[1] | Out-Null
}

# 3. Save -> in-app rationale first (never the bare system prompt), then Android's dialog.
TapText 'Save playlist'
Start-Sleep -Milliseconds 1200
$x = Dump '03a-rationale'
"--- 03a rationale: $((Texts $x) -join ' | ')"
Check 'in-app rationale explains local network access before the system prompt' ((HasText $x 'Allow local network access?') -and (HasText $x 'Not now') -and (HasText $x 'Continue'))
Check 'rationale explains what Vela TV contacts and that it can be declined' (@(Texts $x | Where-Object { $_ -like 'This playlist, guide or stream is on your local network*' -and $_ -like '*only contacts the addresses you add*' }).Count -eq 1)
Check 'system permission dialog is not shown before the user chooses Continue' ($null -eq (FindSystemDialog '03a-no-system-dialog'))

# 3b. "Not now": no system prompt, Home explains the blocked state, remote sources stay usable.
TapText 'Not now'
Start-Sleep -Milliseconds 900
$x = Dump '03b-declined'
"--- 03b after Not now: $((Texts $x) -join ' | ')"
Check 'Not now dismisses the rationale without a system prompt' (-not (HasText $x 'Allow local network access?') -and $null -eq (FindSystemDialog '03b-no-system-dialog'))
Check 'Home explains that local network access is needed and offers Allow access' ((HasText $x 'Local network access needed') -and (HasText $x 'Allow access') -and -not (HasText $x 'Open settings'))
Check 'declined state says access can be declined and remote sources still work' (@(Texts $x | Where-Object { $_ -like '*Allow access so Vela TV can reach them*' }).Count -eq 1)
Check 'no channels are shown while access is declined' ((HasText $x 'Vela TV') -and -not (HasText $x 'News One') -and -not (HasText $x 'All channels (4)'))

# 3c. Allow access -> rationale again -> Continue -> Android dialog -> Deny.
TapText 'Allow access'
Start-Sleep -Milliseconds 900
$x = Dump '03c-rationale-again'
Check 'Allow access opens the permission explanation again' ((HasText $x 'Allow local network access?') -and (HasText $x 'Continue'))
TapText 'Continue'
$dlg = FindSystemDialog '03d-permission-dialog'
Check 'Continue shows the Android local network permission dialog' ($null -ne $dlg)
if ($dlg) {
    "--- permission dialog: $((Texts $dlg.xml) -join ' | ')"
    TapNode $dlg.deny
    Start-Sleep -Milliseconds 1500
}
$x = Dump '03e-after-deny'
"--- 03e after first deny: $((Texts $x) -join ' | ')"
Check 'first denial keeps the blocked state with Allow access' ((HasText $x 'Local network access needed') -and (HasText $x 'Allow access'))
Check 'first denial does not jump to Android Settings' ((ForegroundPackage) -eq 'dev.velatv.app')

# 3d. Keep declining until Android stops offering the prompt; the app must then offer Open settings
#     instead of launching the system dialog (or Settings) by itself.
$permanent = $false
for ($round = 0; $round -lt 4 -and -not $permanent; $round++) {
    if (-not (HasText (Dump 'tmp-loop') 'Allow access')) { break }
    TapText 'Allow access'
    Start-Sleep -Milliseconds 900
    if (-not (HasText (Dump 'tmp-rationale') 'Allow local network access?')) { break }
    TapText 'Continue'
    $dlg = FindSystemDialog "03f-permission-dialog-$round"
    if (-not $dlg) { break }
    TapNode $dlg.deny
    Start-Sleep -Milliseconds 1600
    if (HasText (Dump 'tmp-after-deny') 'Open settings') { $permanent = $true }
}
$x = Dump '03g-permanently-denied'
"--- 03g permanently denied: $((Texts $x) -join ' | ')"
Check 'after repeated denials Home offers Open settings instead of Allow access' ($permanent -and (HasText $x 'Local network access needed') -and (HasText $x 'Open settings') -and -not (HasText $x 'Allow access'))
Check 'permanently denied state does not jump to Settings on its own' ((ForegroundPackage) -eq 'dev.velatv.app')
Check 'permanently denied state points to Android Settings' (@(Texts $x | Where-Object { $_ -like '*Open Settings > Apps > Vela TV > Permissions*' }).Count -eq 1)

# 3e. Open settings -> system App info screen; Back without granting keeps the blocked state.
TapText 'Open settings'
Start-Sleep -Seconds 2
$fg = ForegroundPackage
$x = Dump '03h-settings'
"--- 03h foreground after Open settings: $fg  texts: $((Texts $x | Select-Object -First 6) -join ' | ')"
if ($hasSettings) {
    Check 'Open settings opens the system Settings app' ($fg -eq 'com.android.settings')
    & $adb shell input keyevent 4 | Out-Null
    Start-Sleep -Milliseconds 1300
    $x = Dump '03i-back-from-settings'
    Check 'returning from Settings without granting keeps the blocked state' ((HasText $x 'Open settings') -and (HasText $x 'Local network access needed'))
    Check 'Back from Settings returns to Vela TV' ((ForegroundPackage) -eq 'dev.velatv.app')
} else {
    $crashSoFar = ((& $adb logcat -d 'AndroidRuntime:E' '*:S' 2>&1 | Out-String).Trim())
    Check 'Open settings without a system Settings app fails gracefully (no crash, blocked state stays)' ([string]::IsNullOrWhiteSpace($crashSoFar) -and ($fg -eq 'dev.velatv.app') -and (HasText $x 'Open settings') -and (HasText $x 'Local network access needed'))
    Skip 'Open settings opens the system Settings app' 'this emulator image (aosp_atd) has no com.android.settings; verify once on a real device'
    Skip 'returning from Settings without granting keeps the blocked state' 'this emulator image (aosp_atd) has no com.android.settings; verify once on a real device'
    Skip 'Back from Settings returns to Vela TV' 'this emulator image (aosp_atd) has no com.android.settings; verify once on a real device'
}

# 3f. Grant in Settings (simulated with pm grant), leave and resume the app: ON_RESUME picks it up.
& $adb shell pm grant dev.velatv.app android.permission.ACCESS_LOCAL_NETWORK | Out-Null
& $adb shell input keyevent 3 | Out-Null
Start-Sleep -Milliseconds 900
& $adb shell am start -n dev.velatv.app/.MainActivity | Out-Null
Start-Sleep -Seconds 4
$x = Dump '04-home-channels-portrait'
"--- 04 home after save: $((Texts $x) -join ' | ')"
Check 'channels loaded from server' ((HasText $x 'News One') -and (HasText $x 'News Two') -and (HasText $x 'Sports One') -and (HasText $x 'Sports Two'))
Check 'category chips with counts' ((HasText $x 'All channels (4)') -and (HasText $x 'News (2)') -and (HasText $x 'Sports (2)'))
Check 'filter chips present' ((HasText $x '★ Favorites') -and (HasText $x 'Recent'))
Check 'now-playing line from EPG' (@(Texts $x | Where-Object { $_.StartsWith('Now: ') }).Count -ge 3)
Check 'channel without EPG falls back to category' (@(Texts $x | Where-Object { $_ -eq 'Sports' }).Count -ge 1)

# 4. Favorite toggle + filter
TapText '☆' $false 0
$x = Dump '05-fav-toggled'
$starOn = @(Texts $x | Where-Object { $_ -eq '★' }).Count
Check 'star toggles to filled' ($starOn -ge 1)
TapText '★ Favorites'
$x = Dump '06-favorites'
"--- 06 favorites filter: $((Texts $x) -join ' | ')"
Check 'favorites filter narrows list to 1' ((HasText $x '1 / 1') -and (HasText $x 'All channels (1)') -and (HasText $x 'News One') -and -not (HasText $x 'Sports Two'))
TapText 'All'

# 5. Guide screen
TapText 'Guide'
Start-Sleep -Seconds 1
$x = Dump '07-guide-portrait'
"--- 07 guide: $((Texts $x) -join ' | ')"
Check 'guide header shows playlist + cache timestamp' (@(Texts $x | Where-Object { $_ -like 'Demo*Updated*' }).Count -eq 1)
Check 'guide has Refresh and Back' ((HasText $x 'Refresh') -and (HasText $x 'Back'))
Check 'guide shows programme titles' (@(Texts $x | Where-Object { $_ -match 'Morning News|Breakfast Live|Midday Report|Afternoon Live' }).Count -ge 3)
Check 'channel without EPG shows placeholder' (HasText $x 'No programme information')

# 6. Programme detail dialog
TapText 'Breakfast Live'
$x = Dump '08-programme-dialog'
"--- 08 programme dialog: $((Texts $x) -join ' | ')"
Check 'dialog shows description' (@(Texts $x | Where-Object { $_ -like 'Live interviews*' }).Count -ge 1)
Check 'dialog shows range + duration' (@(Texts $x | Where-Object { $_ -match '\d\d:\d\d–\d\d:\d\d · 1h' }).Count -ge 1)
Check 'dialog has Watch and Close' ((HasText $x 'Watch') -and (HasText $x 'Close'))
TapText 'Close'
$x = Dump '09-guide-after-dialog'
Check 'dialog dismissed' (-not (HasText $x 'Watch'))

# 7. Manual EPG refresh (always hits the network)
TapText 'Refresh'
Start-Sleep -Seconds 3
$x = Dump '10-guide-refreshed'
Check 'guide still populated after refresh' (@(Texts $x | Where-Object { $_ -match 'Morning News|Breakfast Live|Midday Report|Afternoon Live' }).Count -ge 3)

# 8. Cache file on disk (debug only: release builds refuse run-as)
if ($canRunAs) {
    $cache = Adb shell run-as dev.velatv.app ls -l files/epg
    "--- cache dir: $cache"
    Check 'EPG cache file written' ($cache -match '\.json')
    $head = Adb shell "run-as dev.velatv.app sh -c 'head -c 160 files/epg/*.json'"
    "--- cache head: $head"
} else {
    Skip 'EPG cache file written' 'run-as unavailable on a non-debuggable build'
}

# 9. Rotate to landscape -> wide layout
& $adb shell wm user-rotation lock 1 | Out-Null
Start-Sleep -Seconds 2
TapText 'Back'   # back to home
Start-Sleep -Seconds 1
$x = Dump '11-home-landscape'
"--- 11 home (landscape): $((Texts $x) -join ' | ')"
Check 'wide layout shows playlist tab' (HasText $x 'Demo')
Check 'wide layout shows sidebar All channels' (HasText $x 'All channels')
Check 'wide layout shows visible count' (HasText $x '4 channels')
$title2 = FindText $x 'Vela TV'; $t2 = Center $title2
"  Vela TV at ($($t2[0]),$($t2[1]))"
Check 'layout switched: Vela TV moved to the wide top bar' ($t2[0] -gt 0 -and (HasText $x 'All channels'))
TapText 'Guide'
Start-Sleep -Milliseconds 800
$x = Dump '12-guide-landscape'
"--- 12 guide (landscape): $((Texts $x) -join ' | ')"
Check 'guide renders in landscape' ((HasText $x 'Refresh') -and (@(Texts $x | Where-Object { $_ -match 'Morning News|Breakfast Live|Midday Report' }).Count -ge 2))
TapText 'Back'

# 10. Player: error handling, aspect ratio, channel overlay, zapping, Back
TapText 'News One'
Start-Sleep -Seconds 3
$x = Dump '13-player-error'
"--- 13 player (stream 404s): $((Texts $x) -join ' | ')"
Check 'player overlay shows channel name' (HasText $x 'News One')
Check 'stream failure shows a readable error' ((HasText $x 'Playback failed') -and (HasText $x 'The stream server returned HTTP 404.'))
Check 'error card offers Retry and Channels' ((HasText $x 'Retry') -and (HasText $x 'Channels'))
Check 'player shows now-playing programme' (HasText $x 'Now: Morning News')
Check 'player controls show zap / ratio / channels' ((HasText $x '◀') -and (HasText $x '▶') -and (HasText $x 'Fit'))

TapText 'Retry'
Start-Sleep -Seconds 2
$x = Dump '13b-player-retry'
"--- 13b after Retry: $((Texts $x) -join ' | ')"
Check 'Retry re-requests the stream and reports the failure again' ((HasText $x 'Playback failed') -and (HasText $x 'The stream server returned HTTP 404.'))

TapText 'Fit'
Start-Sleep -Milliseconds 500
$x = Dump '13c-player-zoom'
Check 'aspect ratio button cycles Fit -> Zoom' (HasText $x 'Zoom' -and -not (HasText $x 'Fit'))
if ($canRunAs) {
    $prefs = Adb shell "run-as dev.velatv.app cat shared_prefs/vela_user_data.xml"
    "--- 13c ratio prefs: $($prefs -replace '\s+', ' ')"
    Check 'aspect ratio choice is persisted' ($prefs -match 'video_scale_mode">ZOOM<')
} else {
    Skip 'aspect ratio choice is persisted' 'run-as unavailable on a non-debuggable build (checked via cold restart below)'
}
TapText 'Zoom'
Start-Sleep -Milliseconds 500
$x = Dump '13c2-player-stretch'
Check 'aspect ratio cycles Zoom -> Stretch' (HasText $x 'Stretch')
TapText 'Stretch'
Start-Sleep -Milliseconds 500
$x = Dump '13c3-player-fit-again'
Check 'aspect ratio cycles Stretch -> Fit' (HasText $x 'Fit' -and -not (HasText $x 'Stretch'))

TapText 'Channels'
$x = Dump '13d-player-channels'
"--- 13d channel overlay: $((Texts $x) -join ' | ')"
Check 'Channels opens the in-player channel list' ((HasText $x 'Channels') -and (HasText $x 'Playing') -and (HasText $x 'Sports Two') -and (HasText $x '4'))
Check 'overlay lists all channels with now-playing info' ((HasText $x 'News One') -and (HasText $x 'Sports One') -and (HasText $x 'Now: Evening News'))
& $adb shell input keyevent 4 | Out-Null
Start-Sleep -Milliseconds 800
$x = Dump '13d2-player-overlay-closed'
Check 'Back closes the channel overlay without leaving the player' (-not (HasText $x 'Playing') -and (HasText $x 'Playback failed') -and -not (HasText $x 'Vela TV'))

TapText 'Channels'
TapText 'Sports Two'
Start-Sleep -Seconds 3
$x = Dump '13e-player-zapped'
"--- 13e after zapping to Sports Two: $((Texts $x) -join ' | ')"
Check 'tapping a channel in the overlay switches the stream' ((HasText $x 'Sports Two') -and -not (HasText $x 'News One') -and -not (HasText $x 'Playing') -and (HasText $x 'Playback failed'))
Check 'channel without EPG shows its category in the player' (HasText $x 'Sports')

TapText '▶'
Start-Sleep -Seconds 3
$x = Dump '13f-player-next'
"--- 13f after ▶ (wraps to News One): $((Texts $x) -join ' | ')"
Check 'next-channel button wraps around the list' ((HasText $x 'News One') -and -not (HasText $x 'Sports Two') -and (HasText $x 'Now: Morning News'))

& $adb shell input keyevent 166 | Out-Null   # KEYCODE_CHANNEL_UP
Start-Sleep -Seconds 3
$x = Dump '13g-player-key-up'
"--- 13g after CHANNEL_UP key: $((Texts $x) -join ' | ')"
Check 'TV remote CHANNEL_UP zaps to the next channel' ((HasText $x 'News Two') -and -not (HasText $x 'News One') -and (HasText $x 'Now: Midday Report'))

& $adb shell input keyevent 167 | Out-Null   # KEYCODE_CHANNEL_DOWN
Start-Sleep -Seconds 3
$x = Dump '13h-player-key-down'
"--- 13h after CHANNEL_DOWN key: $((Texts $x) -join ' | ')"
Check 'TV remote CHANNEL_DOWN zaps back' ((HasText $x 'News One') -and -not (HasText $x 'News Two'))

& $adb shell input keyevent 4 | Out-Null
Start-Sleep -Seconds 1
$x = Dump '14-home-after-player'
Check 'Back from player returns home' (HasText $x 'Vela TV')

# 11. Back to portrait
& $adb shell wm user-rotation lock 0 | Out-Null
Start-Sleep -Seconds 2
$x = Dump '15-home-portrait-again'
$title3 = FindText $x 'Vela TV'; $t3 = Center $title3
"--- 15 back in portrait: Vela TV at ($($t3[0]),$($t3[1]))"
Check 'rotating back restores compact layout' (@(Texts $x | Where-Object { $_ -eq 'Demo' }).Count -eq 0)

# 11b. Compact (phone portrait) player + channel sheet
TapText 'News One'
Start-Sleep -Seconds 3
$x = Dump '16-player-portrait'
"--- 16 player (portrait): $((Texts $x) -join ' | ')"
Check 'portrait player shows info, controls and error card' ((HasText $x 'News One') -and (HasText $x 'Now: Morning News') -and (HasText $x '◀') -and (HasText $x '▶') -and (HasText $x 'Fit') -and (HasText $x 'Channels') -and (HasText $x 'Playback failed'))
TapText 'Channels'
$x = Dump '17-player-channels-portrait'
"--- 17 channel sheet (portrait): $((Texts $x) -join ' | ')"
Check 'portrait channel sheet lists channels with Playing marker' ((HasText $x 'Channels') -and (HasText $x 'Playing') -and (HasText $x 'Sports Two') -and (HasText $x 'Now: Midday Report'))
TapText 'Sports One'
Start-Sleep -Seconds 3
$x = Dump '18-player-portrait-switched'
"--- 18 after tapping Sports One: $((Texts $x) -join ' | ')"
Check 'portrait sheet switches channel' ((HasText $x 'Sports One') -and -not (HasText $x 'Playing') -and (HasText $x 'Playback failed'))
& $adb shell input keyevent 4 | Out-Null
Start-Sleep -Seconds 1
$x = Dump '19-home-portrait-after-player'
Check 'Back from portrait player returns home' (HasText $x 'Vela TV')

# 12. Legal screen: Privacy Policy + Terms & Conditions bundled in the APK and rendered natively
TapText 'Legal'
Start-Sleep -Milliseconds 900
$x = Dump '20-legal-privacy-top'
"--- 20 legal (top): $((Texts $x | Select-Object -First 8) -join ' | ')"
Check 'top bar opens the Legal screen with Privacy Policy and Terms & Conditions chips' ((HasText $x 'Legal') -and (HasText $x 'Back') -and (HasText $x 'Privacy Policy') -and (HasText $x 'Terms & Conditions'))
Check 'Privacy Policy opens at the top with the generated policy text' (@(Texts $x | Where-Object { $_ -like 'This privacy policy applies to the Vela TV app*' }).Count -eq 1)
Check 'Privacy Policy shows no raw Markdown syntax at the top' (-not (HasRawMarkdown $x))

$x = ScrollToText 'This privacy policy is effective as of 2026-12-22'
Check 'Privacy Policy states its effective date' (HasText $x 'This privacy policy is effective as of 2026-12-22')
Check 'generator divider and text render without raw Markdown' (-not (HasRawMarkdown $x))

$x = ScrollToText 'Additional Disclosures for Vela TV'
Check 'Privacy Policy contains the Vela TV addendum heading' (HasText $x 'Additional Disclosures for Vela TV')
$x = ScrollToText 'Information stored only on your device'
$headingSeen = HasText $x 'Information stored only on your device'
$x = ScrollToText 'kept by the Android Keystore'
"--- 20b privacy addendum: $((Texts $x | Select-Object -First 10) -join ' | ')"
Check 'privacy addendum describes what is stored on the device' $headingSeen
Check 'privacy addendum explains on-device Keystore-encrypted storage' (@(Texts $x | Where-Object { $_ -like '*kept by the Android Keystore*' }).Count -ge 1)

$x = ScrollToText 'Effective date: 2026-12-22. Contact: contact@netrostack.com.'
Check 'privacy addendum ends with the effective date and contact email' (@(Texts $x | Where-Object { $_ -like 'Effective date: 2026-12-22. Contact: contact@netrostack.com.*' }).Count -eq 1)
Check 'privacy addendum bullets render bold/code without raw Markdown' (-not (HasRawMarkdown $x))
$x = ScrollToText 'App Privacy Policy Generator'
Check 'generator attribution line is rendered as text, not raw Markdown' ((HasText $x 'App Privacy Policy Generator' $true) -and -not (HasRawMarkdown $x))

# Switch to Terms & Conditions: must start at the top again.
TapText 'Terms & Conditions'
Start-Sleep -Milliseconds 900
$x = Dump '21-legal-terms-top'
"--- 21 legal (terms, top): $((Texts $x | Select-Object -First 8) -join ' | ')"
Check 'Terms & Conditions chip switches document and starts at the top' (@(Texts $x | Where-Object { $_ -like 'These terms and conditions apply to the Vela TV app*' }).Count -eq 1)
Check 'terms top shows no raw Markdown syntax' (-not (HasRawMarkdown $x))

$x = ScrollToText 'Additional Terms for Vela TV' 40
Check 'Terms & Conditions contains the Vela TV addendum heading' (HasText $x 'Additional Terms for Vela TV')
$x = ScrollToText 'Vela TV is a player only' 40
"--- 21b terms addendum: $((Texts $x | Select-Object -First 10) -join ' | ')"
Check 'terms addendum explains that Vela TV is a player only' (@(Texts $x | Where-Object { $_ -like 'Vela TV is a media player.*' }).Count -eq 1)
$x = ScrollToText 'no in-app purchases' 40
Check 'terms addendum states the app is free with no in-app purchases' (@(Texts $x | Where-Object { $_ -like '*free, contains no advertising and has no in-app purchases*' }).Count -eq 1)
$x = ScrollToText 'Effective date: 2026-12-22. Contact: contact@netrostack.com.' 40
Check 'terms addendum ends with the effective date and contact email' (HasText $x 'Effective date: 2026-12-22. Contact: contact@netrostack.com.' $true)
Check 'terms addendum renders without raw Markdown' (-not (HasRawMarkdown $x))

TapText 'Back'
Start-Sleep -Milliseconds 900
$x = Dump '22-home-after-legal'
Check 'Back from Legal returns Home' ((HasText $x 'Vela TV') -and (HasText $x 'All channels (4)'))

# 13. Secure local storage: playlists, favourites and recents are Keystore ciphertext on disk (debug only)
if ($canRunAs) {
    & $adb shell am force-stop dev.velatv.app | Out-Null
    Start-Sleep -Milliseconds 900
    $pl = Adb shell "run-as dev.velatv.app cat shared_prefs/vela_playlists.xml"
    $ud = Adb shell "run-as dev.velatv.app cat shared_prefs/vela_user_data.xml"
    "--- 23 vela_playlists.xml: $($pl -replace '\s+', ' ')"
    "--- 23 vela_user_data.xml: $($ud -replace '\s+', ' ')"
    Check 'playlist prefs hold AES-GCM ciphertext (v1:iv:ct)' ($pl -match '<string name="playlists">v1:[A-Za-z0-9+/=]+:[A-Za-z0-9+/=]+</string>')
    Check 'playlist prefs leak no plaintext name, URL, guide URL or credentials' (($pl -notmatch 'Demo') -and ($pl -notmatch '10\.0\.2\.2') -and ($pl -notmatch 'playlist\.m3u') -and ($pl -notmatch 'epg\.xml') -and ($pl -notmatch 'http'))
    Check 'favourites are sealed as ciphertext' ($ud -match '<string name="favorites">v1:[A-Za-z0-9+/=]+:[A-Za-z0-9+/=]+</string>')
    Check 'recents are sealed as ciphertext' ($ud -match '<string name="recents">v1:[A-Za-z0-9+/=]+:[A-Za-z0-9+/=]+</string>')
    Check 'user data prefs leak no plaintext stream URLs' (($ud -notmatch '10\.0\.2\.2') -and ($ud -notmatch 'stream\d\.m3u8') -and ($ud -notmatch 'http'))
    Check 'aspect ratio preference stays a readable value' ($ud -match '<string name="video_scale_mode">FIT</string>')
    & $adb shell am start -n dev.velatv.app/.MainActivity | Out-Null
    Start-Sleep -Seconds 3
} else {
    Skip 'secure storage prefs inspection' 'run-as unavailable on a non-debuggable build'
}

# 14. Cold restart: playlist, guide, favourites, recents and aspect mode survive force-stop
TapText 'News One'
Start-Sleep -Seconds 3
TapText 'Fit'
Start-Sleep -Milliseconds 600
$x = Dump '24-player-zoom-before-restart'
Check 'aspect mode set to Zoom before restart' (HasText $x 'Zoom' -and -not (HasText $x 'Fit'))
& $adb shell input keyevent 4 | Out-Null
Start-Sleep -Milliseconds 900
& $adb shell am force-stop dev.velatv.app | Out-Null
Start-Sleep -Milliseconds 1200
& $adb shell am start -W -n dev.velatv.app/.MainActivity 2>&1 | Select-String -Pattern 'Status|TotalTime'
Start-Sleep -Seconds 4
$x = Dump '25-home-after-cold-restart'
"--- 25 home after cold restart: $((Texts $x | Select-Object -First 14) -join ' | ')"
Check 'playlist is restored after a cold restart' ((HasText $x 'All channels (4)') -and (HasText $x 'News One') -and (HasText $x 'Sports Two'))
Check 'guide (now/next) is restored from the disk cache after restart' (@(Texts $x | Where-Object { $_.StartsWith('Now: ') }).Count -ge 3)
Check 'favourite survives a cold restart' (@(Texts $x | Where-Object { $_ -eq '★' }).Count -ge 1)
TapText '★ Favorites'
$x = Dump '26-favorites-after-restart'
Check 'favorites filter after restart shows the saved channel' ((HasText $x 'All channels (1)') -and (HasText $x 'News One') -and -not (HasText $x 'Sports Two'))
TapText 'All'
TapText 'Recent'
$x = Dump '27-recents-after-restart'
"--- 27 recents after restart: $((Texts $x) -join ' | ')"
Check 'recently watched channels survive a cold restart' ((HasText $x 'News One') -and (HasText $x 'Sports One'))
TapText 'All'
TapText 'Sports One'
Start-Sleep -Seconds 3
$x = Dump '28-player-aspect-after-restart'
"--- 28 player after restart: $((Texts $x | Select-Object -First 8) -join ' | ')"
Check 'aspect ratio (Zoom) survives a cold restart' ((HasText $x 'Sports One') -and (HasText $x 'Zoom') -and -not (HasText $x 'Fit'))
TapText 'Zoom'
Start-Sleep -Milliseconds 500
$x = Dump '28b-player-stretch-after-restart'
Check 'aspect ratio button still cycles after restoring the saved mode' (HasText $x 'Stretch')
TapText 'Stretch'
Start-Sleep -Milliseconds 500
TapText 'Fit'
Start-Sleep -Milliseconds 500
& $adb shell input keyevent 4 | Out-Null
Start-Sleep -Milliseconds 900
$x = Dump '29-home-final'
Check 'Back from the player returns Home after restart' ((HasText $x 'Vela TV') -and (HasText $x 'All channels (4)'))

# 15. Crash check
"--- crashes (AndroidRuntime:E) ---"
$crash = ((& $adb logcat -d 'AndroidRuntime:E' '*:S' 2>&1 | Out-String).Trim())
if ($crash) { $crash } else { "(none)" }
Check 'no AndroidRuntime crashes' ([string]::IsNullOrWhiteSpace($crash))

"=== RESULT: failures=$($script:failures) skipped=$($script:skipped) ==="
