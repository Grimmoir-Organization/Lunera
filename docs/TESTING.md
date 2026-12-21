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
