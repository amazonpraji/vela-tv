# Review notes for the Google Play reviewer — Vela TV 1.0.0

Paste the text below into Play Console → **App content → App access** (or the review notes field
of the release). It gives the reviewer everything needed to exercise the app without a paid IPTV
subscription.

---

**Vela TV is a free, ad-free IPTV player. There is no login, no account, no subscription and no
in-app purchase. Every feature is available immediately.**

Vela TV ships without channels or playlists; the user supplies their own M3U/M3U8 URL or Xtream
Codes account. To review playback and the programme guide, add the public test playlist below.

**Test playlist (public HLS test stream, no credentials):**

```
#EXTM3U
#EXTINF:-1 group-title="Test",Mux Test Stream
https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8
```

(Save these three lines as a `.m3u` file on any HTTPS host and paste its URL, or use any M3U URL
you prefer. The stream is the public HLS test stream from the open-source `mux/test-streams`
project. For Xtream Codes use the **Xtream Codes** tab: server URL, username, password. The TV
guide needs an XMLTV EPG URL on the playlist or an Xtream provider; without one, channels show
their category instead of now/next information and the Guide screen shows "No programme
information".)

### How to reach each feature

1. **Add a playlist** — first launch → **Add playlist** → choose **M3U / M3U8 URL** → Display name
   (optional), Playlist URL, XMLTV EPG URL (optional) → **Save playlist**.
2. **Local network access (Android 17+)** — if the playlist, guide or stream points to a device
   on the local network (private IP like 192.168.x.x / 10.x.x.x), Vela TV first shows an in-app
   explanation ("Allow local network access?"). **Continue** shows Android's permission dialog;
   **Not now** declines and keeps remote sources working. If Android later stops offering the
   prompt, Home offers **Open settings**. Remote `https://` playlists such as the test playlist do
   not need this permission.
3. **Channel browser** — Home lists channels by category with search, **★ Favorites**, **Recent**
   and **All channels**. Star a channel to add it to favourites. TV/tablet screens get the wide
   layout (playlist tabs, category sidebar); phones get the compact portrait layout.
4. **TV guide** — **Guide** (top bar, once a playlist is loaded). Shows per-channel programmes with
   the current programme highlighted. Tap or long-press a programme to open its detail dialog
   (time range, duration, description, **Watch** / **Close**). **Refresh** re-downloads the guide;
   otherwise guides are cached for 12 hours.
5. **Player** — tap a channel. Overlay shows channel name and now/next programme. **Fit / Zoom /
   Stretch** cycles the aspect ratio (remembered). **Channels** opens the in-player channel list;
   **◀ / ▶**, the TV remote's channel-up/down keys, and the media next/previous keys zap between
   channels. Failed streams show a readable error with **Retry** and **Channels**. Back closes the
   channel list first, then leaves the player.
6. **Legal** — Home top bar → **Legal** → **Privacy Policy** / **Terms & Conditions** (bundled in
   the app, no network needed).

### Permissions

- **Internet / network state** — load the playlists, guides, logos and streams the user adds.
- **Wake lock (library-declared)** — `WAKE_LOCK` is merged from `androidx.media3:media3-exoplayer`;
  Vela TV does not enable ExoPlayer's wake mode (the player screen keeps the display on with
  `keepScreenOn` while it is open).
- **Local network access (`ACCESS_LOCAL_NETWORK`, Android 17+)** — only requested when a source
  the user added is on their LAN (e.g. a NAS or local TV server). Core use case: playlists and
  streams self-hosted on the user's own network. Vela TV contacts only URLs typed by the user and
  never scans the network. Declining keeps every remote source working.
- No location, storage, camera, microphone, contacts or advertising-ID permissions. No ads, no
  analytics, no crash SDK, no developer-operated server.

### Notes for testing

- If your network blocks the public test stream, playback will show "Playback failed" with the
  HTTP status and a **Retry** button; the error card is the expected failure UI for unreachable
  streams.
- Data stays on the device: clearing app storage or uninstalling removes everything. Backup is
  disabled.
- Contact for review questions: the developer e-mail on the Play listing.
