<div align="center">

<img src="assets/branding/lunera-logo.svg" alt="Lunera logo" width="112" height="112">

# Lunera

**Local music for Android.**

Your songs, folders, lyrics and playback controls in one place.

<a href="https://github.com/Grimmoir-Organization/Lunera/releases/latest"><img src="https://img.shields.io/badge/Stable-2.1.10.3-DC143C?style=for-the-badge&amp;logo=android&amp;logoColor=white" alt="Download Lunera"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL_v3.0-24292F?style=for-the-badge" alt="GPL v3.0"></a>

A **Grimmoir Organization** project.

[Install](#install) · [Library](#library) · [Architecture](#architecture) · [Updates](#updates) · [Build](#build) · [Testing](#testing) · [Publishing](#publishing)

</div>

## Install

**[Download Lunera 2.1.10.3 for Android](https://github.com/Grimmoir-Organization/Lunera/releases/download/v2.1.10.3/Lunera-2.1.10.3.apk)** · [Release notes](https://github.com/Grimmoir-Organization/Lunera/releases/tag/v2.1.10.3) · [All versions](https://github.com/Grimmoir-Organization/Lunera/releases)

The universal FOSS APK supports Android 8.0+ on arm64-v8a and x86_64. Its package ID is `org.grimmoir.lunera`.

- **First install** — Open the signed APK from the release assets, review the Android prompts and grant audio access. Select your music folders during setup.
- **Updating from an earlier 2.x build** — Go to **Settings → Software Update → Check for updates**. Stable updates work with **Include pre-releases** turned off. Tap **Update** and follow Android’s prompts.
- **Coming from 2.1.8** — The old Settings screen can say “Pre-release” even on the stable build. Install this update, then check for updates once while online to refresh the label.
- **Moving from 1.8.3** — The 2026 signing certificate differs. Protect your data before removing an older app. An uninstall can erase playlists, history and settings. Keep separate copies of your music.

**Already on the corrected preview (build 20116)?** Check for updates online to refresh the stable label. The signed APK is identical.

**On the original 2.1.10.3 preview (20114) or withdrawn 2.1.10.4 (20115)?** Install the [stable APK](https://github.com/Grimmoir-Organization/Lunera/releases/download/v2.1.10.3/Lunera-2.1.10.3.apk) once over your current installation. The previous updater skips equal or lower display versions. Keep the app installed to preserve your data.

### What changed in 2.1.10.3

- Search stays accessible as you scroll and shows all matches, including duplicate titles. Tap a result to play it or close search to return to your place.
- Focus and Shuffle float above the folding player. The last song and its menu remain accessible.
- In **Folders in All Songs**, tap **Done** at the bottom to save changes without leaving the screen. All Songs refreshes without restarting.

<details>
<summary>Verify the stable APK</summary>

Build **20116** · 89,566,063 bytes · [Tagged source](https://github.com/Grimmoir-Organization/Lunera/tree/v2.1.10.3)

```text
APK SHA-256       1b8d3f3eaf1c584d056d7adc6e66a359dccb846fc3ef984d177fc9848268f58b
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
- **Listening stats** separates time on screen from recorded playback time, which can include background listening. Date filters change the chart and ranked lists.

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

Start with [AndroidManifest.xml](app/src/main/AndroidManifest.xml), the [application package](app/src/main/kotlin/org/grimmoir/lunera) and [build variants](app/build.gradle.kts). Paths below are relative to the application package. Kotlin, Jetpack Compose, Navigation, Hilt, Room, Media3 and WorkManager provide the main runtime components.

| Responsibility | Entry points | What to follow |
| --- | --- | --- |
| Startup | `App.kt`, `WelcomeActivity.kt`, `MainActivity.kt` | Initialize local stores, schedule workers, handle onboarding and host Compose |
| Navigation | `AppRootContent.kt`, `AppNavHost.kt`, `AppIntentRouter.kt`, `ui/screens/NavigationBuilder.kt` | Top-level tabs, player overlays, navigation routes, notification intents and the global update prompt |
| Shared UI | `ui/component/`, `ui/ios/`, `ui/screens/settings/SettingsPage.kt`, `InsightLayout.kt` | Theme, shared controls, screen insets, fixed and scrolling headers |
| Library | `utils/LocalAudioScanner.kt`, `utils/LocalFolderIndex.kt`, `ui/screens/library/LocalMusicViewModel.kt` | MediaStore discovery, folder membership and sorted observable lists |
| Collections | `ui/screens/library/`, `ui/screens/playlist/` | List scope, artwork, collection order, search and focus positioning |
| Playback | `playback/MusicService.kt`, `PlayerConnection.kt`, `MediaLibrarySessionCallback.kt` | Player ownership, UI controls, media sessions, queue and external commands |
| Sound and lyrics | `playback/audio/`, `playback/CrossfadeController.kt`, `eq/`, `utils/LuneraLocalLyrics.kt` | Audio processing, transitions, profiles, local text and synchronized timestamps |
| History and usage | `playback/LocalListenTracker.kt`, `ui/screens/HistoryScreen.kt`, `ui/screens/settings/UsagePage.kt` | Playback intervals, history events, foreground time and charts |
| Persistence | `di/AppModule.kt`, `db/MusicDatabase.kt`, `db/daos/`, `db/entities/` | Database creation, migrations, queries and reactive updates |
| Android surfaces | `widget/`, `utils/TrackArtworkProvider.kt`, `core/UpdateNotificationHelper.kt` | Widgets, artwork URIs and update alerts |
| Maintenance | `ui/screens/settings/BackupPage.kt`, `core/updater/`, `core/changelog/` | Backup validation, update discovery, installation handoff and offline notes |

The [Gradle settings](settings.gradle.kts) include `:app` and ten supporting modules. `:hig` supplies UI components. `:lyrics`, `:artwork` and `:canvas` contain media-related code. `:innertube`, `:integrations` and `:spine` remain build dependencies from the upstream project. Check the registered routes, manifest and selected variant before assuming an upstream component is exposed in Lunera.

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
5. `UpdateDownloadWorker.kt` checks the GitHub release URL, package ID, increasing build code, version name and signing certificate. A successful download gets a job-specific filename. The foreground screen rechecks the APK before writing it to a full-install session. The background completion notification uses a FileProvider URI for a user-initiated install.
6. `InstallPolicy.kt` requires a matching job, release and resumed screen. When source permission is missing, Lunera opens Android settings and resumes after permission is granted. Starting in 2.1.8, `SessionInstaller.kt` requests an unattended self-update on Android 12+ where eligible. Android decides whether confirmation is needed. A private receiver passes any confirmation intent back to the resumed update screen. The app consumes the request after committing the session. A canceled installation can be retried explicitly. Background completion leaves a notification for the user.
7. `UpdateCompleted.kt` handles both the installer success callback and `MY_PACKAGE_REPLACED`. It attempts to return once after a recent self-update on an unlocked, interactive device. If the activity has not resumed after three seconds and update alerts are allowed, a silent notification opens the app. Resuming clears that notification. Both dialogs share `UpdateDialogFrame` and wait for the intro to finish and navigation to be ready. `InstalledNotesDialog` shows the bundled changelog once per upgrade. OK records the build in private preferences.

See the [Android update review](docs/ANDROID_UPDATES.md) for the distinction between installer consent and Play Protect, and examples from 50 repositories.

GitHub Actions publishes previews. Stable releases are promoted separately after verification. The phone checks GitHub directly. There is no messaging relay, third-party push SDK or subscription database. WorkManager, battery restrictions and connectivity determine alert timing. The update path in your currently installed version controls the upgrade to a newer one.

## Build

Use a JDK 21 installation, Android SDK platforms 36 and 37.0 and Build Tools 36.0.0 and 37.0.0. The app targets API 36 with minimum API 26. Set `ANDROID_HOME` or configure `sdk.dir` in untracked `local.properties`. The wrapper pins Gradle 9.8.2. The first build requires network access to resolve plugins and dependencies.

```bash
git clone --branch main https://github.com/Grimmoir-Organization/Lunera.git
cd Lunera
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

Run these on a device or emulator before promoting a preview.

| Scenario | Expected result |
| --- | --- |
| Offline first launch, permission denied, then granted | Setup recovers and scans the chosen roots without a network login |
| Exclude a folder, search and shuffle | Combined queue respects exclusions. Folder queue stays local. History includes both. |
| Pause, resume, lock, change output, close playback | Media state stays synchronized. History does not double-count resume. |
| Export and restore on a second library | Missing files are reported. Merge and Replace respect selected categories. |
| Promote a preview without changing its version, check again and restart offline | Installed version changes to Stable release and retains its status after restart. |
| Check only, tap Later, change preview preference | No installer opens. Snooze applies to the selected version. |
| Update with permission granted or denied | One tap starts the flow. Granting permission continues. Denial leaves a retry. |
| Cancel download or Android installation, rotate, leave and return | No unexpected repeat launch. Retry is explicit. |
| Older APK, different certificate or mismatched version | Verification rejects the file before installation. |
| Long notes, light and dark wallpaper, larger fonts | Release history expands below the fixed header without obscuring the controls. |

For troubleshooting, record the package build, Android version, ABI, relevant permissions and steps. Inspect `adb shell dumpsys package org.grimmoir.lunera`, `adb shell dumpsys media_session` and filtered logcat. Redact local paths, song names and personal data before sharing logs in an [issue](https://github.com/Grimmoir-Organization/Lunera/issues/new).

## Publishing

Use [develop](https://github.com/Grimmoir-Organization/Lunera/tree/develop) for integrated development. The stable branch is `main`. Start short-lived feature and fix branches from develop. Use version tags for releases. The shared `preview/publish` branch holds the publication manifest. See the [release guide](docs/PUBLISHING.md) and [contributor guide](CONTRIBUTING.md).

1. Set major, minor, patch, optional revision and a strictly increasing `VERSION_CODE` in [version.properties](version.properties). Version 2.1.10.3 uses 20116. Publish as a pre-release unless the maintainer explicitly approves stable promotion.
2. Update [changelog.json](changelog.json). Keep the bundled description channel-neutral. Begin with `Lunera 2.1.10.3 ·` for this version and a changelog array of title and items groups. Move the previous summary into `core/changelog/changelogscreen.kt`. Gradle bundles the current file for offline reading.
3. Use the original 2.x signing identity. Gradle reads `app/keystore/release.keystore` with `STORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` from environment variables or local properties. Without that file the release build is unsigned. Keep all signing material outside version control.
4. Inspect the APK under `app/build/outputs/apk/universalFoss/release/`. Run `apksigner verify --verbose --print-certs`, compare the signer to the previous release, check alignment and install over a populated older build. Never distribute a debug or unsigned APK as an update.
5. Tag the matching commit with a numeric tag such as `v2.1.10.3`. Attach one signed universal APK and the matching `changelog.json`. Mark previews as pre-releases and leave the stable release unchanged. Verify the published digest and test discovery with preview updates enabled and disabled.
6. If a release fails, stop distribution and publish a corrected higher build. Android ordinarily rejects downgrades. Preserve user data before any uninstall.

## License and credits

Distributed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE), [NOTICE](NOTICE) and [UPSTREAM_NOTICE](UPSTREAM_NOTICE).

Lunera is based on [Convx](https://github.com/cosmictaserdev-creator/Convx). Existing upstream credits and contributor notices are preserved. Third-party artwork visible in screenshots belongs to its respective owners.

Maintained within [Grimmoir Organization](https://github.com/Grimmoir-Organization).
