# Lunera 2.1.0 preview

This build targets the same application ID and signing certificate as 2.0.0 Full. The earlier 1.8.3 certificate is different. Do not uninstall a previous version without first protecting its data.

## Installation and updates

Install the signed universal APK over 2.0.0 Full. That build ignores GitHub pre-releases. Select **Settings → Software Update → Include pre-releases** in 2.1.0 for future previews. Leave the toggle off for stable builds. Automatic checks run on app startup at most once per day after a successful check. Downloads require an explicit tap and Android confirms installation.

Publish preview builds as GitHub pre-releases using a numeric tag such as `v2.1.0`, with the signed universal APK and changelog.json as release assets. Keep 1.8.3 as the public stable release. Never commit signing material.

## Backup and restore

Open **Settings → Backup & restore**. A .lunera file contains unencrypted personal metadata and optionally the background images and videos. Store it privately. It does not contain your audio files, Android permission grants, accounts or credentials.

Copy music and scan the destination folders first. During import, check the number of unmatched tracks and adjust folder matches. Matching uses title and duration, then folder and device media ID to disambiguate. A unique title and duration can match across folders. Ambiguous or missing tracks are skipped.

Merge keeps existing preferences, combines playlist entries by playlist ID, skips repeated history events and takes the larger daily app time. Replace resets the categories in the backup. Before Replace, the app writes a private recovery copy accessible on the same page. A later Replace overwrites that copy. Export separately before changing devices. Reopen the app after importing equalizer settings.

## Checks before stable release

- Search a song by artist and title in All Songs. Confirm that unrelated rows remain, then play the match and skip forward. Repeat inside a folder and a playlist.
- Exclude a scanned folder from All Songs, play it from Folders and check History. Verify Focus and Shuffle stay in scope.
- Check banner changes after relaunch. Try large text, light and dark wallpaper, landscape and a small phone.
- Check notification controls with the screen locked and with Bluetooth. Compare foreground and background listening statistics after pausing.
- Export and import into a second installation. Verify duplicates, missing files, manual remapping, replacement recovery and the restored queue.
- Verify a newer, correctly signed pre-release downloads. Exercise cancellation and rejection of mismatched packages before promoting any release.
