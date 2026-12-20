package org.grimmoir.lunera.playback

/** Player callbacks run on the main thread. A pause ends a segment, not a listen. */
internal class LocalListenTracker(
    private val start: (String) -> Unit,
    private val elapsed: (String, Long) -> Unit,
) {
    private var song: String? = null
    private var since: Long? = null

    fun update(id: String?, playing: Boolean, newItem: Boolean, now: Long) {
        val changed = newItem || id != song
        val previous = song
        if (previous != null && (changed || !playing)) {
            since?.let { if (now > it) elapsed(previous, now - it) }
            since = null
        }
        if (changed) song = null
        if (playing && id != null && since == null) {
            if (song == null) start(id)
            song = id
            since = now
        }
    }
}
