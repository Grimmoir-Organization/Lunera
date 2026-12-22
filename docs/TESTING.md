# Testing Lunera

## Build and check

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

## Comparing a reorganization with 2.1.10.3

The [build workflow](../.github/workflows/verify.yml) runs JVM and Android unit tests and assembles the universal FOSS release. An unsigned artifact is for verification only.

Use Python 3 to compare the uncompressed contents of the reference APK and a candidate, excluding signature files. The script returns a nonzero status for differences. Review changed DEX files, resources or manifest entries individually. This check does not verify signing.

```bash
python3 tools/device/compare_payloads.py original.apk candidate.apk
```

The [device workflow](../.github/workflows/device.yml) uses the build run ID from the Actions URL. It checks the SHA-256 of the published 2.1.10.3 APK, then signs copies of both APKs with the same disposable key. The official key stays outside CI. This exercises replacement and persistence independently of production signing.

For a local run use a fresh, disposable API 32 emulator with one adb target. Put the two test-signed APKs in a temporary directory as `previous.apk` and `patch.apk`. Run `python3 /path/to/Lunera/tools/device/walkthrough.py` from that directory. The script sets screen size, density and dark mode, creates 36 WAV fixtures under Music, and saves screenshots, accessibility trees and crash logs in `evidence/`. Discard the emulator afterwards.

The walkthrough covers onboarding, three music folders, playback, control positions at the end of the list, duplicate titles, search dismissal, sorting, exclusion and restoration of a folder and a cold restart. It targets the English version of this layout. Review the captures as well as the assertions. Test physical audio output, battery restrictions, background alerts and production-signed upgrades separately.

## Restructure verification, build 20116

The [release build and unit tests](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50655651084) ran on source commit `d8dc5be`. The [API 32 walkthrough](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50723245127) compared the resulting APK with the published 2.1.10.3 release. Both copies used the same temporary signing key.

- The comparison found 767 entries in each APK. The three DEX files, baseline profile and version control metadata differed. All other entries matched, including the manifest, native libraries and packaged resources.
- Search, Focus, Shuffle and Sort had identical coordinates at the end of the list. Search showed three Echo recordings. Selecting the second changed the playing row. Closing search restored the end of the list.
- Saving two folders kept the selection screen open. Returning to All Songs showed 24 tracks. Restoring all three folders brought the count back to 36, including after a cold start. Folder details, playlists and history opened. The crash buffer was empty.

This check covers the emulator and the exercised paths. It does not establish physical-device audio fidelity or production signing compatibility.

## Signed upgrade walkthrough

Use [preview.py](../tools/device/preview.py) with a clean API 32 emulator and the signed 2.2.0.1 and reconstructed 2.2.0.2 APKs as `previous.apk` and `patch.apk`. The script replaces the installed package without clearing storage, checks the one-time upgrade dialog and exercises the analytics tabs and release notes. It opens Android's controls, checks for the Close player command while playing and paused, and verifies a subsequent explicit play. It writes test audio and changes the emulator display settings. Use a disposable emulator only.

The [2.2.0 build and unit tests](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50726691980) used app source commit `81ad209`. A [stable reproduction](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50729359064) recorded an uninitialized playback service exception on tapping Close player. The [signed preview walkthrough](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50730276542) repeated that tap while playing and paused, checked that the media session and notification were gone, restarted and played a track. The emulator crash buffer was empty. All nine fixture songs survived installation over 2.1.10.3. All five time ranges, three ranking tabs, the activity grid and the installed notes were exercised.

## Update and media control regressions

- Open a long update offer, scroll to the last line, start the update and return to the library. Confirm that the update continues and Android can still present its install prompt. Repeat with explicit cancellation.
- Tap X while playing and again after pausing. Check the expanded Android panel for a leftover play-only card. Verify the media session and notification are gone. Reopen the library and play another song.
- In light mode, open Settings with music selected and check for a shadow along the bottom of the wallpaper.
- With JDK 17 or newer, run the Android updater’s decoder against two signed APKs. The verifier compares every byte, including the signing block.

```bash
python3 tools/make_patch.py old.apk new.apk test.lpatch
kotlinc feature/updates/src/main/kotlin/org/grimmoir/lunera/core/updater/ApkPatch.kt tools/device/VerifyPatch.kt -include-runtime -d verify.jar
java -jar verify.jar old.apk new.apk test.lpatch
```

The [Android 12L walkthrough](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50777351080) used a disposable signing key for both versions on an isolated emulator. It checked a populated upgrade, playback dismissal with Android’s panel open, relaunch, replay and patch reconstruction. The [update test](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50774015558) used a local debug offer with 32 entries and a delayed transfer. These checks do not verify production signing or the live release download.

### 2.2.0.2 stable patch

The [release build and unit tests](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50816136461) and [signed Android 12L upgrade](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50821727729) used build 20119. The 17,608,335-byte patch rebuilt the signed 89,565,951-byte APK from the official 2.2.0.1 base. The test compared every byte, then installed the reconstructed file over build 20118. All nine test songs remained. The walkthrough checked About, its release notes and update links, Listening Insights, card dismissal in both playback states, restart and replay.

### 2.2.0.3 settings and History preview

The [signed Android 12L walkthrough](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50842789455) reconstructed build 20120 from 20119, checked the APK bytes and upgraded a populated library. It exercised all five player designs during playback with 2400 × 2400 artwork, applied Vinyl and Apple Music v2, switched layouts, reopened the sheet, visited the glass and playback settings and checked the saved crossfade duration. History was checked in light and dark mode and filtered by title.

No ANR or crash was logged during the walkthrough. The emulator still reported slow frames. Repeat with a custom wallpaper and multiple days of history on a physical phone, and capture an Android bug report if the preview stops responding.

### 2.2.0.3 stable build 20122

The [Android build and unit tests](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50888301929) used the [tagged source](https://github.com/Grimmoir-Organization/Lunera/tree/v2.2.0.3). The [signed Android 12L walkthrough](https://github.com/Grimmoir-Organization/Lunera/actions/runs/50893229793) reconstructed the signed APK byte for byte from the 2.2.0.2 base and a 17,915,016-byte patch. Installing the reconstructed APK over preview build 20121 retained all 28 test songs.

The walkthrough checked the folded bar with and without playback, tapped both hidden tab positions, opened Player design four times with large artwork, browsed five designs, switched layouts and checked the last song and History. Android logged no crash or ANR. The emulator reported slow frames. Physical-device performance remains unverified.
