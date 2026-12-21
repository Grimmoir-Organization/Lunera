# Contributing to Lunera

See the [source map](docs/ARCHITECTURE.md), [build guide](docs/BUILDING.md) and [fork guide](docs/FORKING.md) before your first change.

Start from `develop`. Use a focused `feature/` or `fix/` branch and open a pull request against develop. Keep `main` for reviewed stable releases. Reuse `preview/publish` for preview manifests.

- Keep playback and library browsing offline. Network access belongs to the update path.
- Put deterministic rules and regression tests in the relevant JVM module. Keep platform integration in the Android module.
- For UI changes, check light and dark backgrounds, large text, rotation and navigation back to playback.
- For storage changes, exercise upgrades and backups with a populated library. Preserve the package identity, signing certificate and database migrations.
- Follow [the test plan](README.md#testing). Record what ran, the device or emulator used and any gaps. Keep personal media, secrets and build outputs out of Git.
