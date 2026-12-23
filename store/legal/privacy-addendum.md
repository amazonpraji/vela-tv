# Additional Disclosures for Vela TV

This section supplements the Privacy Policy above and describes what the Vela TV Android app does on your device. If there is any conflict between this section and the sections above, this section controls for Vela TV.

## Who we are

Vela TV is a free, ad-free IPTV player published by {{developerName}} ("we", "us"). Vela TV does not operate any channel catalogues, streaming servers, analytics services, advertising networks or user accounts.

## Information stored only on your device

Vela TV works without an account. The app stores the following information locally on your device so that it can work:

- the playlists you add: display name, type, M3U URL, XMLTV EPG URL, and, for Xtream Codes accounts, the server address, username and password you enter;
- your favourite channels, recently watched channels and the selected video aspect ratio, which are derived from the stream addresses in your playlists;
- the programme guide (EPG) downloaded from the guide URL you configure, cached so it does not have to be downloaded every time; it is refreshed from the network when it is older than 12 hours or when you tap Refresh.

Playlist details, Xtream credentials, favourites and recent channels are encrypted with a key that is generated in and kept by the Android Keystore and cannot be exported from the device. Guide cache files contain only programme titles, times and descriptions. We do not receive, see or store any of this information on our own servers. It stays on your device until you clear the app's storage or uninstall the app.

## Network connections and third parties

Vela TV connects to the internet only to load the sources you configure: your playlist URL, your guide (XMLTV) URL and the programme streams and channel logos referenced by that playlist. Those requests go directly from your device to the servers you chose. The operators of those servers may receive technical information such as your IP address, your device's user agent, and any username, password or token contained in the addresses you entered, and they handle that information under their own privacy policies. We do not operate those servers and do not receive any of that information.

Vela TV contains no advertising, no analytics, no crash reporting, no tracking and no social-login SDKs. It uses open-source libraries (AndroidX Media3/ExoPlayer, OkHttp and Coil) only to play media, download your sources and display channel logos; these libraries do not send information to us.

Some IPTV providers use unencrypted HTTP connections. If you enter an `http://` address, that traffic is not encrypted in transit and can be read or modified by others on the network. Prefer `https://` sources from providers you trust.

## Permissions and your choices

- **Internet access** (`INTERNET`, `ACCESS_NETWORK_STATE`): required to download the playlists, guides, logos and streams you configure.
- **Local network access** (`ACCESS_LOCAL_NETWORK` on Android 17 and later): requested only when a playlist, guide or stream you add points to a device on your own local network, for example a NAS, router or TV server. You can decline; remote sources keep working, and you can grant or revoke the permission at any time in Android Settings. Vela TV only contacts the addresses contained in your playlists.

## Children

Vela TV ships no channels or content and is not directed at children. Because all content comes from playlists that users add themselves, parents and guardians should decide whether a playlist is suitable for their household.

## Your rights and data deletion

We do not hold any personal data about you, so there is nothing for us to export, correct or delete on our side. You can erase all data Vela TV stores on your device at any time by clearing the app's storage in Android Settings (Settings > Apps > Vela TV > Storage > Clear storage) or by uninstalling the app. Uninstalling the app also destroys the Android Keystore key used to encrypt your playlist details.

## Changes to this policy

We may update this policy when the app changes. The current version is always available inside the app under Legal and at the public URL listed on Vela TV's Google Play listing. The effective date shows when it last changed.

Effective date: {{effectiveDate}}. Contact: {{contactEmail}}.
