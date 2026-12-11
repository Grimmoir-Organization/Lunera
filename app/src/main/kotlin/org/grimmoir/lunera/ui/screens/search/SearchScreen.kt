package org.grimmoir.lunera.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.grimmoir.lunera.LocalDatabase
import org.grimmoir.lunera.LocalPlayerAwareWindowInsets
import org.grimmoir.lunera.LocalPlayerConnection
import org.grimmoir.lunera.R
import org.grimmoir.lunera.db.entities.Song
import org.grimmoir.lunera.extensions.toMediaItem
import org.grimmoir.lunera.playback.queues.ListQueue
import org.grimmoir.lunera.ui.component.LocalMenuState
import org.grimmoir.lunera.ui.component.LocalNavSearchState
import org.grimmoir.lunera.ui.component.SymbolIcon
import org.grimmoir.lunera.ui.component.sf
import org.grimmoir.lunera.ui.ios.compat.AppTheme
import org.grimmoir.lunera.ui.ios.compat.IconButton
import org.grimmoir.lunera.ui.ios.compat.Text
import org.grimmoir.lunera.ui.menu.SongMenu

@Composable
fun SearchScreen(navController: NavController) {
    val db = LocalDatabase.current.get()
    val songs by remember(db) { db.localSongsByNameAsc() }.collectAsStateWithLifecycle(null)
    val search = LocalNavSearchState.current
    val query = search.query.text.trim()
    val terms = remember(query) { localSongSearchTerms(query) }
    val results by key(query) {
        produceState<List<Song>?>(null, songs, terms) {
            value = songs?.let { library ->
                if (terms.isEmpty()) {
                    library
                } else {
                    withContext(Dispatchers.Default) {
                        library.filter { song ->
                            ensureActive()
                            matchesLocalSongSearch(
                                terms,
                                song.title,
                                song.artists.map { it.name },
                                song.song.albumName ?: song.album?.title,
                            )
                        }
                    }
                }
            }
        }
    }

    val player = LocalPlayerConnection.current
    val menu = LocalMenuState.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val insets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    val searchTitle = stringResource(R.string.search)
    val matchingSongs = results.orEmpty()
    val listState = rememberLazyListState()
    LaunchedEffect(query) { listState.scrollToItem(0) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = insets.calculateStartPadding(layoutDirection) + 16.dp,
            end = insets.calculateEndPadding(layoutDirection) + 16.dp,
            top = maxOf(insets.calculateTopPadding(), 116.dp),
            bottom = insets.calculateBottomPadding() + 16.dp,
        ),
    ) {
        item(key = "search_header") {
            Text(
                text = when {
                    query.isEmpty() -> stringResource(R.string.search_library)
                    results == null -> stringResource(R.string.search)
                    else -> pluralStringResource(R.plurals.n_song, matchingSongs.size, matchingSongs.size)
                },
                modifier = Modifier.padding(vertical = 16.dp),
                color = AppTheme.colorScheme.onSurfaceVariant,
            )
        }
        itemsIndexed(matchingSongs, key = { _, song -> song.id }) { index, song ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = player != null) {
                        focus.clearFocus()
                        keyboard?.hide()
                        search.onCloseKeyboard()
                        player?.playQueue(ListQueue(searchTitle, matchingSongs.map { it.toMediaItem() }, index))
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(song.title, maxLines = 2)
                    Text(
                        song.artists.joinToString { it.name },
                        style = AppTheme.typography.bodySmall,
                        color = AppTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { menu.show { SongMenu(song, navController = navController, onDismiss = menu::dismiss) } }) {
                    SymbolIcon(sf("ellipsis"), "Song options")
                }
            }
        }
        if (results?.isEmpty() == true && query.isNotEmpty()) {
            item(key = "search_empty") {
                Text(stringResource(R.string.no_results_found), modifier = Modifier.padding(vertical = 32.dp))
            }
        }
    }
}
