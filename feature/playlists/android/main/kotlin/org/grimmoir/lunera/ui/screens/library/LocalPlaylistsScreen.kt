/** Copyright (C) 2026 Grimmoir Organization. SPDX-License-Identifier: GPL-3.0-only */
package org.grimmoir.lunera.ui.screens.library

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import org.grimmoir.lunera.ui.ios.compat.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.grimmoir.lunera.LocalDatabase
import org.grimmoir.lunera.LocalPlayerConnection
import org.grimmoir.lunera.LocalPlayerAwareWindowInsets
import org.grimmoir.lunera.constants.PlaylistSortType
import org.grimmoir.lunera.constants.SongSortType
import org.grimmoir.lunera.db.MusicDatabase
import org.grimmoir.lunera.db.entities.*
import org.grimmoir.lunera.extensions.toMediaItem
import org.grimmoir.lunera.playback.queues.ListQueue
import org.grimmoir.lunera.ui.component.SymbolIcon
import org.grimmoir.lunera.ui.component.sf
import org.grimmoir.lunera.ui.component.LocalMenuState
import org.grimmoir.lunera.ui.menu.SongMenu
import org.grimmoir.lunera.ui.ios.compat.AppTheme
import java.time.LocalDateTime

private const val FAVOURITES = "favourites"
fun nextLocalPlaylistName(names: List<String>): String = "Playlist " + ((names.mapNotNull { Regex("^Playlist (\\d+)$").matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }.maxOrNull() ?: 0) + 1)

@Composable
private fun PlaylistNameDialog(defaultName: String, busy: Boolean = false, error: String? = null, onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf(defaultName) }
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { Text("Create playlist") }, text = {
        Column {
            OutlinedTextField(name, { name = it }, enabled = !busy, singleLine = true, label = { Text("Playlist name") })
            error?.let { Text(it, color = AppTheme.colorScheme.error) }
        }
    }, confirmButton = { TextButton(enabled = !busy && name.isNotBlank(), onClick = { onCreate(name.trim()) }) { Text(if (busy) "Creating…" else "Create") } }, dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } })
}


suspend fun createLocalPlaylist(database: MusicDatabase, requestedName: String? = null): PlaylistEntity = withContext(Dispatchers.IO) {
    var created: PlaylistEntity? = null
    database.withTransaction {
        val names = playlists(PlaylistSortType.CREATE_DATE, false).first().map { it.playlist.name }
        val next = (names.mapNotNull { Regex("^Playlist (\\d+)$").matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }.maxOrNull() ?: 0) + 1
        created = PlaylistEntity(name = requestedName?.trim()?.takeIf { it.isNotEmpty() } ?: "Playlist $next", isLocal = true, bookmarkedAt = LocalDateTime.now())
        insert(created!!)
    }
    created!!
}

suspend fun appendLocalSongs(database: MusicDatabase, playlistId: String, ids: List<String>) = withContext(Dispatchers.IO) {
    database.withTransaction {
        val existing = playlistSongIds(playlistId)
        var position = playlistSongs(playlistId).first().maxOfOrNull { it.map.position }?.plus(1) ?: 0
        ids.distinct().filterNot { it in existing }.forEach { id ->
            if (song(id).first()?.song?.isLocal == true) insert(PlaylistSongMap(playlistId = playlistId, songId = id, position = position++))
        }
    }
}

@Composable
fun LocalPlaylistsScreen(navController: NavController) {
    val db = LocalDatabase.current.get()
    val playlists by remember(db) { db.playlists(PlaylistSortType.CREATE_DATE, false) }.collectAsStateWithLifecycle(emptyList())
    val favourites by remember(db) { db.likedSongs(SongSortType.CREATE_DATE, true) }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var queues by remember { mutableStateOf(false) }
    if (queues) org.grimmoir.lunera.ui.menu.LocalSavedQueues(onDismiss = { queues = false })
    var creating by remember { mutableStateOf(false) }
    var creationDefault by remember { mutableStateOf<String?>(null) }
    var creationError by remember { mutableStateOf<String?>(null) }
    creationDefault?.let { initial -> PlaylistNameDialog(initial, creating, creationError, { creationDefault = null }, { name ->
        creating = true
        scope.launch {
            runCatching { createLocalPlaylist(db, name) }.onSuccess { creationDefault = null; navController.navigate("local_collection/${it.id}") }.onFailure { creationError = "Could not create playlist" }
            creating = false
        }
    }) }
    val insets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = maxOf(insets.calculateTopPadding(), 116.dp), bottom = insets.calculateBottomPadding() + 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { CollectionRow("Favourites", "${favourites.count { it.song.isLocal }} songs", "heart.fill") { navController.navigate("local_collection/$FAVOURITES") } }
        item { TextButton(onClick = { queues = true }) { Text("Saved queues") } }
        item {
            TextButton(enabled = !creating, onClick = { creationError = null; creationDefault = nextLocalPlaylistName(playlists.map { it.playlist.name }) }, modifier = Modifier.fillMaxWidth()) { SymbolIcon(sf("plus"), null); Spacer(Modifier.width(12.dp)); Text("Create playlist") }
        }
        items(playlists.filter { it.playlist.browseId == null }, key = { it.id }) { playlist ->
            CollectionRow(playlist.playlist.name, "${playlist.songCount} songs", "music.note.list") { navController.navigate("local_collection/${playlist.id}") }
        }
    }
}

@Composable
private fun CollectionRow(title: String, subtitle: String, symbol: String, onClick: () -> Unit) {
    Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), color = AppTheme.colorScheme.surfaceContainer.copy(alpha = .88f), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            SymbolIcon(sf(symbol), null, size = 24.dp, tint = if (symbol == "heart.fill") AppTheme.colorScheme.primary else AppTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) { Text(title, style = AppTheme.typography.titleMedium, color = AppTheme.colorScheme.onSurface); Text(subtitle, style = AppTheme.typography.bodySmall, color = AppTheme.colorScheme.onSurfaceVariant) }
            SymbolIcon(sf("chevron.right"), null, size = 16.dp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalCollectionScreen(navController: NavController, id: String, filterKind: String? = null) {
    val db = LocalDatabase.current.get()
    val connection = LocalPlayerConnection.current
    val favourites = id == FAVOURITES
    val filteredCollection = filterKind != null
    val localSongs by remember(db) { db.localSongs(SongSortType.NAME, false) }.collectAsStateWithLifecycle(emptyList())
    val playlist by remember(id) { db.playlist(id) }.collectAsStateWithLifecycle(null)
    val maps by remember(id) { db.playlistSongs(id) }.collectAsStateWithLifecycle(emptyList())
    val liked by remember(db) { db.likedSongs(SongSortType.CREATE_DATE, true) }.collectAsStateWithLifecycle(emptyList())
    val songs = when (filterKind) {
        "album" -> localSongs.filter { it.song.albumId == id }
        "artist" -> localSongs.filter { it.artists.any { artist -> artist.id == id } }
        else -> if (favourites) liked.filter { it.song.isLocal } else maps.map { it.song }.filter { it.song.isLocal }
    }.distinctBy { it.id }
    val title = when (filterKind) {
        "album" -> songs.firstOrNull()?.song?.albumName ?: "Album"
        "artist" -> songs.firstOrNull()?.artists?.firstOrNull { it.id == id }?.name ?: "Artist"
        else -> if (favourites) "Favourites" else playlist?.playlist?.name ?: "Playlist"
    }
    val scope = rememberCoroutineScope()
    val menu = LocalMenuState.current
    val insets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    var rename by remember { mutableStateOf(false) }
    var name by remember(title) { mutableStateOf(title) }
    var deleting by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    if (rename) AlertDialog(onDismissRequest = { rename = false }, title = { Text("Rename playlist") }, text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }) }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { playlist?.playlist?.let { db.query { update(it.copy(name = name.trim())) } }; rename = false }) { Text("Save") } }, dismissButton = { TextButton(onClick = { rename = false }) { Text("Cancel") } })
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, title = { Text("Delete playlist?") }, text = { Text("Your audio files will stay on this device") }, confirmButton = { TextButton(onClick = { playlist?.playlist?.let { db.query { delete(it) } }; deleting = false; navController.popBackStack() }) { Text("Delete", color = AppTheme.colorScheme.error) } }, dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } })
    if (adding) LocalSongPicker(existing = songs.map { it.id }.toSet(), onDismiss = { adding = false }, onSelected = { ids -> scope.launch { appendLocalSongs(db, id, ids); adding = false } })
    val feedback = remember(id) { SnackbarHostState() }
    val editable = !favourites && !filteredCollection
    Box(Modifier.fillMaxSize()) {
    LocalSongsScreen(navController, songs, "${filterKind ?: "playlist"}:$id", title,
        art = playlist?.playlist?.thumbnailUrl, actions = {
            if (!favourites && !filteredCollection) FlowRow {
                TextButton(onClick = { adding = true }) { Text("Add songs") }
                TextButton(onClick = { rename = true }) { Text("Rename") }
                TextButton(onClick = { deleting = true }) { Text("Delete") }
            }
            if (songs.isEmpty()) Text(if (favourites) "Tap the heart on a song to find it here" else "Add songs to this playlist", modifier = Modifier.padding(vertical = 32.dp))
        },
        editablePlaylistId = if (editable) id else null,
        onMoveTrack = if (!editable) null else { order ->
            db.transaction {
                val rows = playlistSongMaps(id, 0)
                val byId = rows.associateBy { it.songId }
                val visible = order.toSet()
                val slots = rows.filter { it.songId in visible }
                if (slots.size == order.size && order.all { it in byId }) {
                    order.forEachIndexed { index, track ->
                        val row = byId.getValue(track)
                        val position = slots[index].position
                        if (row.position != position) update(row.copy(position = position))
                    }
                }
            }
        },
        onRemoveTrack = if (!editable) null else { track ->
            scope.launch {
                val removed = withContext(Dispatchers.IO) {
                    var old: PlaylistSongMap? = null
                    db.withTransaction {
                        old = playlistSongMaps(id, 0).firstOrNull { it.songId == track }
                        old?.let { delete(it) }
                    }
                    old
                } ?: return@launch
                feedback.currentSnackbarData?.dismiss()
                if (feedback.showSnackbar("Removed from playlist", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                    db.transaction {
                        val rows = playlistSongMaps(id, 0)
                        if (rows.none { it.songId == track }) {
                            rows.filter { it.position >= removed.position }.asReversed().forEach {
                                update(it.copy(position = it.position + 1))
                            }
                            insert(removed)
                        }
                    }
                }
            }
        },
        rowActions = { song, _ ->
            if (favourites && !filteredCollection) IconButton(onClick = { db.query { update(song.song.localToggleLike()) } }) {
                SymbolIcon(sf("heart.fill"), "Remove from Favourites")
            }
        })
        SnackbarHost(feedback, Modifier.align(Alignment.BottomCenter).padding(bottom = insets.calculateBottomPadding() + 16.dp))
    }
}

@Composable
private fun LocalSongPicker(existing: Set<String>, onDismiss: () -> Unit, onSelected: (List<String>) -> Unit) {
    val db = LocalDatabase.current.get()
    val songs by remember(db) { db.localSongs(SongSortType.NAME, false) }.collectAsStateWithLifecycle(emptyList())
    var selected by remember { mutableStateOf(setOf<String>()) }
    var search by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add songs") }, text = {
        Column {
            OutlinedTextField(search, { search = it }, singleLine = true, placeholder = { Text("Search") })
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(songs.filter { it.id !in existing && it.song.title.contains(search, true) }, key = { it.id }) { song ->
                    Row(Modifier.fillMaxWidth().toggleable(value = song.id in selected, role = Role.Checkbox, onValueChange = { checked -> selected = if (checked) selected + song.id else selected - song.id }).heightIn(min = 48.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(song.id in selected, null); Spacer(Modifier.width(8.dp)); Text(song.song.title, color = AppTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }, confirmButton = { TextButton(enabled = selected.isNotEmpty(), onClick = { onSelected(selected.toList()) }) { Text("Add (${selected.size})") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalAddToPlaylistDialog(songIds: List<String>, onDismiss: () -> Unit) =
    LocalAddToPlaylistDialog(songIds, onDismiss, onDismiss)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocalAddToPlaylistDialog(songIds: List<String>, onSaved: () -> Unit, onDismiss: () -> Unit) {
    val db = LocalDatabase.current.get()
    val context = LocalContext.current
    val lists by remember(db) { db.playlists(PlaylistSortType.CREATE_DATE, false) }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val ids = remember(songIds) { songIds.distinct() }
    val track by remember(ids) { db.song(ids.firstOrNull()) }.collectAsStateWithLifecycle(null)
    val counts by produceState<Map<String, Int>?>(null, ids, lists) {
        value = withContext(Dispatchers.IO) {
            if (ids.size == 1) db.playlistSongMaps(ids.first()).associate { it.playlistId to 1 }
            else lists.associate { list ->
                list.id to ids.chunked(400).sumOf { batch -> db.playlistDuplicates(list.id, batch).distinct().size }
            }
        }
    }
    var selected by remember(ids) { mutableStateOf(emptySet<String>()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    val colors = AppTheme.colorScheme
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !busy })
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheet,
        containerColor = colors.surface, contentColor = colors.onSurface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text("Add to playlists", style = AppTheme.typography.titleLarge, color = colors.onSurface)
            Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val title = if (ids.size == 1) track?.song?.title.orEmpty() else "${ids.size} songs"
                if (ids.size == 1) coil3.compose.AsyncImage(model = track?.song?.thumbnailUrl,
                    contentDescription = null, modifier = Modifier.size(44.dp))
                Column(Modifier.padding(start = 10.dp)) {
                    Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, color = colors.onSurface)
                    if (ids.size == 1) Text(track?.artists?.joinToString { it.name }.orEmpty().ifBlank { "Unknown artist" },
                        color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            TextButton(enabled = !busy, onClick = { error = null; creating = true }) { Text("+  Create new playlist") }
            HorizontalDivider()
            LazyColumn(Modifier.weight(1f, fill = false)) {
                items(lists.filter { it.playlist.browseId == null }, key = { it.id }) { list ->
                    val count = counts?.get(list.id) ?: 0
                    val existing = count == ids.size
                    val checked = existing || list.id in selected
                    Row(Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox,
                        enabled = !busy && !existing && counts != null,
                        onValueChange = { selected = if (it) selected + list.id else selected - list.id })
                        .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        SymbolIcon(sf("music.note.list"), null, tint = colors.onSurfaceVariant)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(list.playlist.name, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val hint = when {
                                existing -> " · Already added"
                                count > 0 -> " · $count already added"
                                else -> ""
                            }
                            Text("${list.songCount} songs$hint", color = colors.onSurfaceVariant, style = AppTheme.typography.bodySmall)
                        }
                        Checkbox(checked, null, enabled = !existing && !busy)
                    }
                }
            }
            error?.let { Text(it, color = colors.error) }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
                Button(enabled = !busy && selected.isNotEmpty(), onClick = {
                    if (!busy) {
                        busy = true
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    db.withTransaction {
                                        val local = ids.chunked(400).flatMap { batch ->
                                            getSongsByIds(batch).filter { it.song.isLocal }.map { it.id }
                                        }.toHashSet()
                                        val valid = ids.filter { it in local }
                                        check(valid.size == ids.size)
                                        for (target in selected) {
                                            check(playlist(target).first() != null)
                                            val existing = playlistSongIds(target).toSet()
                                            var next = (playlistSongMaps(target, 0).lastOrNull()?.position ?: -1) + 1
                                            valid.filterNot { it in existing }.forEach {
                                                insert(PlaylistSongMap(playlistId = target, songId = it, position = next++))
                                            }
                                        }
                                    }
                                }
                            }.onSuccess {
                                val message = if (selected.size == 1) "Added to " + lists.firstOrNull { it.id in selected }?.playlist?.name.orEmpty()
                                    else "Added to ${selected.size} playlists"
                                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                                onSaved()
                            }.onFailure { error = "Could not add songs. Try again." }
                            busy = false
                        }
                    }
                }) { Text("OK") }
            }
        }
    }
    if (creating) PlaylistNameDialog(nextLocalPlaylistName(lists.map { it.playlist.name }), busy, error, { creating = false }) { name ->
        busy = true
        scope.launch {
            runCatching { createLocalPlaylist(db, name) }.onSuccess {
                selected = selected + it.id
                creating = false
            }.onFailure { error = "Could not create playlist" }
            busy = false
        }
    }
}
