# Lunera 2.0.0 for Android

An offline music player from Grimmoir Organization. This development branch uses the local playback, history, lyrics and library code from [Convx 2.0.5](https://github.com/cosmictaserdev-creator/Convx/tree/00377fe3b6ff63dfaa8abb385c6035eb137a596f) and Lunera branding, search, focus and timing logic. The interface and Media3 service have been rebuilt for local music.

## Using the library

1. Allow audio access. Select the music folders you want to use. The picker lists folders with audio indexed by Android. Subfolders are separate entries.
2. In Settings → All Songs folders, uncheck any folders that should only play separately. All scanned folders are included by default.
3. Start a track from Folders to queue that folder. Search narrows the current list. Focus Song jumps to the current track, opening its folder if the track is excluded from All Songs.
4. History includes plays from every selected folder. Recent songs are shown once, most recent first. Favorites and playlists are shared.
5. Tap the mini player to seek, repeat, shuffle, import local lyrics, adjust speed or pitch, view the queue or set a timer. X ends playback. Resume the saved queue manually from Folders.

The only app network request is an optional daily check for a stable Lunera release at GitHub when the app opens. Download and installation require user action. Turn off automatic checks in Settings to avoid that request.

## Building

Use JDK 21, Android SDK Platform 37 and Build Tools 37.0.0. Set ANDROID_HOME to your SDK location.

    ./gradlew :app:testDebugUnitTest :app:assembleRelease

The release APK is unsigned. Sign outside Git with the Lunera 2026 release key. Do not commit signing material. The 2026 certificate differs from the original 1.8.3 certificate, so export important data before uninstalling an older version. No migration from the 1.x internal database is implemented.

## Testing

See [verification steps](docs/TESTING.md). Version 1.8.3 remains the public baseline. Historical screenshots and 1.x release notes are not documentation of this branch.

GPL-3.0. See LICENSE, NOTICE and UPSTREAM_NOTICE.
