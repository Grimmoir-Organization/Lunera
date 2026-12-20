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
    LocalSongsScreen(navController, songs, "folder:$path",
        folders.firstOrNull { it.path == path }?.name ?: path.trimEnd('/').substringAfterLast('/'),
        focusOnOpen = focusOnOpen, viewModel = vm,
        actions = { if (songs.isEmpty()) Text("No songs in this folder") })
}
