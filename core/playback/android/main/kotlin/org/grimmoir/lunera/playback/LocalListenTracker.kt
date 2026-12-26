package org.grimmoir.lunera.playback

/** Player callbacks run on the main thread. A pause ends a segment, not a listen. */
internal class LocalListenTracker(
    private val start: (String) -> Unit,
    private val elapsed: (String, Long) -> Unit,
) {
    private var song: String? = null
    private var since: Long? = null

    // A close command can arrive before Media3 dispatches its batched onEvents.
    fun finish(id: String?, playing: Boolean, now: Long) {
        if (playing && id != null) update(id, true, false, now)
        update(null, false, false, now)
    }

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
