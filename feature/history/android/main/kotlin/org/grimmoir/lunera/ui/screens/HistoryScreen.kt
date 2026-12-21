/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package org.grimmoir.lunera.ui.screens
import androidx.compose.foundation.layout.Column
import org.grimmoir.lunera.ui.component.LocalGlassEffectConfig
import org.grimmoir.lunera.ui.component.hasCustomHomeBackground
import org.grimmoir.lunera.ui.component.liquidGlass
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import org.grimmoir.lunera.ui.ios.compat.LocalContentColor
import org.grimmoir.lunera.ui.ios.foundation.IosTheme
import org.grimmoir.lunera.ui.ios.compat.Icon
import org.grimmoir.lunera.ui.ios.compat.OutlinedTextField as TextField
import androidx.compose.ui.res.painterResource
import org.grimmoir.lunera.ui.ios.compat.IconButton as CupertinoIconButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import org.grimmoir.lunera.ui.component.sf
import org.grimmoir.lunera.ui.component.SymbolIcon
import org.grimmoir.lunera.ui.utils.appTopBarWindowInsets
import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import org.grimmoir.lunera.ui.ios.compat.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import org.grimmoir.lunera.ui.ios.compat.AppTheme
import org.grimmoir.lunera.ui.ios.compat.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachReversed
import androidx.activity.compose.LocalActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavController
import com.music.innertube.utils.parseCookieString
import org.grimmoir.lunera.ui.utils.combinedBounceClick
import org.grimmoir.lunera.LocalPlayerAwareWindowInsets
import org.grimmoir.lunera.LocalLocalOnlyMode
import org.grimmoir.lunera.LocalPlayerConnection
import org.grimmoir.lunera.R
import com.composables.sfsymbols.monochrome.SFMagnifyingglass
import com.composables.sfsymbols.monochrome.SFXmark
import org.grimmoir.lunera.constants.HistorySource
import org.grimmoir.lunera.constants.InnerTubeCookieKey
import org.grimmoir.lunera.extensions.metadata
import org.grimmoir.lunera.extensions.toMediaItem
import org.grimmoir.lunera.models.toMediaMetadata
import org.grimmoir.lunera.playback.queues.ListQueue
import org.grimmoir.lunera.playback.queues.YouTubeQueue
import org.grimmoir.lunera.ui.component.ChipsRow
import org.grimmoir.lunera.ui.component.LocalMenuState
import org.grimmoir.lunera.ui.component.SongListItem
import org.grimmoir.lunera.ui.component.YouTubeListItem
import org.grimmoir.lunera.ui.component.GlassCircleButton
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import org.grimmoir.lunera.ui.component.shapes.ContinuousRoundedRectangle
import androidx.compose.ui.text.style.TextAlign
import org.grimmoir.lunera.ui.menu.SelectionMediaMetadataMenu
import org.grimmoir.lunera.ui.menu.SongMenu
import org.grimmoir.lunera.ui.menu.YouTubeSongMenu
import org.grimmoir.lunera.ui.utils.backToMain
import org.grimmoir.lunera.utils.listItemShape
import org.grimmoir.lunera.utils.rememberPreference
import org.grimmoir.lunera.viewmodels.DateAgo
import org.grimmoir.lunera.viewmodels.HistoryViewModel
import java.time.format.DateTimeFormatter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect

@SuppressLint("LocalContextGetResourceValueCall")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
    navController: NavController,
    viewModel: HistoryViewModel = hiltViewModel(LocalActivity.current as ViewModelStoreOwner),
) {
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.playbackActive.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

    var inSelectMode by rememberSaveable { mutableStateOf(false) }
    val selection = rememberSaveable(
        saver = listSaver<MutableList<Long>, Long>(
            save = { it.toList() },
            restore = { it.toMutableStateList() }
        )
    ) { mutableStateListOf() }
    val onExitSelectionMode = {
        inSelectMode = false
        selection.clear()
    }

    var isSearching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isSearching) {
        if (isSearching) {
            focusRequester.requestFocus()
        }
    }
    if (isSearching) {
        BackHandler {
            isSearching = false
            query = TextFieldValue()
        }
    } else if (inSelectMode) {
        BackHandler(onBack = onExitSelectionMode)
    }

    val historySource by viewModel.historySource.collectAsStateWithLifecycle()

    val filteredRemoteContent by viewModel.filteredRemoteContent.collectAsStateWithLifecycle()
    val filteredEvents by viewModel.filteredEvents.collectAsStateWithLifecycle()
    val allEvents by viewModel.filteredFlatEvents.collectAsStateWithLifecycle()

    LaunchedEffect(query.text) {
        viewModel.searchQuery.value = query.text
    }

    val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
    val isLoggedIn = !LocalLocalOnlyMode.current && remember(innerTubeCookie) {
        "SAPISID" in parseCookieString(innerTubeCookie)
    }

    @SuppressLint("LocalContextGetResourceValueCall")
    fun dateAgoToString(dateAgo: DateAgo): String {
        return when (dateAgo) {
            DateAgo.Today -> context.getString(R.string.today)
            DateAgo.Yesterday -> context.getString(R.string.yesterday)
            DateAgo.ThisWeek -> context.getString(R.string.this_week)
            DateAgo.LastWeek -> context.getString(R.string.last_week)
            is DateAgo.Other -> dateAgo.date.format(DateTimeFormatter.ofPattern("yyyy/MM"))
        }
    }

    LaunchedEffect(allEvents) {
        selection.fastForEachReversed { eventId ->
            if (allEvents.find { it.event.id == eventId } == null) {
                selection.remove(eventId)
            }
        }
    }

    val lazyListState = rememberLazyListState()
    LaunchedEffect(query.text) {
        if (lazyListState.firstVisibleItemIndex != 0) lazyListState.scrollToItem(0)
    }

    LaunchedEffect(lazyListState, historySource) {
        snapshotFlow {
            lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index to
                lazyListState.layoutInfo.totalItemsCount
        }.collect { (lastVisible, totalItems) ->
            if (historySource == HistorySource.LOCAL && lastVisible != null && lastVisible >= totalItems - 10) {
                viewModel.loadMoreEvents()
            }
        }
    }

    // A new cover or search result must not change the entire screen's contrast.
    val colors = IosTheme.colors
    val wallpaper = hasCustomHomeBackground()
    val onTint = colors.label
    val rowSurface = colors.secondarySystemGroupedBackground.copy(alpha = if (wallpaper) 0.32f else 0.94f)
    // One stationary wallpaper sample for the whole list, independent of row count.
    val historySurface = if (wallpaper) Modifier.liquidGlass(
        config = LocalGlassEffectConfig.current, applyEdgeEffects = false, outerShadow = false
    ) else Modifier.background(colors.systemGroupedBackground)
    val chromeShape = ContinuousRoundedRectangle(percent = 50)
    val canShuffle = if (historySource == HistorySource.REMOTE)
        filteredRemoteContent?.any { it.songs.isNotEmpty() } == true else allEvents.isNotEmpty()
    fun shuffleHistory() {
        if (historySource == HistorySource.REMOTE && filteredRemoteContent != null) {
            val songs = filteredRemoteContent?.flatMap { it.songs } ?: emptyList()
            if (songs.isNotEmpty()) {
                playerConnection.playQueue(
                    ListQueue(
                        title = context.getString(R.string.history),
                        items = songs.map { it.toMediaItem() }.shuffled()
                    )
                )
            }
        } else {
            playerConnection.playQueue(
                ListQueue(
                    title = context.getString(R.string.history),
                    items = allEvents.map { it.song.toMediaItem() }.shuffled()
                )
            )
        }
    }

    CompositionLocalProvider(LocalContentColor provides onTint) {
        Column(Modifier.fillMaxSize().then(historySurface)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.systemGroupedBackground.copy(alpha = if (wallpaper) 0.16f else 0.94f))
                    .windowInsetsPadding(appTopBarWindowInsets())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (inSelectMode) {
                    GlassCircleButton(forceFlat = true, applyAdditiveChrome = false, onClick = onExitSelectionMode) {
                        SymbolIcon(symbol = sf("SFXmark"), contentDescription = null)
                    }

                    Text(
                        text = pluralStringResource(R.plurals.n_selected, selection.size, selection.size),
                        style = AppTheme.typography.titleMedium,
                        color = onTint,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(chromeShape)
                            .background(onTint.copy(alpha = 0.08f), chromeShape)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Checkbox(
                            checked = selection.size == allEvents.size && selection.isNotEmpty(),
                            onCheckedChange = {
                                if (selection.size == allEvents.size) {
                                    selection.clear()
                                } else {
                                    selection.clear()
                                    selection.addAll(allEvents.map { it.event.id })
                                }
                            }
                        )
                        CupertinoIconButton(
                            enabled = selection.isNotEmpty(),
                            onClick = {
                                menuState.show {
                                    SelectionMediaMetadataMenu(
                                        songSelection = selection.mapNotNull { eventId ->
                                            allEvents.find { it.event.id == eventId }?.song?.toMediaItem()?.metadata
                                        },
                                        onDismiss = menuState::dismiss,
                                        clearAction = onExitSelectionMode,
                                        currentItems = emptyList()
                                    )
                                }
                            }
                        ) {
                            SymbolIcon(symbol = sf("ellipsis"), contentDescription = null)
                        }
                    }
                } else if (isSearching) {
                    GlassCircleButton(forceFlat = true, applyAdditiveChrome = false,
                        onClick = {
                            isSearching = false
                            query = TextFieldValue()
                        },
                    ) {
                        SymbolIcon(symbol = sf("chevron.left"), contentDescription = "Back", tint = onTint)
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.search),
                                    style = AppTheme.typography.titleMedium,
                                    color = onTint.copy(alpha = 0.6f)
                                )
                            },
                            singleLine = true,
                            textStyle = AppTheme.typography.titleMedium.copy(color = onTint),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent,
                                cursorColor = onTint,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                } else {
                    GlassCircleButton(forceFlat = true, applyAdditiveChrome = false,
                        onClick = {
                            if (isSearching) {
                                isSearching = false
                                query = TextFieldValue()
                            } else {
                                navController.navigateUp()
                            }
                        },
                        onLongClick = {
                            if (!isSearching) {
                                navController.backToMain()
                            }
                        }
                    ) {
                        SymbolIcon(symbol = sf("chevron.left"), contentDescription = "Back", tint = onTint)
                    }

                    Text(stringResource(R.string.history),
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        style = AppTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        color = onTint, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if (canShuffle) {
                        CupertinoIconButton(onClick = ::shuffleHistory) {
                            Icon(painterResource(R.drawable.shuffle), stringResource(R.string.shuffle),
                                modifier = Modifier.size(22.dp), tint = onTint)
                        }
                    }

                    GlassCircleButton(forceFlat = true, applyAdditiveChrome = false, onClick = { isSearching = true }) {
                        SymbolIcon(symbol = sf("SFMagnifyingglass"), contentDescription = stringResource(R.string.search), tint = onTint)
                    }
                }
            }

            LazyColumn(
                state = lazyListState,
                overscrollEffect = null,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                    .asPaddingValues(),
            ) {
                if (isLoggedIn) item(key = "chips_row") {
                    ChipsRow(
                        chips = if (isLoggedIn) listOf(
                            HistorySource.LOCAL to stringResource(R.string.local_history),
                            HistorySource.REMOTE to stringResource(R.string.remote_history),
                        ) else {
                            listOf(HistorySource.LOCAL to stringResource(R.string.local_history))
                        },
                        currentValue = historySource,
                        onValueUpdate = {
                            viewModel.historySource.value = it
                            if (it == HistorySource.REMOTE){
                                viewModel.fetchRemoteHistory()
                            }
                        }
                    )
                }

                if (historySource == HistorySource.REMOTE && isLoggedIn) {
                    filteredRemoteContent?.forEach { section ->
                        item(contentType = "date_header") {
                            HistoryDate(section.title, section.songs.size)
                        }

                        // Use song IDs, not list positions, so filtering does not recreate rows.
                        // Occurrence counts only distinguish duplicate songs in the same section.
                        val songKeys = buildList(section.songs.size) {
                            val seen = HashMap<String, Int>()
                            section.songs.forEach { song ->
                                val occurrence = seen[song.id] ?: 0
                                seen[song.id] = occurrence + 1
                                add("${section.title}_${song.id}_$occurrence")
                            }
                        }
                        itemsIndexed(
                            items = section.songs,
                            key = { index, _ -> songKeys[index] },
                            contentType = { _, _ -> "history_song" },
                        ) { index, song ->
                            YouTubeListItem(
                                item = song,
                                isActive = song.id == mediaMetadata?.id,
                                isPlaying = isPlaying,
                                shape = listItemShape(index, section.songs.size),
                                flat = true,
                                trailingContent = {
                                    CupertinoIconButton(
                                        onClick = {
                                            menuState.show {
                                                YouTubeSongMenu(
                                                    song = song,
                                                    navController = navController,
                                                    onDismiss = menuState::dismiss,
                                                    onHistoryRemoved = {
                                                        viewModel.fetchRemoteHistory()
                                                    }
                                                )
                                            }
                                        }
                                    ) {
                                        SymbolIcon(symbol = sf("ellipsis"), contentDescription = stringResource(R.string.more_options))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .clip(listItemShape(index, section.songs.size, 18.dp))
                                    .background(rowSurface)
                                    .combinedBounceClick(
                                        onClick = {
                                            if (song.id == mediaMetadata?.id) {
                                                playerConnection.togglePlayPause()
                                            } else {
                                                playerConnection.playQueue(
                                                    YouTubeQueue.radio(song.toMediaMetadata())
                                                )
                                            }
                                        },
                                        onLongClick = {
                                            menuState.show {
                                                YouTubeSongMenu(
                                                    song = song,
                                                    navController = navController,
                                                    onDismiss = menuState::dismiss,
                                                    onHistoryRemoved = {
                                                        viewModel.fetchRemoteHistory()
                                                    }
                                                )
                                            }
                                        }
                                    )
                            )
                        }
                    }
                } else {
                    if (filteredEvents.isEmpty()) {
                        item(key = "empty_history") {
                            Text(
                                text = stringResource(
                                    if (query.text.isBlank()) R.string.no_listening_history
                                    else R.string.no_results_found,
                                ),
                                modifier = Modifier.fillMaxWidth().padding(16.dp)
                                    .background(colors.secondarySystemGroupedBackground, ContinuousRoundedRectangle(18.dp))
                                    .padding(20.dp),
                                color = onTint,
                            )
                        }
                    }
                    filteredEvents.forEach { (dateAgo, dateEvents) ->
                        item(contentType = "date_header") {
                            HistoryDate(dateAgoToString(dateAgo), dateEvents.size)
                        }

                        itemsIndexed(
                            items = dateEvents,
                            key = { _, event -> event.event.id },
                            contentType = { _, _ -> "history_event" },
                        ) { index, event ->
                            val onCheckedChange: (Boolean) -> Unit = remember(event.event.id) {
                                { checked ->
                                    if (checked) {
                                        selection.add(event.event.id)
                                    } else {
                                        selection.remove(event.event.id)
                                    }
                                }
                            }

                            SongListItem(
                                song = event.song,
                                isActive = event.song.id == mediaMetadata?.id,
                                isPlaying = isPlaying,
                                showInLibraryIcon = false,
                                subtitleColor = onTint.copy(alpha = 0.72f),
                                showDownloadIcon = false,
                                shape = listItemShape(index, dateEvents.size),
                                flat = true,
                                trailingContent = {
                                    if (inSelectMode) {
                                        Checkbox(
                                            checked = event.event.id in selection,
                                            onCheckedChange = onCheckedChange
                                        )
                                    } else {
                                        CupertinoIconButton(
                                            onClick = {
                                                menuState.show {
                                                    SongMenu(
                                                        originalSong = event.song,
                                                        event = event.event,
                                                        navController = navController,
                                                        onDismiss = menuState::dismiss
                                                    )
                                                }
                                            }
                                        ) {
                                            SymbolIcon(symbol = sf("ellipsis"), contentDescription = stringResource(R.string.more_options))
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .clip(listItemShape(index, dateEvents.size, 18.dp))
                                    .background(rowSurface)
                                    .combinedBounceClick(
                                        onClick = {
                                            if (inSelectMode) {
                                                onCheckedChange(event.event.id !in selection)
                                            } else if (event.song.id == mediaMetadata?.id) {
                                                playerConnection.togglePlayPause()
                                            } else {
                                                playerConnection.playQueue(
                                                    ListQueue(
                                                        title = dateAgoToString(dateAgo),
                                                        items = dateEvents.map { it.song.toMediaItem() },
                                                        startIndex = index
                                                    )
                                                )
                                            }
                                        },
                                        onLongClick = {
                                            if (!inSelectMode) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inSelectMode = true
                                                onCheckedChange(true)
                                            }
                                        }
                                    )
                            )
                        }
                    }
                }

                item(key = "bottom_spacer_history") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

        }
    }
}

@Composable
private fun HistoryDate(title: String, count: Int) {
    val colors = IosTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f), color = colors.label,
            style = IosTheme.typography.headline, fontWeight = FontWeight.SemiBold)
        Text(count.toString(), color = colors.secondaryLabel, style = IosTheme.typography.footnote,
            modifier = Modifier.background(colors.systemFill, ContinuousRoundedRectangle(percent = 50))
                .padding(horizontal = 10.dp, vertical = 3.dp))
    }
}
