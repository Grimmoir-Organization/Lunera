/** Copyright (C) 2026 Grimmoir Organization. SPDX-License-Identifier: GPL-3.0-only */
package org.grimmoir.lunera.ui.screens.library

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.grimmoir.lunera.LocalDatabase
import org.grimmoir.lunera.LocalPlayerConnection
import org.grimmoir.lunera.db.entities.*
import org.grimmoir.lunera.extensions.toMediaItem
import org.grimmoir.lunera.playback.queues.ListQueue
import org.grimmoir.lunera.ui.component.SymbolIcon
import org.grimmoir.lunera.ui.component.sf
import org.grimmoir.lunera.ui.ios.compat.AppTheme

internal fun <T> selectionRange(order: List<T>, anchor: T?, end: T): List<T> {
    val start = order.indexOfFirst { it == anchor }
    val last = order.indexOf(end)
    if (last < 0) return emptyList()
    if (start < 0) return listOf(end)
    return order.subList(minOf(start, last), maxOf(start, last) + 1)
}

@Composable
internal fun SelectionBar(
    count: Int, total: Int, onClose: () -> Unit, onAll: () -> Unit, onActions: () -> Unit
) {
    val colors = AppTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
        .background(colors.surface, RoundedCornerShape(22.dp)).padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { SymbolIcon(sf("xmark"), "Close selection", tint = colors.onSurface) }
        Text("$count selected", style = AppTheme.typography.titleSmall, color = colors.onSurface,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        TextButton(onClick = onAll) { Text(if (count == total) "Clear" else "Select all", color = colors.onSurface) }
        IconButton(onClick = onActions) {
            Box(Modifier.rotate(90f)) {
                SymbolIcon(sf("ellipsis"), "More actions", size = 20.dp, tint = colors.onSurface)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrackActions(
    tracks: List<Song>,
    playlistId: String? = null,
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val db = LocalDatabase.current.get()
    val player = LocalPlayerConnection.current ?: return
    val scope = rememberCoroutineScope()
    val colors = AppTheme.colorScheme
    val ids = remember(tracks) { tracks.map { it.id }.distinct() }
    var adding by remember { mutableStateOf(false) }
    var confirmRemoval by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val count = ids.size
    val label = if (count == 1) "1 song" else "$count songs"
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun perform(success: String? = null, action: suspend () -> Unit) {
        if (busy || tracks.isEmpty()) return
        busy = true
        scope.launch {
            try {
                action()
                success?.let { message(it) }
                onDone()
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message("Couldn’t complete the action. Try again.")
            } finally {
                busy = false
            }
        }
    }
    if (adding) {
        LocalAddToPlaylistDialog(ids, onSaved = onDone, onDismiss = onDismiss)
        return
    }
    if (confirmRemoval) {
        AlertDialog(onDismissRequest = { if (!busy) onDismiss() },
            title = { Text("Remove $label from this playlist?") },
            text = { Text("The audio files will stay on your device.") },
            dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    perform("Removed $label from playlist") {
                        val selected = ids.toHashSet()
                        withContext(Dispatchers.IO) {
                            db.withTransaction {
                                playlistSongMaps(requireNotNull(playlistId), 0)
                                    .filter { it.songId in selected }.forEach { delete(it) }
                            }
                        }
                    }
                }) { Text("Remove", color = colors.error) }
            })
        return
    }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !busy })
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheet,
        containerColor = colors.surface, contentColor = colors.onSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            Text("$count selected", style = AppTheme.typography.titleLarge, color = colors.onSurface,
                modifier = Modifier.padding(start = 22.dp, bottom = 12.dp))
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth()) else HorizontalDivider()
            fun items() = tracks.map { it.toMediaItem() }
            TrackAction("Play", "play.fill", busy) {
                perform { player.playQueue(ListQueue(title = "Selected songs", items = items())) }
            }
            TrackAction("Shuffle", "shuffle", busy) {
                perform { player.playQueue(ListQueue(title = "Selected songs", items = items().shuffled())) }
            }
            TrackAction("Play next", "text.line.first.and.arrowtriangle.forward", busy) {
                perform("Playing $label next") { player.playNext(items()) }
            }
            TrackAction("Add to queue", "text.append", busy) {
                perform("Added $label to queue") { player.addToQueue(items()) }
            }
            HorizontalDivider()
            TrackAction("Add to playlists", "text.badge.plus", busy) { adding = true }
            val unlike = tracks.all { it.song.liked }
            TrackAction(if (unlike) "Remove from Favourites" else "Add to Favourites", if (unlike) "heart.slash" else "heart", busy) {
                perform(if (unlike) "Removed from Favourites" else "Added to Favourites") {
                    withContext(Dispatchers.IO) {
                        db.withTransaction {
                            ids.chunked(400).forEach { batch ->
                                getSongsByIds(batch).forEach { row ->
                                    if (row.song.liked == unlike) update(row.song.localToggleLike())
                                }
                            }
                        }
                    }
                }
            }
            TrackAction("Share", "square.and.arrow.up", busy) {
                perform {
                    val uris = ArrayList(ids.map { Uri.parse(it) })
                    val share = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = "audio/*"
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                        clipData = ClipData("Audio", arrayOf("audio/*"), ClipData.Item(uris.first())).apply {
                            for (i in 1 until uris.size) addItem(ClipData.Item(uris[i]))
                        }
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(share, "Share $label"))
                }
            }
            if (playlistId != null) TrackAction("Remove from playlist", "minus.circle", busy, true) { confirmRemoval = true }
        }
    }
}

@Composable
private fun TrackAction(label: String, icon: String, busy: Boolean, destructive: Boolean = false, action: () -> Unit) {
    val colors = AppTheme.colorScheme
    val tint = if (destructive) colors.error else colors.onSurface
    Row(Modifier.fillMaxWidth().clickable(enabled = !busy, onClick = action)
        .heightIn(min = 52.dp).padding(horizontal = 22.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        SymbolIcon(sf(icon), null, size = 21.dp, tint = tint)
        Spacer(Modifier.width(18.dp))
        Text(label, color = tint, style = AppTheme.typography.titleMedium)
    }
}
