<div align="center">

<img src="assets/branding/lunera-logo.svg" alt="Lunera logo" width="112" height="112">

# Lunera

**Local music for Android.**

Your songs, folders, lyrics and playback controls in one place.

<a href="https://github.com/Grimmoir-Organization/Lunera/releases/latest"><img src="https://img.shields.io/badge/Stable-2.2.0.2-DC143C?style=for-the-badge&amp;logo=android&amp;logoColor=white" alt="Download Lunera"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL_v3.0-24292F?style=for-the-badge" alt="GPL v3.0"></a>

A **Grimmoir Organization** project.

[Install](#install) · [Library](#library) · [Architecture](#architecture) · [Updates](#updates) · [Build](#build) · [Testing](#testing) · [Publishing](#publishing)

</div>

## Install

**[Download Lunera 2.2.0.2 for Android](https://github.com/Grimmoir-Organization/Lunera/releases/download/v2.2.0.2/Lunera-2.2.0.2.apk)** · Stable build 20119 · [Release notes](https://github.com/Grimmoir-Organization/Lunera/releases/tag/v2.2.0.2) · [All versions](https://github.com/Grimmoir-Organization/Lunera/releases)

### 2.2.0.3 pre-release

To try the [preview](https://github.com/Grimmoir-Organization/Lunera/releases/tag/v2.2.0.3) on the official 2.2.0.2 build, open **Settings → Software Update**, enable **Include pre-releases**, then choose **Check for updates → Update**. Keep your installed app and data. Build 20119 may show the full size even when it downloads the patch. Confirm build **20122** in **About Lunera** after installation. If you already installed preview build 20120 or 20121, install the corrected signed APK over it once. The updater checks version names and skips another 2.2.0.3. Do not uninstall.

- **Navigation** folds on scroll with or without playback. Tap the current tab to expand it. Only visible controls receive navigation taps.
- **Appearance** separates themes and glass effects from player styles. Swipe the original phone carousel or tap a side preview, then tap **Use** to apply the centered style. The full player retains its animation. **Liquid Glass** includes the advanced controls.
- **Player & audio** groups playback controls by queue, sound and display. **Song transitions** illustrates how the current and next songs overlap.
- **History** uses the app theme for dates and song rows. Search and Shuffle stay in the header above the list.

### Stable installation

**Testing the patch from 2.2.0.1?** Keep the official APK installed. Open **Settings → Software Update → Check for updates** and tap **Update**. You can leave the page during the download. Android may ask you to confirm installation. Afterward, check **Settings → About Lunera** for version **2.2.0.2** and build **20119**.

The matching patch is about 17.6 MB, roughly 80% smaller than the 89.6 MB APK. The older update screen shows the full APK size even when it downloads the smaller file. Lunera reconstructs the signed APK on the device, checks its size, SHA-256, package, version and signer, and falls back to the full download if needed. Leave enough space for the complete APK. The `.lpatch` asset is only for the updater. For a manual install or an older version, use the APK.

The universal FOSS APK supports Android 8.0+ on arm64-v8a and x86_64. Its package ID is `org.grimmoir.lunera`.

- **First install** — Open the signed APK from the release assets, review the Android prompts and grant audio access. Select your music folders during setup.
- **Updating from an earlier 2.x build** — Go to **Settings → Software Update → Check for updates**. Stable updates work with **Include pre-releases** turned off. Tap **Update** and follow Android’s prompts.
- **Coming from 2.1.8** — The old Settings screen can say “Pre-release” even on the stable build. Install this update, then check for updates once while online to refresh the label.
- **Moving from 1.8.3** — The 2026 signing certificate differs. Protect your data before removing an older app. An uninstall can erase playlists, history and settings. Keep separate copies of your music.

### What changed since 2.1.10.3

- **About Lunera** shows build details and the release channel after an online check. Open the current release notes, update settings, project, issue tracker and license from the same page.
- **Listening Insights** adds playback time, streaks, a weekday and time-of-day chart, and rankings by song, folder or artist.
- **Android media controls** keep the card on pause and dismiss it on X. Choose a song to start playback again.
- **Software Update** supports scrolling through long notes and continuing an update after navigating back. The launcher artwork and the bottom edge of Settings have also been corrected.

<details>
<summary>Verify the stable APK</summary>

Build **20119** · 89,565,951 bytes · [Tagged source](https://github.com/Grimmoir-Organization/Lunera/tree/v2.2.0.2)

```text
APK SHA-256       566efa519894de8046e55a075101c8d263d13a3c23a6137c91d5b67871a44d94
Signer SHA-256    54607f65d15fe3b7fe03119180f5ada6a60a4aa5a2dc213fbec3543c24b5e640
```

</details>

## Library

Lunera plays audio stored on the device. Listening, searching, managing playlists, viewing history and reading the installed release notes work offline. The updater uses the network for release checks, notes and APK downloads.

| Setting | Scope | Effect |
| --- | --- | --- |
| Music folders | Selected roots and their subfolders | Defines which audio Lunera scans |
| Folders in All Songs | Individual scanned folders | Includes all by default. Exclusions only change the combined list |
| Pause listening history | Playback events | Controls recording of new listens |

If you scan Music, Albums and Podcasts and exclude Podcasts from All Songs, the Podcasts folder remains playable. Starting a song there queues that folder. Starting a song from All Songs queues the included folders. Changing the filter preserves an existing queue.

- **All Songs, Folders and Playlists** share sorting, in-list search, Focus and Shuffle. Search stays visible and filters all matching tracks as you type. Tap a result to play it in collection order. X restores the original list position. Focus can open the playing song's folder when it is outside All Songs.
- **History** covers plays across the library. Pausing ends a timed segment. Resuming the same listen continues it without double-counting a play.
- **Player** supports seeking, repeat, queue management, favourites, lyrics, sleep timer, speed, pitch, transitions and equalizer settings. Android media controls and widgets communicate with the playback service.
- **Appearance** includes light and dark themes, player layouts, custom media backgrounds and editable collection banners. Images and videos used as backgrounds are local media.
- **Listening Insights** uses the local start time of each recorded listen. Choose Today, 7D, 30D, 90D or All. Playback and time in the foreground can overlap. The streak counts consecutive listening days through today or yesterday within the selected period. Top rotation ranks by duration. A song with multiple artists contributes to each artist. Background pairing records the mode at the start of a listen from 2.2.0 onward. Earlier plays have no pairing data.

## Screenshots

<table>
<tr><th>Your songs</th><th>Your folders</th><th>Your settings</th></tr>
<tr>
<td><img src="assets/screenshots/all-songs.png" alt="Lunera song library" width="240"></td>
<td><img src="assets/screenshots/folders.png" alt="Lunera music folders" width="240"></td>
<td><img src="assets/screenshots/settings.png" alt="Lunera settings" width="240"></td>
</tr>
</table>

<sub>Real captures from an earlier Lunera 1.8.2 development recording with a custom background. Layout may differ by version.</sub>

## Architecture

Use the [source map](docs/ARCHITECTURE.md) for direct links to each feature, its shared dependencies and where to add tests. The Android code under [core](core) and [feature](feature) belongs to the app source sets registered in [android-sources.txt](config/android-sources.txt). Existing Kotlin package names stay intact.

| Working on | Start here |
| --- | --- |
| Startup, navigation, resources | [app](app/src/main) |
| All Songs, search, folder inclusion, playlists | [library](feature/library), [folders](feature/folders), [playlists](feature/playlists) |
| Playback, audio, Now Playing, lyrics | [playback](core/playback), [audio](core/audio), [player](feature/player), [lyrics](feature/lyrics) |
| Appearance and settings | [design system](core/designsystem), [settings](feature/settings) |
| Saved data and backup | [database](core/database), [preferences](core/datastore), [backup](feature/backup) |
| Update notifications and installation | [updates](feature/updates) |

### Where to make changes

| Module | Responsibility | Tests |
| --- | --- | --- |
| [core/playback](core/playback) | Shuffle ordering and guarding asynchronous queue restoration | `:core:playback:test` |
| [feature/library](feature/library) | Startup state, folder exclusions, ordering and queue identity | `:feature:library:test` |
| [feature/updates](feature/updates) | Release comparison, reminder eligibility, snoozing and install eligibility | `:feature:updates:test` |
| [app](app/src/main/kotlin/org/grimmoir/lunera) | Android UI, Room, Media3, scheduling, networking and installer callbacks | `:app:testUniversalFossDebugUnitTest` |

The first three are Kotlin/JVM modules. Keep Android dependencies in the app. Their package names are preserved so callers can move incrementally. The library tests depend on playback to verify shuffle within a folder.

In the Android module, `QueueLookahead.kt` counts remaining items in playback order. `BackgroundVideoView.kt` owns background video rendering. `TransportAnimations.kt` holds button motion and `LyricsControls.kt` holds lyrics actions. Room inherits its delete operations from `LibraryDeletes.kt` without a schema change. The main service and player screens still coordinate these components.

### Scan to playback

1. The scanner reads the selected roots and exclusions, then queries MediaStore on an IO dispatcher under a mutex. Android 10+ supports multiple mounted volumes. A content URI identifies each track. A volume-qualified path identifies each folder.
2. Room stores the library. The folder index supplies membership because the song table does not store the folder path. Keep the scanner and index in sync when changing IDs. `LuneraLibraryWorker` requests a refresh every six hours when battery permits and skips work without audio permission.
3. `LocalMusicViewModel` shares a Room query between folders and songs. Saved rows can appear immediately. The library waits for the initial scan and a fresh query before showing empty or filtered states. A failed scan offers a retry. The view model combines songs, sort preferences, the folder index and exclusions. `AllSongsPolicy.filter` applies only to All Songs. It avoids exposing excluded tracks while the index loads.
4. A list selection provides the ordered IDs and starting item. `AllSongsPolicy.sameQueue` compares order and count. `ShuffleOrderPolicy` handles shuffle. Keep queue construction independent of text search.
5. `PlaybackServiceConnector` and `PlayerConnection` connect UI controls to the service. Playback can outlive the activity. `PlaybackStateStore` uses an atomic file for the persisted snapshot. Follow `PlaybackRestorePolicy` when changing resume behavior.
6. `LocalListenTracker` tracks transitions using elapsed time. Foreground app time has its own clock. Do not derive listening time from activity visibility.

### Local data and backup

| Store | Data and migration considerations |
| --- | --- |
| Room `song.db` | Schema 40 at this revision. Update entities, DAOs, migrations and exported schema together. Test upgrades with populated playlists and history. |
| DataStore | Library roots, excluded folders, sorting, playback and appearance preferences. Preserve key names or migrate old values. |
| MMKV | Settings, widgets and equalizer stores initialized in `App.kt`. Keep typed values consistent during migration. |
| SharedPreferences | Includes daily foreground totals in `usage21`, the last track and reminder timestamps. |
| App files | Playback snapshots, local media, recovery data and temporary update files. Do not put credentials into backups. |

**Settings → Backup & restore** exports an unencrypted `.lunera` ZIP with `lunera.json` in format `Lunera-1` and optional media. Select playlists and favourites, history and statistics, settings and equalizer, folders, queue and position, or backgrounds and banners. Audio files and Android permission grants must be transferred separately.

Scan the destination library first. Import uses title and duration, then folder mapping and media IDs to resolve matches. Review skipped or ambiguous tracks. Merge combines entries while preserving existing preferences. Replace resets selected categories and creates a local recovery copy. Export an independent backup before replacing data. The reader limits expanded data to 512 MiB, JSON to 24 MiB, and each of up to 512 media entries to 100 MiB. Update capture, validation, restore and compatibility tests together when adding fields.

### Android permissions

- Android 13+ uses `READ_MEDIA_AUDIO`. Older versions use `READ_EXTERNAL_STORAGE`. Legacy write access is capped at API 28.
- Notification permission affects update alerts. Check Android's channel settings as well as the app switches. Media playback uses a foreground service and media session.
- Bluetooth connection access supports device-related controls. Audio settings, vibration, wake locks and system settings access support individual player functions. Avoid requesting optional access at startup.
- Internet and network state support update checks and downloads. `REQUEST_INSTALL_PACKAGES` allows Lunera to request installation. Android controls permission to install from this source, confirmation and Play Protect scanning.

## Updates

The key routes are `settings/update` for preferences, `update` for available-release details and `settings/changelog` for installed notes.

1. `UpdateReminders.kt` schedules connected background work and foreground checks. Periodic checks request a 15-minute interval. Android can delay execution. This is polling, so release delivery is not instantaneous.
2. `LuneraUpdater.kt` reads the [release feed](https://api.github.com/repos/Grimmoir-Organization/Lunera/releases), caches the ETag and response, checks versions and preview preferences, and selects a compatible APK. The release body is a fallback for unavailable notes. Before selecting offers, `InstalledChannel.kt` looks up the installed version in the same feed. `InstalledRelease.kt` matches exact tags and keys the cache by version. Drafts, missing entries and incomplete status fields leave the previous result intact.
3. The popup and notification identify stable or pre-release status. **Later** snoozes the same version for 24 hours. Manual checks remain available. Opening details alone does not authorize installation.
4. **Update** requests a specific version. The notification action goes through a private activity. A refreshed offer must match the requested version. A unique WorkManager download writes a partial file under the app's external Downloads directory in `lunera_updates`.
5. `UpdateDownloadWorker.kt` checks the GitHub release URL, package ID, increasing build code, version name and signing certificate. A successful download gets a job-specific filename. A matching patch also requires the exact source APK and a reconstructed file matching the published size and SHA-256. Missing or incompatible patches fall back to the full APK. The activity rechecks the APK before writing it to a full-install session. The background completion notification uses a FileProvider URI for a user-initiated install.
6. `InstallPolicy.kt` requires a matching job, release and resumed screen. When source permission is missing, Lunera opens Android settings and resumes after permission is granted. Starting in 2.1.8, `SessionInstaller.kt` requests an unattended self-update on Android 12+ where eligible. Android decides whether confirmation is needed. A private receiver passes any confirmation intent back to the resumed activity. The app consumes the request after committing the session. A canceled installation can be retried explicitly. Background completion leaves a notification for the user.
7. `UpdateCompleted.kt` handles both the installer success callback and `MY_PACKAGE_REPLACED`. It attempts to return once after a recent self-update on an unlocked, interactive device. If the activity has not resumed after three seconds and update alerts are allowed, a silent notification opens the app. Resuming clears that notification. Both dialogs share `UpdateDialogFrame` and wait for the intro to finish and navigation to be ready. `InstalledNotesDialog` shows the bundled changelog once per upgrade. OK records the build in private preferences.

See the [Android update review](docs/ANDROID_UPDATES.md) for the distinction between installer consent and Play Protect, and examples from 50 repositories.

GitHub Actions publishes previews. Stable releases are promoted separately after verification. The phone checks GitHub directly. There is no messaging relay, third-party push SDK or subscription database. WorkManager, battery restrictions and connectivity determine alert timing. The update path in your currently installed version controls the upgrade to a newer one.

## Build

Clone the branch you want to build and run the commands from its root. See [Building](docs/BUILDING.md) for setup and [Forking](docs/FORKING.md) for application identity, branding and updates.

Use a JDK 21 installation, Android SDK platforms 36 and 37.0 and Build Tools 36.0.0 and 37.0.0. The app targets API 36 with minimum API 26. Set `ANDROID_HOME` or configure `sdk.dir` in untracked `local.properties`. The wrapper pins Gradle 9.8.2. The first build requires network access to resolve plugins and dependencies.

```bash
bash gradlew :app:assembleUniversalFossDebug
adb install -r app/build/outputs/apk/universalFoss/debug/*.apk
```

On Windows run `gradlew.bat` with the same task names. Debug uses the `.debug` suffix. Use the FOSS variant for the regular offline player. The GMS variant adds Cast dependencies. The ABI and variant dimensions determine the task name. Check [libs.versions.toml](gradle/libs.versions.toml) for dependency versions.

## Testing

```bash
bash gradlew :core:playback:test :feature:library:test :feature:updates:test
bash gradlew :app:testUniversalFossDebugUnitTest
bash gradlew :app:lintUniversalFossDebug
bash gradlew :app:assembleUniversalFossRelease
```

Use the [test plan](docs/TESTING.md) for device checks, APK comparisons and troubleshooting.

## Publishing

Use [develop](https://github.com/Grimmoir-Organization/Lunera/tree/develop) for integrated development. `main` holds the reviewed source. The latest stable GitHub Release can lag a preview on main. Start short-lived feature and fix branches from develop. Use version tags for releases. The shared `preview/publish` branch holds the publication manifest. See the [release guide](docs/PUBLISHING.md) and [contributor guide](CONTRIBUTING.md).

1. Set major, minor, patch, optional revision and a strictly increasing `VERSION_CODE` in [version.properties](version.properties). Version 2.2.0.2 uses 20119. Publish as a pre-release unless the maintainer explicitly approves stable promotion.
2. Update [changelog.json](changelog.json). Begin the bundled description with `Lunera 2.2.0.2 ·` for this version and a changelog array of title and items groups. Retain older summaries in GitHub Releases. Gradle bundles the current file for offline reading.
3. Use the original 2.x signing identity. Gradle reads `app/keystore/release.keystore` with `STORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` from environment variables or local properties. Without that file the release build is unsigned. Keep all signing material outside version control.
4. Inspect the APK under `app/build/outputs/apk/universalFoss/release/`. Run `apksigner verify --verbose --print-certs`, compare the signer to the previous release, check alignment and install over a populated older build. Never distribute a debug or unsigned APK as an update.
5. Tag the matching commit with a numeric tag such as `v2.2.0.2`. Attach one signed universal APK and the matching `changelog.json`. Mark previews as pre-releases and leave the stable release unchanged. Verify the published digest and test discovery with preview updates enabled and disabled.
6. If a release fails, stop distribution and publish a corrected higher build. Android ordinarily rejects downgrades. Preserve user data before any uninstall.

## License and credits

Distributed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE), [NOTICE](NOTICE) and [UPSTREAM_NOTICE](UPSTREAM_NOTICE).

Lunera is based on [Convx](https://github.com/cosmictaserdev-creator/Convx). Existing upstream credits and contributor notices are preserved. Third-party artwork visible in screenshots belongs to its respective owners.

Maintained within [Grimmoir Organization](https://github.com/Grimmoir-Organization).
