<div align="center">

<img src="assets/branding/lunera-logo.svg" alt="Lunera logo" width="112" height="112">

# Lunera

**Local music for Android.**

Your songs, folders, lyrics and playback controls in one place.

<a href="https://github.com/Grimmoir-Organization/Lunera/releases"><img src="https://img.shields.io/badge/Download-APK-DC143C?style=for-the-badge&amp;logo=android&amp;logoColor=white" alt="Download Lunera"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL_v3.0-24292F?style=for-the-badge" alt="GPL v3.0"></a>

A **Grimmoir Organization** project.

[Downloads](#downloads) · [Screenshots](#screenshots) · [Features](#features) · [Build](#build) · [Support](#support)

</div>

---

## About

Lunera is a local Android music player. Browse your music folders, search for a song, manage your queue, read lyrics and set a sleep timer. This repository contains the regular application's source, documentation and release history.

[Lunera Lite](https://github.com/Grimmoir-Organization/Lunera-Lite) is a separately planned edition for older Android devices. Its features are still being selected.

## Downloads

**[Open Lunera releases →](https://github.com/Grimmoir-Organization/Lunera/releases)**

| Edition | Version prepared here | Android support |
| --- | --- | --- |
| Regular Lunera | 2.0.0 full test build (20001) | Android 8.0 and newer, arm64 or x86_64 |

The public stable release remains 1.8.3. This branch keeps the full Lunera player and uses the Convx 2.0.5 shuffle policy. It includes Lunera’s custom audio controls, lyrics, artwork, local playlists and widgets. The 2026 signing certificate differs from the one used for 1.8.3. Back up app data before uninstalling an older build.

## One offline library

- Pick **Music folders** during setup or in Settings → Library. Selected roots include their subfolders.
- Open **Folders in All Songs** to leave individual folders out of the combined list. Every scanned folder is included by default. Include all resets the filter.
- For example, scan Music, Albums and Podcasts, then uncheck Podcasts in the second setting. Play or shuffle Podcasts from Folders to queue only its tracks. All Songs queues only Music and Albums. Changing the filter leaves the current queue alone until you choose another list.
- Focus Song locates the current or last-played song. If the song is outside All Songs, the control opens its folder. Search, favorites and local listening history still cover the scanned library.
- Play starts a history entry. Pause and resume update listening time without adding duplicate entries. Playback history stays on the device.
- Automatic release checks use GitHub at startup and skip the next 24 hours after success. You can turn them off in Updates. Installation still requires confirmation.

## Screenshots

<table>
<tr><th>Your songs</th><th>Your folders</th><th>Your settings</th></tr>
<tr>
<td><img src="assets/screenshots/all-songs.png" alt="Lunera song library" width="240"></td>
<td><img src="assets/screenshots/folders.png" alt="Lunera music folders" width="240"></td>
<td><img src="assets/screenshots/settings.png" alt="Lunera settings" width="240"></td>
</tr>
</table>

<sub>Real captures from an earlier Lunera 1.8.2 development recording with a custom background. Layout may differ by version. See [asset sources](ASSET_SOURCES.md).</sub>

## Features

- Local music scanning, selected folders and subfolders.
- Search, sorting, favourites and playlists.
- Focus and highlight for the current or last-played song.
- Playback queue, shuffle, repeat, seeking and saved playback state.
- Background audio, headset handling and media-notification controls.
- Sleep timer: stop after a duration, at song end, or after a duration followed by the current song's end.
- Lyrics display, local import, manual correction and synchronized highlighting.
- Artwork display/editing, custom backgrounds, light/dark appearance and player layouts.
- Playback speed/pitch, audio settings and song-transition options.

Feature availability and known limitations are described in release notes. This README does not claim every feature has been validated on every device.

## Installation

1. Open [Releases](https://github.com/Grimmoir-Organization/Lunera/releases).
2. Download the APK attached to the selected release.
3. Open it and allow installation from your browser/file manager if prompted.
4. Grant audio access or choose your music folders.

Use the same signing certificate and a higher version code for in-place updates. The small prototype used a different local storage layout. Set up music folders again when upgrading from it.

## Build

Use JDK 21, the Gradle 9.8.2 wrapper, SDK Platform 37.0 / Build Tools 37.0.0, and Platform 36 / Build Tools 36.0.0 for shared modules. Configure your private SDK path and existing signing identity outside Git.

```powershell
.\gradlew.bat :app:testUniversalFossDebugUnitTest
.\gradlew.bat :app:assembleUniversalFossRelease
```

On Linux/macOS use `./gradlew` instead. Release output is under `app/build/outputs/apk/universalFoss/release/`.

All required Gradle modules, resources, schemas and tests remain included. Old report exports, build outputs, APKs, caches and private signing/configuration files are excluded from the repository ZIP.

## Source and releases

This branch is a test build. It does not change the public stable release.

See [publishing instructions](docs/PUBLISHING.md). The existing regular updater points to `Grimmoir-Organization/Lunera`; a separate Lite release must use its own repository.

## Support

[Report an issue](https://github.com/Grimmoir-Organization/Lunera/issues/new) with your app version, Android version, phone model, reproduction steps and any crash report.

## License and credits

Distributed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE), [NOTICE](NOTICE) and [UPSTREAM_NOTICE](UPSTREAM_NOTICE).

Lunera is based on [Convx](https://github.com/cosmictaserdev-creator/Convx). Existing upstream credits and contributor notices are preserved. Third-party artwork visible in screenshots belongs to its respective owners.

Maintained within [Grimmoir Organization](https://github.com/Grimmoir-Organization).
