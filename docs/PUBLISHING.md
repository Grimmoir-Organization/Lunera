# Publishing Lunera previews

The release source is the verified commit on `develop`. The shared publication branch is `preview/publish`. Only the latter receives a `preview.json` file. The stable branch stays separate.

1. Run the checks in the [README](../README.md). Build the universal FOSS release and sign it outside the repository with the existing 2.x identity. Verify the version, package, certificate and bundled changelog.
2. Upload only the signed APK bytes in ordered chunks using the GitHub Git Blobs API with base64 encoding. Keep the resulting Git blob IDs in order. Use 2,880,000 bytes per chunk and a shorter final chunk. The workflow needs the blobs to remain readable until the release finishes.
3. Refresh the [workflow](../.github/workflows/publish-preview.yml) on the publication branch if needed. Commit the manifest as a separate change to that branch. Its fields are `source` (full develop commit SHA), `version` (numeric version without v), `sha256` (APK hex digest) and `parts` (ordered blob IDs).
4. The workflow requires contents write access. It verifies the develop head, version, SHA-256, signing certificate, package ID and changelog before publishing the signed APK and changelog as a pre-release. It never promotes a stable build.
5. Check the Actions run, tag target, public release digest and in-app discovery. A GitHub release is visible to the next eligible app check. The workflow sends no messages to phones.

If publication fails, inspect the run before retrying. Avoid overwriting a published tag. The [legacy rollback notes](ROLLBACK.md) apply only to the 1.x baseline. Use a higher signed patch to correct a 2.x release. Never upload a signing archive, password or local configuration.
