![banner](fastlane/metadata/android/en-US/images/featureGraphic.png)

# mpvExtended

> **This is a modified copy of [marlboro-advance/mpvEx](https://github.com/marlboro-advance/mpvEx).**
> It is based on commit `f4ea63e` (October 24, 2026) and **the source files have been changed**.
> The original code is Apache License 2.0, see [LICENSE](LICENSE); the upstream project
> supplies no NOTICE file, so there was none to carry over. The original project name,
> icon and store listing are the upstream authors', and this copy is not published
> anywhere or offered for download.

## What is different from upstream

Every change below is its own commit, so the history shows exactly what moved. The
defects and their file/line references come from a code review of `f4ea63e`. Nothing
here was verified on a device: this copy compiles, but no one has run it on a phone.

Player fixes:

| Commit | Defect |
| --- | --- |
| `fix(player): keep the current video when the notification opens the player` | The notification opened the player with an empty intent, and `onNewIntent` renamed the video "Unknown Video" and moved the resume position to that key. |
| `fix(player): stop blocking the main thread when leaving the player` | `onPause` ran a blocking database read and write on the main thread, `onDestroy` blocked again waiting for it, and `cleanupMPV` called `Thread.sleep(100)` on the main thread. |
| `fix(player): copy fonts off the main thread when the player opens` | Opening the player listed the user's MPV folder and copied every font file on the main thread before the first frame. |
| `fix(player): grab the notification thumbnail off the main thread` | `MPVLib.grabThumbnail(1080)` ran on the main thread as the file loaded. |
| `fix(player): keep audio focus and resume after a phone call` | A temporary focus loss paused playback, `pause()` abandoned the focus, and the resume callback was thrown away, so playback never came back. |
| `fix(player): stop polling the position at 24fps while paused` | A 42ms `time-pos` poll ran on the main thread for the whole life of the player, including while paused and in the background. |
| `fix(player): coalesce absolute seeks from the seek bar` | Dragging the seek bar sent an exact absolute seek to the engine on every frame. Relative seeks were already coalesced. |

Manifest and storage fixes:

| Commit | Defect |
| --- | --- |
| `fix(manifest): stop exporting the media scan receiver` | `MediaScanReceiver` was exported with no permission, so any app could make the library refresh. Note: a non-exported receiver no longer receives media scanner broadcasts sent by other apps or the system scanner, so the automatic refresh on external scans stops working; pull to refresh still does. |
| `fix(manifest): disable Android backup of the app data` | The app opted into Android cloud backup while network share passwords are stored as plain text. |
| `fix(database): stop silently wiping the database when a migration is missing` | `fallbackToDestructiveMigration(true)` deleted the whole database, including watch progress, playlists and saved network shares, whenever a migration was missing. A missing migration now fails loudly instead. |

Second round, after a second review of the same commit (`f4ea63e`):

| Commit | Defect |
| --- | --- |
| `fix(player): save playback state under the identifier it was read for` | The save ran on a background thread and read `mediaIdentifier` there, so a playlist step wrote the old video's position, speed, subtitles and zoom under the new video's key. |
| `fix(player): stop the header parser crashing and skipping a header` | A `headers` array holding only `User-Agent` was read as `headers[1]` and crashed the open, and the parser always dropped the first pair, so the first non-User-Agent header was never applied. |
| `fix(player): stop the sleep timer running one second past zero` | The countdown slept a full second after showing zero, so playback stopped late. |
| `fix(player): remove the unused wasPlayingBeforePause flag` | Written in `onPause`, read nowhere: dead code that implied a resume feature that does not exist. |
| `fix(player): tell the user when a file fails to open` | `MPV_EVENT_END_FILE` was not handled, so a failed open left a black screen with no message. |
| `fix(player): label the notification buttons for what they do` | The notification's Previous and Next buttons seek 10 seconds; they were labelled Previous and Next. |
| `fix(player): use the same sub-ass-override at startup as after a file loads` | `MPVView` started at `no` while `PlayerActivity` applies `scale` or `force` after every load, so the first ASS subtitle rendered at the wrong size. |

Third round, from the same review list:

| Commit | Defect |
| --- | --- |
| `fix(player): save the position every 15 seconds while playing` | The only saves were on pause and on destroy. Swiping the app away calls `Process.killProcess`, so everything since the last pause was lost. The kill is untouched; the loss window is now at most 15 seconds. |
| `fix(network): encrypt saved share passwords and migrate the plain ones` | SMB, FTP and WebDAV passwords sat in the database as plain text. They are now AES/GCM ciphertext with the key in the Android keystore, and `MIGRATION_9_10` encrypts the values already stored (database version 8 to 10). |
| `fix(player): resume playback when a second finger cancels a seek` | A second finger cancelled the seek but left playback paused, with nothing on screen to explain it. |
| `fix(player): keep the buffering spinner visible while the controls are hidden` | The spinner was drawn inside the controls overlay, so a stalled stream looked like a frozen picture. |
| `fix(player): keep subtitle state and the brightness write off the hot path` | The external subtitle list and the mpv-path map were plain collections written from `Dispatchers.IO` and read on the main thread, and remembering brightness wrote the preference on every finger move. |
| `fix(share): stop exposing the whole filesystem through FileProvider` | `provider_paths.xml` declared a `root-path` of `.`, so any app holding a share URI could read anything the app can read. It now covers `/storage` only. |
| `fix(player): skip a deleted file in the direction playback is moving` | Skipping always jumped forward, so going back past a deleted file landed after the current one, and the skip recursed. |

Fourth round, from the same review list:

| Commit | Defect |
| --- | --- |
| `fix(player): take each playlist item's identity from its own uri` | The duration write and the media identifier fallback both read the launch intent, which only describes the first item, so a later item was identified by the first one's uri. |
| `fix(player): apply the launch position only to the item it belongs to` | The position in the launch intent was written to mpv on every load, so stepping through a playlist jumped each item to where the first one was opened. |
| `fix(player): stop a title update resetting the view and the subtitles` | `setMediaTitle` cleared the external subtitle list and pushed the saved aspect, zoom and pan back over the view whenever the stream reported a new title. |
| `fix(player): wait for the external subtitles before restoring the track id` | The saved subtitle and audio track ids were applied while the external subtitles were still being added asynchronously, so the id pointed at a track mpv had not registered yet. |
| `fix(app): scan the library once instead of on every launch` | A full storage scan ran on every start. It now runs once after install; MediaStore keeps itself current afterwards. |
| `fix(player): resolve playlist display names off the main thread` | Every step queried MediaStore for the item's display name on the main thread. The names are resolved in the background and cached. |
| `fix(player): scope the launch extras to the items they describe` | The subtitle list from the launch intent was added to every playlist item, so the first video's subtitles landed on the rest. It now applies to the launched item only. The headers still apply across the playlist, but not to an item from a different host. |

### The riskier changes

These are separate commits because a wrong call here is worse than the defect:

- `fix(player): keep only one media session active` - the activity and the playback
  service each created a MediaSession. The service session is the one that survives
  background playback, so the activity's is now created but left inactive. The risk:
  anything that relied on the activity's session (Android Auto and Wear paths are the
  candidates) now gets the service session instead, and that was not tested on a device.
- `fix(network): encrypt saved share passwords and migrate the plain ones` - the
  database version moved from 8 to 10 to add `MIGRATION_9_10`, which rewrites the stored
  passwords in place. Two things to know. The key lives in the Android keystore, so a
  database restored to another device cannot decrypt its old passwords; the app hands
  back the stored value in that case, so the share fails to connect instead of crashing.
  And the migration was not run against a real pre-upgrade database here, because that
  needs a device or an emulator.
- `fix(player): shut down the native player when the activity is destroyed` - the
  engine used to be released only when the activity was finishing, so a destroy
  without finishing leaked it. The engine is now released unless playback genuinely
  continues without the activity. The risk: the check that decides this
  (`serviceBound && !isFinishing`) is a judgement call about when background playback
  is really running, and getting it wrong either kills background audio or keeps the
  leak.

### Not changed

- `MediaPlaybackService.onTaskRemoved` still calls `Process.killProcess(myPid())` when
  the app is swiped away. That behaviour looks deliberate and is left alone; the lost
  progress it caused is handled by the periodic save instead.
- The network security config still trusts user certificates.
- The `user-data` and `mpvex` script properties that nothing reads are still there.
  Wiring them up would add behaviour nobody asked for; deleting them would change a
  script API. Both are for you to decide.

### Build

Built with JDK 17, Android SDK platform 37.0 and build-tools 37.0.0:

```
./gradlew :app:assembleStandardDebug
```

A built copy of this APK is committed under `apk/` so it can be downloaded without a
build machine. It is a build output, not source, and can be deleted without affecting
the code.

The debug APK uses the application id `app.marlboroadvance.mpvex.debug`, so it installs
next to an existing mpvExtended install instead of replacing it. It is debug-signed,
not release-signed, and it is not the same package as the Play Store version.

[![Google Play](https://img.shields.io/badge/Google_Play-Install-414141?logo=google-play&logoColor=white)](https://play.google.com/store/apps/details?id=app.adityanarvekar.mpvex&pli=1)
[![GitHub release (latest SemVer)](https://img.shields.io/github/v/release/marlboro-advance/mpvex.svg?logo=github&label=GitHub&cacheSeconds=3600)](https://github.com/marlboro-advance/mpvex/releases/latest)
[![GitHub all releases](https://img.shields.io/github/downloads/marlboro-advance/mpvex/total?logo=github&cacheSeconds=3600)](https://github.com/marlboro-advance/mpvex/releases/latest)
[![Privacy Policy](https://img.shields.io/badge/Privacy%20Policy-View-brightgreen?logo=shield)](https://marlboro-advance.github.io/mpvEx/privacy-policy.html)


**mpvExtended is a fork of [mpv-android](https://github.com/mpv-android/mpv-android), built on the libmpv library. It aims
to combine the powerful features of mpv with an easy to use interface and additional
features.**

- Simpler and Easier to Use UI
- Material3 Expressive Design
- Advanced Configuration and Scripting
- Enhanced Playback Features
- Picture-in-Picture (PiP)
- Background Playback
- High-Quality Rendering
- Network Streaming
- File Management
- Completely free and open source and without any ads or excessive permissions
- Media picker with tree and folder view modes
- External Subtitle support
- Zoom gesture
- External Audio support
- Search Functionality
- SMB/FTP/WebDAV support
- Custom Playlist management support

**This project is still in development and is expected to have bugs. Please report any bugs you find in
the [Issues](https://github.com/marlboro-advance/mpvEx/issues) section.**

---

## Installation

### Stable Release
Download the latest stable version from [Google Play](https://play.google.com/store/apps/details?id=app.adityanarvekar.mpvex&pli=1) or the [GitHub releases page](https://github.com/marlboro-advance/mpvEx/releases).

[![Download Release](https://img.shields.io/badge/Download-Release-blue?style=for-the-badge)](https://github.com/marlboro-advance/mpvEx/releases)

Or you can get the stable releases here

[<img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="75" alt="Get it on Google Play">](https://play.google.com/store/apps/details?id=app.adityanarvekar.mpvex&pli=1)
[<img src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroidButtonGreyBorder_nofont.png" height="50" alt="Get it at IzzyOnDroid">](https://apt.izzysoft.de/packages/app.marlboroadvance.mpvex)

### Preview Builds
For testing purposes only

[![Download Preview Builds](https://img.shields.io/badge/Download-Preview%20Builds-red?style=for-the-badge)](https://marlboro-advance.github.io/mpvEx/)

---

## Showcase
<div class="image-row" align="center">
  <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/player.png" width="98%" />
</div>

<div class="image-row" align="center" justify-content="space-between">
  <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/folderscreen.png" width="23.5%"/>
  <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/videoscreen.png" width="23.5%"/>
  <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/about.png" width="23.5%"/>
  <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/pip.png" width="23.5%"/>
</div>

<div class="image-row" align="center">
  <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/framenavigation.png" width="48.5%" />
  <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/chapters.png" width="48.5%" />
</div>

---

## Building

### Prerequisites

- JDK 17
- Android SDK with build tools 34.0.0+
- Git (for version information in builds)

### APK Variants

The app generates multiple APK variants for different CPU architectures:

- **universal**: Works on all devices (larger size)
- **arm64-v8a**: Modern 64-bit ARM devices (recommended for most users)
- **armeabi-v7a**: Older 32-bit ARM devices
- **x86**: Intel/AMD 32-bit devices
- **x86_64**: Intel/AMD 64-bit devices

---

## Releases

### Setting Up Release Signing

To enable automatic signing for release builds in GitHub Actions, you need to configure the
following secrets in your GitHub repository:

1. Navigate to your repository on GitHub
2. Go to **Settings** → **Secrets and variables** → **Actions**
3. Add the following repository secrets:

| Secret Name              | Description                                          |
|--------------------------|------------------------------------------------------|
| `SIGNING_KEYSTORE`       | Base64-encoded keystore file (`.jks` or `.keystore`) |
| `SIGNING_KEY_ALIAS`      | The alias name used when creating the keystore       |
| `SIGNING_STORE_PASSWORD` | Password for the keystore file                       |
| `KEY_PASSWORD`           | Password for the key (can be same as store password) |

#### Encoding Your Keystore

To encode your keystore file to base64:

**Linux/macOS:**

```bash
base64 -i your-keystore.jks | tr -d '\n' > keystore.txt
```

**Windows (PowerShell):**

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("your-keystore.jks")) | Out-File -FilePath keystore.txt -NoNewline
```

Copy the contents of `keystore.txt` and paste it as the value for the `SIGNING_KEYSTORE` secret.

### Creating a Release

1. Update `versionCode` and `versionName` in `app/build.gradle.kts`
2. Commit the changes
3. Create and push a tag:
   ```bash
   git tag -a v1.0.0 -m "Release version 1.0.0"
   git push origin v1.0.0
   ```
4. GitHub Actions will automatically build, sign, and create a draft release

### Creating a Preview Release

1. Create and push a preview tag:
   ```bash
   git tag -a v1.0.0-preview.1 -m "Preview release"
   git push origin v1.0.0-preview.1
   ```
2. GitHub Actions will create a pre-release automatically

---

## Acknowledgments

- [mpv-android](https://github.com/mpv-android)
- [mpvKt](https://github.com/abdallahmehiz/mpvKt)
- [Next player](https://github.com/anilbeesetti/nextplayer)
- [Gramophone](https://github.com/FoedusProgramme/Gramophone)

---

## Support the Project <img src="https://raw.githubusercontent.com/Tarikul-Islam-Anik/Animated-Fluent-Emojis/master/Emojis/Smilies/Heart%20with%20Ribbon.png" alt="Heart with Ribbon" width="25" height="25" />

If you find mpvExtended useful, consider supporting the development:

[![UPI](https://img.shields.io/badge/UPI-aadiinarvekar@upi-blue?style=for-the-badge&logo=google-pay&logoColor=white)](upi://pay?pa=aadiinarvekar@upi)

---
## Star History <img src="https://raw.githubusercontent.com/Tarikul-Islam-Anik/Animated-Fluent-Emojis/master/Emojis/Travel%20and%20places/Star.png" alt="Star" width="25" height="25" />

<a href="https://www.star-history.com/#marlboro-advance/mpvEx&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=marlboro-advance/mpvEx&type=date&theme=dark&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=marlboro-advance/mpvEx&type=date&legend=top-left" />
   <img alt="Star History Chart" src="https://api.star-history.com/svg?repos=marlboro-advance/mpvEx&type=date&legend=top-left" />
 </picture>
</a>
