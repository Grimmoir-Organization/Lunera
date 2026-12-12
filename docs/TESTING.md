# Lunera 2.0 checks

Use two local folders with distinct songs. The short MP3s in tests/fixtures can be used for track changes. Include one long song to test background playback.

- Deny audio permission, retry and grant. Check the scan picker. Exclude one folder in Settings → All Songs folders. Verify its songs appear in Folders and can be played there.
- Play the excluded folder, then shuffle it. Check Queue, next, previous and repeat. Open All Songs and tap Focus Song. Verify the excluded song is highlighted in its folder and the queue does not change.
- Play from All Songs and the excluded folder. Check both songs in History after restarting.
- Search title, artist, album and punctuation. Clear the search and rapidly switch tabs. Test navigation with a large library.
- Check favorites, playlist membership, local lyric import and sleep timer. Disconnect headphones during playback.
- On Android 15, tap the media panel Close button. Confirm no active session or notification returns after swiping the activity away. Repeat with music playing and no Close action. Confirm playback continues.
- Disable automatic checks. Verify airplane-mode playback and reconnection without a library reset.
- Measure frame times, heap retention and screen-off battery use on physical devices. Emulator latency is not representative.
