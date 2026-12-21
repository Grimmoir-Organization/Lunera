# Forking Lunera

## Contributing to Lunera

Clone your fork and open the repository root. Start with [the debug build](BUILDING.md). It uses a separate application ID ending in `.debug` and a local debug key. You can keep the stable app installed. Leave official identity settings alone for contributions back to Lunera.

## Distributing an independent player

1. Change `APPLICATION_ID` in [app.properties](../config/app.properties) to an Android application ID you control. Keep the Kotlin namespace in [the app build](../app/build.gradle.kts) unless you plan a full package migration. Provider authorities use the application ID. Check manifest actions, widget receivers, explicit intents and any scripts that identify the app by package.
2. Set `RELEASE_REPOSITORY` in that file to your GitHub `owner/repository` without a URL or trailing slash. This configures release checks, changelog downloads, the permitted APK download prefix and the commit screen. It does not publish a release. Review [the updater](../feature/updates) and test your repository's asset names and metadata before distribution.
3. Change the launcher name in [default](../app/src/main/res/values/app_name.xml), [French](../app/src/main/res/values-fr/app_name.xml) and [debug](../app/src/debug/res/values/app_name.xml) resources. Replace launcher artwork, product strings, links and screenshots as appropriate. Keep license and attribution notices with your source.
4. Maintain your own [version numbers](../version.properties), [release notes](../changelog.json) and signing key. Keep the private key and credentials out of Git. For local release signing the app reads `app/keystore/release.keystore` and `STORE_PASSWORD`, `KEY_PASSWORD`, `KEY_ALIAS` from the environment or an untracked local.properties file. Back up the key safely for future updates.
5. Review [preview publication](../.github/workflows/publish-preview.yml) before enabling it. It verifies the official Lunera package, certificate, source branch and release format. Configure your own values and verify your own certificate. The reference device test also targets Lunera's package, fixture version and release digest.
6. Follow [the test plan](TESTING.md). Install your first signed version on a test device, populate the library and install a higher version signed with the same key. Check update discovery, installer handoff, saved preferences, playlists and widgets.

Read [LICENSE](../LICENSE), [NOTICE](../NOTICE) and [UPSTREAM_NOTICE](../UPSTREAM_NOTICE) before redistribution.
