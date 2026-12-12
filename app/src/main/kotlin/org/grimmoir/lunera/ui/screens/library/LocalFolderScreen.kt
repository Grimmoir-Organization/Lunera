/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package org.grimmoir.lunera.ui.screens.library
import org.grimmoir.lunera.ui.ios.compat.Icon
import com.composables.sfsymbols.SfSymbols
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import org.grimmoir.lunera.ui.component.sf
import org.grimmoir.lunera.ui.component.SymbolIcon
import androidx.compose.foundation.lazy.rememberLazyListState
import org.grimmoir.lunera.ui.component.ListScrollRail
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import org.grimmoir.lunera.ui.ios.compat.Button
import androidx.compose.material3.ButtonDefaults
import org.grimmoir.lunera.ui.ios.compat.IconButton
import org.grimmoir.lunera.ui.ios.compat.AppTheme
import org.grimmoir.lunera.ui.ios.compat.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.grimmoir.lunera.LocalDatabase
import org.grimmoir.lunera.LocalPlayerAwareWindowInsets
import org.grimmoir.lunera.LocalPlayerConnection
import org.grimmoir.lunera.R
import org.grimmoir.lunera.db.entities.Song
import org.grimmoir.lunera.extensions.toMediaItem
import org.grimmoir.lunera.playback.queues.ListQueue
import org.grimmoir.lunera.ui.component.LocalMenuState
import org.grimmoir.lunera.ui.component.SongListItem
import org.grimmoir.lunera.ui.component.SeededShimmerHero
import org.grimmoir.lunera.ui.menu.SongMenu
import org.grimmoir.lunera.ui.utils.bounceClick
import org.grimmoir.lunera.ui.theme.rememberGlobalAccentColors
import org.grimmoir.lunera.utils.LocalFolderIndex
import org.grimmoir.lunera.utils.listItemShape
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.text.font.FontWeight

/**
 * Every scanned song that lives in one on-device folder.
 *
 * The folder membership comes from MediaStore (the song table has no path
 * column); the rows themselves come from Room by id, so downloads, likes and
 * menus behave exactly as they do everywhere else.
 */
@Composable
fun LocalFolderScreen(
    navController: NavController,
    path: String,
    focusOnOpen: Boolean = false,
) {
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val playerConnection = LocalPlayerConnection.current ?: return

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val (accentColor, onAccentColor) = rememberGlobalAccentColors()

    val vm: LocalMusicViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val library by vm.songs.collectAsStateWithLifecycle()
    val lastPlayed by vm.lastPlayed.collectAsStateWithLifecycle()
    // Avoid a SQLite IN query for every track in a large folder and follow rescans.
    val songs by produceState(emptyList<Song>(), path, folders, library) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val byId = library.associateBy { it.id }
            folders.firstOrNull { it.path == path }?.songIds.orEmpty().mapNotNull(byId::get)
        }
    }
    val ids = remember(songs) { songs.map { it.id } }
    val lazyListState = rememberLazyListState()
    var focusRequest by remember { mutableIntStateOf(if (focusOnOpen) 1 else 0) }
    var highlighted by remember { mutableStateOf<String?>(null) }
    val focusId = mediaMetadata?.id ?: lastPlayed
    LaunchedEffect(focusRequest, ids, focusId) {
        if (focusRequest == 0 || focusId == null) return@LaunchedEffect
        val index = ids.indexOf(focusId)
        if (index < 0) return@LaunchedEffect
        val row = index + 3 // cover, title, play controls
        if (kotlin.math.abs(row - lazyListState.firstVisibleItemIndex) > 15) {
            lazyListState.scrollToItem((row - 2).coerceAtLeast(0))
        }
        lazyListState.animateScrollToItem(row, -lazyListState.layoutInfo.viewportEndOffset / 3)
        highlighted = focusId
        kotlinx.coroutines.delay(900)
        highlighted = null
        focusRequest = 0
    }

    fun playFolder(shuffle: Boolean) {
        val queueSongs = if (shuffle) songs.shuffled() else songs
        playerConnection.playQueue(
            ListQueue(items = queueSongs.map { it.toMediaItem() }, startIndex = 0),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
            if (songs.isNotEmpty()) {
                item(key = "folder_artwork") {
                    SeededShimmerHero(
                        thumbUrl = songs.firstOrNull()?.thumbnailUrl,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }

            item(key = "title") {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    text = path.substringAfter(':').substringAfterLast('/'),
                    style = AppTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                )
                if (focusId != null && focusId in ids) {
                    IconButton(onClick = { focusRequest++ }) {
                        SymbolIcon(symbol = sf("scope"), contentDescription = "Focus Song")
                    }
                }
                }
            }

            if (songs.isNotEmpty()) {
                item(key = "actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { playFolder(shuffle = false) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = onAccentColor,
                            ),
                        ) { Text(stringResource(R.string.play)) }
                        Button(
                            onClick = { playFolder(shuffle = true) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = onAccentColor,
                            ),
                        ) { Text(stringResource(R.string.shuffle)) }
                    }
                }
            }

            itemsIndexed(
                items = songs,
                key = { _, song -> song.id },
            ) { index, song ->
                val tint by animateColorAsState(if (highlighted == song.id) accentColor.copy(alpha = .24f) else Color.Transparent)
                SongListItem(
                    song = song,
                    isActive = song.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    showLikedIcon = false,
                    showDownloadIcon = false,
                    shape = listItemShape(index, songs.size),
                    trailingContent = {
                        IconButton(
                            onClick = {
                                menuState.show {
                                    SongMenu(
                                        originalSong = song,
                                        navController = navController,
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                        ) {
                            SymbolIcon(bounceOnEnter = true, symbol = sf("ellipsis"), contentDescription = null)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tint)
                        .bounceClick {
                            if (song.id == mediaMetadata?.id && AllSongsPolicy.sameQueue(ids, playerConnection.player.mediaItemCount) {
                                    playerConnection.player.getMediaItemAt(it).mediaId
                                }) {
                                playerConnection.togglePlayPause()
                            } else {
                                playerConnection.playQueue(
                                    ListQueue(items = songs.map { it.toMediaItem() }, startIndex = index),
                                )
                            }
                        },
                )
            }
        }

        // The folder keeps MediaStore's own order, which is not alphabetical, so the rail
        // is a proportional thumb.
        ListScrollRail(
            lazyListState = lazyListState,
            itemCount = songs.size,
            sectionIndexMap = null,
        )
    }
}
