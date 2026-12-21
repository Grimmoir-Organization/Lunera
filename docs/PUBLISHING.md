# Publishing Lunera

## Preview

The release source is the verified commit on `develop`. The shared publication branch is `preview/publish`. Only the latter receives a `preview.json` file. The stable branch stays separate.

1. Run the checks in the [README](../README.md). Build the universal FOSS release and sign it outside the repository with the existing 2.x identity. Verify the version, package, certificate and bundled changelog.
2. Upload only the signed APK bytes in ordered chunks using the GitHub Git Blobs API with base64 encoding. Keep the resulting Git blob IDs in order. Use 2,880,000 bytes per chunk and a shorter final chunk. The workflow needs the blobs to remain readable until the release finishes.
3. Refresh the [workflow](../.github/workflows/publish-preview.yml) on the publication branch if needed. Copy `tools/make_patch.py`, `tools/device/VerifyPatch.kt` and the updater’s `ApkPatch.kt` to the root of the publication branch. Commit the manifest as a separate change to that branch. Its fields are `source` (full develop commit SHA), `version` (numeric version without v), `sha256` (APK hex digest) and `parts` (ordered blob IDs). For a patch, include `base` with the previous release number without v. The workflow downloads that signed APK, generates the smaller companion file and uses the app decoder to compare the reconstructed APK byte for byte before publishing. Omit `base` for a full-only release. Clients older than 2.2.0.1 require the full APK.
4. The workflow requires contents write access. It verifies the develop head, version, SHA-256, signing certificate, package ID and changelog before publishing the signed APK and changelog as a pre-release. It never promotes a stable build.
5. Check the Actions run, tag target, public release digest and in-app discovery. A GitHub release is visible to the next eligible app check. The workflow sends no messages to phones.

If publication fails, inspect the run before retrying. Avoid overwriting a published tag. The [legacy rollback notes](ROLLBACK.md) apply only to the 1.x baseline. Use a higher signed patch to correct a 2.x release. Never upload a signing archive, password or local configuration.

## Stable promotion

1. Confirm the tag points to the reviewed source, the signed APK matches the preview checksum, and the package and certificate match the preceding 2.x release. Check a clean launch and an upgrade before promotion.
2. Bring the tagged source and reviewed documentation to `main`. Keep `preview.json` on the publication branch. Preserve the tag and the signed APK so preview users stay on the same build.
3. Where the downloadable changelog mentions the preview channel, change only its description to the stable label. The APK reads the version prefix and section list for offline notes. Keep the bundled file in the source tree identical to the signed artifact.
4. Edit the existing GitHub release, clear the pre-release flag and mark it latest. Include the migration warning for users on the older signing key.
5. Verify the latest endpoint, version, SHA-256, download link and release feed. Users already on the promoted build should see no pending upgrade.

## Approved stable patch release

For a new stable build, use the signed APK from the tested source and a public base APK from the same signing identity. On the publication branch, update `check.json` and run the signed Android walkthrough first. It reconstructs the target with the updater's Kotlin decoder and installs the result over the base with a populated library.

After the checks pass, merge the tested source and release documentation to `main`. Use the same manifest fields as the preview flow in `stable.json`, with `base` set to the exact source version and `source` set to the merged main commit. The stable workflow checks the main head and the tested APK digest, rebuilds and verifies the patch, and publishes the APK, patch and changelog. Verify the release is latest and the public hashes match. Keep older signed assets available for users still on earlier builds.
