# Building Lunera

Open the directory containing [settings.gradle.kts](../settings.gradle.kts). Use the Gradle wrapper from the repository root. For a fork, first review the [identity settings](FORKING.md).

Use a JDK 21 installation, Android SDK platforms 36 and 37.0 and Build Tools 36.0.0 and 37.0.0. The app targets API 36 with minimum API 26. Set `ANDROID_HOME` or configure `sdk.dir` in untracked `local.properties`. The wrapper pins Gradle 9.8.2. The first build requires network access to resolve plugins and dependencies.

```bash
bash gradlew :app:assembleUniversalFossDebug
adb install -r app/build/outputs/apk/universalFoss/debug/*.apk
```

On Windows run `gradlew.bat` with the same task names. Debug uses the `.debug` suffix. Use the FOSS variant for the regular offline player. The GMS variant adds Cast dependencies. The ABI and variant dimensions determine the task name. Check [libs.versions.toml](../gradle/libs.versions.toml) for dependency versions.

## Release variant

```bash
bash gradlew :app:assembleUniversalFossRelease
```

Find the APK under `app/build/outputs/apk/universalFoss/release/`. With no local release keystore this file is unsigned. Use debug for day-to-day development. See [testing](TESTING.md) before distributing an independently signed build. The [publication guide](PUBLISHING.md) describes the official release process.

## If the build fails

- Check `bash gradlew --version` for JDK 21 and verify the SDK path in Android Studio or `local.properties`.
- For missing Kotlin symbols, check that the whole repository was cloned and compare [the source list](../config/android-sources.txt) with the actual folders. Importing only the app directory omits required code.
- For a signature mismatch, check the installed application ID and certificate. Use the debug variant alongside stable to preserve the user's data.
