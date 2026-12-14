/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("DEPRECATION")
package org.grimmoir.lunera.playback

import androidx.media3.common.Player
import androidx.media3.common.C

/** Counts upcoming items in playback order, stopping once there are more than [limit]. */
internal fun remainingInPlayOrder(player: Player, limit: Int): Int {
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return 0
    val shuffled = player.shuffleModeEnabled
    var index = player.currentMediaItemIndex
    var remaining = 0
    while (remaining <= limit) {
        index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffled)
        if (index == C.INDEX_UNSET) break
        remaining++
    }
    return remaining
}
