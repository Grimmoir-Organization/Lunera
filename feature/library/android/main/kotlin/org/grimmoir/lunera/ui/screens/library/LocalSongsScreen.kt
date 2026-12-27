/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package org.grimmoir.lunera.ui.screens.library
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.graphics.Color
import org.grimmoir.lunera.ui.component.HideOnScrollFAB
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.composables.sfsymbols.SfSymbols
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import org.grimmoir.lunera.db.entities.Song
import org.grimmoir.lunera.ui.screens.search.*
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.res.painterResource
import org.grimmoir.lunera.ui.component.LargeScreenTitle
import org.grimmoir.lunera.ui.component.TopFadeBlur
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import org.grimmoir.lunera.utils.LuneraLibraryMonitor

import androidx.compose.foundation.background
import org.grimmoir.lunera.ui.component.sf
import org.grimmoir.lunera.ui.component.SymbolIcon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.PaddingValues
import org.grimmoir.lunera.ui.utils.fadingEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import org.grimmoir.lunera.ui.ios.compat.IconButton
import org.grimmoir.lunera.ui.ios.compat.AppTheme
import org.grimmoir.lunera.ui.ios.compat.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.grimmoir.lunera.LocalPlayerAwareWindowInsets
import org.grimmoir.lunera.LocalPlayerConnection
import org.grimmoir.lunera.R
import org.grimmoir.lunera.constants.LocalSongSortDescendingKey
import org.grimmoir.lunera.constants.LocalSongSortTypeKey
import org.grimmoir.lunera.constants.ShowHistoryButtonKey
import org.grimmoir.lunera.constants.SongSortType
import org.grimmoir.lunera.extensions.toMediaItem
import org.grimmoir.lunera.playback.queues.ListQueue
import org.grimmoir.lunera.ui.component.ListScrollRail
import org.grimmoir.lunera.ui.component.LocalMenuState
import org.grimmoir.lunera.ui.component.SongListItem
import org.grimmoir.lunera.ui.component.SortOption
import org.grimmoir.lunera.ui.component.SortPopupButton
import org.grimmoir.lunera.ui.component.buildAlphabetSectionIndex
import org.grimmoir.lunera.ui.menu.SongMenu
import org.grimmoir.lunera.ui.theme.AppleTokens
import org.grimmoir.lunera.ui.utils.combinedBounceClick
import org.grimmoir.lunera.utils.listItemShape
import org.grimmoir.lunera.utils.rememberEnumPreference
import org.grimmoir.lunera.utils.rememberPreference

/**
 * Every song on the device, in one flat list.
 *
 * This is the tab local-only mode adds. The library's own Songs screen still exists and
 * still has its filter chips; this one deliberately has none — it is the whole on-device
 * library and nothing else, which is what makes the alphabet rail meaningful here.
 *
 * Sorting happens in memory rather than by re-querying: the local library is already a
 * list in the view model, so a sort change is a comparator over a few thousand rows
 * instead of a database round-trip and a fresh Flow emission.
 */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun LocalSongsScreen(
    navController: NavController,
    source: List<Song>? = null,
    collectionKey: String = "",
    title: String = stringResource(R.string.lunera_all_songs),
    art: String? = null,
    focusOnOpen: Boolean = false,
    openFind: Boolean = false,
    actions: @Composable () -> Unit = {},
    editablePlaylistId: String? = null,
    onMoveTrack: ((List<String>) -> Unit)? = null,
    onRemoveTrack: ((String) -> Unit)? = null,
    rowActions: @Composable (Song, Boolean) -> Unit = { _, _ -> },
    viewModel: LocalMusicViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val chooseBanner = rememberBannerPicker(collectionKey)
    val playerConnection = LocalPlayerConnection.current ?: return

    val isPlaying by playerConnection.playbackActive.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

    val library = if (source == null) viewModel.allSongs.collectAsStateWithLifecycle().value else null
    val loading = library?.state == LibraryState.Loading
    val showProgress by produceState(false, loading) {
        value = false
        if (loading) {
            delay(350)
            value = true
        }
    }

    // Shares the keys the local Home rows use, so changing the sort in one place is not
    // contradicted by the other.
    val detail = source != null
    val (order, setOrder) = rememberEnumPreference(LocalSongSortTypeKey, SongSortType.NAME)
    val (reverse, setReverse) = rememberPreference(LocalSongSortDescendingKey, false)
    val (localOrder, setLocalOrder) = rememberPreference(androidx.datastore.preferences.core.stringPreferencesKey("collection.order.$collectionKey"), "")
    val (localReverse, setLocalReverse) = rememberPreference(androidx.datastore.preferences.core.booleanPreferencesKey("collection.reverse.$collectionKey"), false)
    val sortType = if (detail) SongSortType.entries.find { it.name == localOrder } ?: SongSortType.NAME else order
    val sortDescending = if (detail) localReverse else reverse
    val custom = detail && localOrder.isEmpty() && !collectionKey.startsWith("folder:")
    val sortedSongs = if (source == null) requireNotNull(library).songs else
        produceState(source, source, localOrder, localReverse) {
            value = withContext(Dispatchers.Default) {
                val sorted = when {
                    custom -> source
                    sortType == SongSortType.ARTIST -> source.sortedBy { it.artists.firstOrNull()?.name.orEmpty().lowercase() }
                    sortType == SongSortType.CREATE_DATE -> source.sortedBy { it.song.dateModified }
                    sortType == SongSortType.PLAY_TIME -> source.sortedBy { it.song.totalPlayTime }
                    else -> source.sortedBy { it.title.lowercase() }
                }
                if (!custom && localReverse) sorted.asReversed() else sorted
            }
        }.value
    val lastPlayed by viewModel.lastPlayed.collectAsStateWithLifecycle()
    val audioPermission = org.grimmoir.lunera.ui.component.rememberLocalAudioPermission { LuneraLibraryMonitor.request() }
    val visibleSongs = if (audioPermission.granted) sortedSongs else emptyList()
    val sectionIndexMap = remember(sortedSongs, sortType, custom) {
        if (custom) null else
        when (sortType) {
            SongSortType.NAME -> buildAlphabetSectionIndex(sortedSongs) { it.title }
            SongSortType.ARTIST -> buildAlphabetSectionIndex(sortedSongs) { song ->
                song.artists.firstOrNull()?.name.orEmpty()
            }

            else -> null
        }
    }

    val listAlpha = remember { Animatable(if (loading && audioPermission.granted) 0f else 1f) }
    LaunchedEffect(loading, showProgress, audioPermission.granted) {
        if (!loading || showProgress || !audioPermission.granted) listAlpha.animateTo(1f, tween(140))
    }
    val lazyListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val pulse = remember { Animatable(0f) }
    var focusedId by remember { mutableStateOf<String?>(null) }
    var focusJob by remember { mutableStateOf<Job?>(null) }
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val songIds = remember(visibleSongs) { visibleSongs.map { it.id } }
    val target = remember(songIds, mediaMetadata?.id, lastPlayed) { SongFocusPosition.find(songIds, mediaMetadata?.id, lastPlayed) }
    val hiddenFolder = remember(target, folders, mediaMetadata?.id, lastPlayed) {
        val id = mediaMetadata?.id ?: lastPlayed
        if (!detail && target == null && id != null) folders.firstOrNull { id in it.songIds } else null
    }
    val highlightColor = AppTheme.colorScheme.primary

    val hazeState = remember { HazeState() }
    val pageInsets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    // Fade only list pixels into the wallpaper. Leave the last row above the fade.
    val bottomSpace = maxOf(pageInsets.calculateBottomPadding(), WindowInsets.ime.asPaddingValues().calculateBottomPadding())
    val fadeDepth = minOf(24.dp, bottomSpace)
    val sideInset = pageInsets.calculateStartPadding(androidx.compose.ui.platform.LocalLayoutDirection.current)

    // The list reads its order at tap time, not from whatever index a row was composed with, so a sort
    // change can never start the queue from the previous order.
    val currentSongs by androidx.compose.runtime.rememberUpdatedState(sortedSongs)

    var finding by remember { mutableStateOf(openFind) }
    var query by remember { mutableStateOf("") }
    // Keep the original scroll position and queue independent of the results.
    val resultState = rememberLazyListState()
    val terms = remember(query) { localSongSearchTerms(query) }
    var results by remember(terms, visibleSongs) {
        mutableStateOf<List<Song>?>(if (terms.isEmpty()) visibleSongs else null)
    }
    LaunchedEffect(terms, visibleSongs, finding) {
        if (!finding) return@LaunchedEffect
        resultState.scrollToItem(0)
        if (terms.isNotEmpty()) {
            results = withContext(Dispatchers.Default) {
                filterLocalSongs(visibleSongs, terms) { track, words ->
                    matchesLocalSongSearch(words, track.title, track.artists.map { it.name }, track.song.albumName)
                }
            }
        }
    }
    var selectedIds by remember(collectionKey) { mutableStateOf(emptySet<String>()) }
    var anchor by remember(collectionKey) { mutableStateOf<String?>(null) }
    var batch by remember(collectionKey) { mutableStateOf(emptyList<Song>()) }
    val selecting = selectedIds.isNotEmpty()
    val manual = !selecting && !finding && onMoveTrack != null
    var preview by remember(visibleSongs, manual) { mutableStateOf(visibleSongs) }
    var moving by remember(visibleSongs, manual) { mutableStateOf<String?>(null) }
    var center by remember { mutableFloatStateOf(0f) }
    val displayed = if (finding) results.orEmpty() else if (manual) preview else visibleSongs
    // A drag in sorted view adopts the order the listener can actually see.
    // Merely opening a playlist leaves its saved sort untouched.
    val commit by rememberUpdatedState<(List<Song>) -> Unit> { order ->
        onMoveTrack?.invoke(order.map { it.id })
        if (!custom) setLocalOrder("")
    }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var firstSongIndex by remember { mutableIntStateOf(0) }
    fun moveToFinger(id: String) {
        val info = lazyListState.layoutInfo
        val from = preview.indexOfFirst { it.id == id }
        val firstIndex = firstSongIndex
        val closest = info.visibleItemsInfo.asSequence()
            .filter { it.index - firstIndex in preview.indices }
            .minByOrNull { kotlin.math.abs(it.offset + it.size / 2f - center) } ?: return
        val to = closest.index - firstIndex
        if (from >= 0 && to != from) preview = preview.toMutableList().apply { add(to, removeAt(from)) }
    }
    fun finishMove(save: Boolean) {
        val id = moving ?: return
        if (save) moveToFinger(id)
        val index = preview.indexOfFirst { it.id == id }
        val target = visibleSongs.getOrNull(index)?.id
        moving = null
        if (save && target != null && id != target) commit(preview)
        else preview = visibleSongs
    }
    // Keep the dragged row under the finger even while scrolling at an edge.
    LaunchedEffect(moving) {
        val id = moving ?: return@LaunchedEffect
        while (moving == id) {
            withFrameNanos { }
            val info = lazyListState.layoutInfo
            val row = info.visibleItemsInfo.firstOrNull { it.key == id } ?: continue
            val edge = row.size.toFloat()
            val top = info.visibleItemsInfo.firstOrNull { it.key == "collection_controls" }
                ?.let { it.offset + it.size } ?: 0
            val speed = when {
                center < top + edge -> (center - top - edge).coerceAtLeast(-edge)
                center > info.viewportEndOffset - edge -> (center - info.viewportEndOffset + edge).coerceAtMost(edge)
                else -> 0f
            }
            if (moving != id) break
            moveToFinger(id)
            if (speed != 0f) lazyListState.scrollBy(speed * .13f)
        }
    }
    var opening by remember { mutableStateOf(focusOnOpen) }
    LaunchedEffect(if (opening) target else null, opening) {
        if (!opening) return@LaunchedEffect
        val row = (target?.rowIndex ?: return@LaunchedEffect) + if (detail) 1 else 0
        lazyListState.scrollToItem(row, -((lazyListState.layoutInfo.viewportEndOffset - lazyListState.layoutInfo.beforeContentPadding).coerceAtLeast(0) / 4))
        if (opening) {
            focusedId = target?.songId
            pulse.snapTo(1f)
            delay(550)
            pulse.animateTo(0f)
            focusedId = null
            opening = false
        }
    }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    fun closeSearch() { keyboard?.hide(); finding = false; query = "" }
    androidx.activity.compose.BackHandler(finding) { closeSearch() }
    fun clearSelection() {
        batch = emptyList()
        selectedIds = emptySet()
        anchor = null
    }
    val displayIds = remember(displayed) { displayed.map { it.id } }
    LaunchedEffect(displayIds) {
        if (selecting) {
            selectedIds = selectedIds.intersect(displayIds.toHashSet())
            if (selectedIds.isEmpty()) clearSelection()
        }
    }
    fun toggleSelection(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        anchor = if (id in selectedIds) id else anchor?.takeIf { it in selectedIds } ?: selectedIds.lastOrNull()
    }
    androidx.activity.compose.BackHandler(selecting) { clearSelection() }
    if (batch.isNotEmpty()) TrackActions(batch, editablePlaylistId,
        onDismiss = { batch = emptyList() }, onDone = { clearSelection() })
    fun shuffleSongs() {
        playerConnection.playQueue(
            ListQueue(
                title = title,
                items = sortedSongs.shuffled().map { it.toMediaItem() },
            ),
        )
    }
    fun focusSong() {
        val position = target
        if (position == null && hiddenFolder != null) {
            navController.navigate("focus_folder/" + android.net.Uri.encode(hiddenFolder.path))
        } else if (position != null) {
            focusJob?.cancel()
            focusJob = scope.launch {
                pulse.snapTo(0f)
                focusedId = null
                if (kotlin.math.abs(lazyListState.firstVisibleItemIndex - position.rowIndex) > 12) {
                    lazyListState.scrollToItem((position.rowIndex - 2).coerceAtLeast(0))
                }
                val headerPx = if (detail) with(lazyListState.layoutInfo) {
                    visibleItemsInfo.firstOrNull { it.key == "collection_controls" }?.size
                } ?: 0 else 0
                lazyListState.animateScrollToItem(position.rowIndex + (if (detail) 1 else 0), -headerPx)
                focusedId = position.songId
                pulse.snapTo(1f)
                delay(120)
                pulse.animateTo(0f, tween(600))
                focusedId = null
            }
        }
    }
    val songControls: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = AppleTokens.Gutter), verticalAlignment = Alignment.CenterVertically) {
            if (!detail) Text(pluralStringResource(R.plurals.n_song, visibleSongs.size, visibleSongs.size), maxLines = 1, modifier = Modifier.weight(1f), style = AppTheme.typography.titleSmall)
            if (detail) Spacer(Modifier.weight(1f))
            IconButton(modifier = Modifier.size(48.dp), onClick = { finding = true }) { SymbolIcon(sf("magnifyingglass"), "Search songs") }
            if (detail && !custom && !collectionKey.startsWith("folder:")) androidx.compose.material3.TextButton(onClick = { setLocalOrder("") }) { Text("Reset") }
            else Text("Sort by", style = AppTheme.typography.labelMedium)
            SortPopupButton(
                options = LocalSongSortOptions,
                selected = sortType,
                descending = sortDescending,
                onSelectedChange = { if (detail) setLocalOrder(it.name) else setOrder(it) },
                onDescendingChange = {
                    if (detail) { setLocalReverse(it); setLocalOrder(sortType.name) } else setReverse(it)
                },
            )
        }
    }
    val top = maxOf(pageInsets.calculateTopPadding(), if (detail) 60.dp else if (sideInset > 0.dp) 96.dp else 116.dp)
    Box(modifier = Modifier.fillMaxSize().background(if (org.grimmoir.lunera.ui.component.hasCustomHomeBackground()) androidx.compose.ui.graphics.Color.Transparent else AppTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().padding(
            start = sideInset, top = top,
            end = pageInsets.calculateEndPadding(androidx.compose.ui.platform.LocalLayoutDirection.current),
            bottom = bottomSpace - fadeDepth / 2,
        )) {
            if (selecting) {
                SelectionBar(selectedIds.size, displayIds.size, ::clearSelection, {
                    if (selectedIds.size == displayIds.size) clearSelection()
                    else selectedIds = displayIds.toSet()
                }) {
                    batch = displayed.filter { it.id in selectedIds }
                }
            } else if (finding) {
                LaunchedEffect(Unit) { requester.requestFocus() }
                Row(Modifier.padding(horizontal = 12.dp)
                    .fillMaxWidth().background(AppTheme.colorScheme.surface, androidx.compose.foundation.shape.RoundedCornerShape(18.dp)),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        if (query.isEmpty()) Text("Search songs", color = AppTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterStart))
                        androidx.compose.foundation.text.BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { keyboard?.hide() }),
                            textStyle = AppTheme.typography.bodyMedium.copy(color = AppTheme.colorScheme.onSurface),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(AppTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().focusRequester(requester).padding(vertical = 14.dp),
                        )
                    }
                    if (results != null && terms.isNotEmpty()) Text(displayed.size.toString(), style = AppTheme.typography.labelMedium)
                    IconButton(modifier = Modifier.size(48.dp), onClick = { closeSearch() }) {
                        SymbolIcon(sf("xmark"), "Close search", size = 18.dp)
                    }
                }
            } else if (!detail && !loading && library?.state != LibraryState.Failed) {
                songControls()
            }
            LazyColumn(
                state = if (finding) resultState else lazyListState,
                overscrollEffect = null,
                contentPadding = PaddingValues(bottom = fadeDepth + if (finding) 0.dp else 144.dp),
                modifier = Modifier.fillMaxWidth().weight(1f)
                    .then(if (fadeDepth > 0.dp) Modifier.fadingEdge(bottom = fadeDepth) else Modifier)
                    .graphicsLayer { alpha = listAlpha.value }.hazeSource(hazeState),
            ) {
                item(key = "header", contentType = "header") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = AppleTokens.Gutter)) {
                        if (detail && !finding) {
                            CollectionBanner(collectionKey, title, visibleSongs.size, art, chooseBanner) {
                                if (selecting) clearSelection() else navController.navigateUp()
                            }
                            if (!selecting) actions()
                        }
                    }
                }

                if (detail && !finding && !selecting) {
                    stickyHeader(key = "collection_controls") {
                        val pinned by remember { derivedStateOf { lazyListState.firstVisibleItemIndex > 0 } }
                        Box(if (pinned) Modifier.background(AppTheme.colorScheme.background) else Modifier) {
                            songControls()
                        }
                    }
                }
                if (!loading && visibleSongs.isEmpty() && hiddenFolder != null && audioPermission.granted) {
                    item("focus_hidden") {
                        androidx.compose.material3.TextButton(onClick = {
                            navController.navigate("focus_folder/" + android.net.Uri.encode(hiddenFolder.path))
                        }) { Text("Focus Song · " + hiddenFolder.name) }
                    }
                }
                if (!audioPermission.granted) {
                    item(key = "permission", contentType = "local_access") {
                        org.grimmoir.lunera.ui.screens.library.apple.LocalAccessCard(
                            blocked = audioPermission.blocked,
                            onAllow = audioPermission.request,
                        )
                    }
                } else if (loading && showProgress) {
                    item("loading") {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            androidx.compose.material3.CircularProgressIndicator(Modifier.size(24.dp))
                        }
                    }
                } else if (library?.state == LibraryState.Failed) {
                    item("retry") {
                        androidx.compose.material3.TextButton(onClick = { LuneraLibraryMonitor.request() }) {
                            Text("Couldn’t read your library. Try again")
                        }
                    }
                } else if (library?.state == LibraryState.Empty) {
                    item(key = "empty", contentType = "local_access") {
                        org.grimmoir.lunera.ui.component.LocalMusicEmptyState(onScan = { navController.navigate("settings/player/local_folders") })
                    }
                } else if (library?.state == LibraryState.Filtered) {
                    item("filter_empty") {
                        androidx.compose.material3.TextButton(
                            onClick = { navController.navigate("settings/player/all_songs_folders") },
                            modifier = Modifier.padding(AppleTokens.Gutter),
                        ) { Text("Choose folders in All Songs") }
                    }
                }

                if (finding && terms.isNotEmpty() && results?.isEmpty() == true && visibleSongs.isNotEmpty()) {
                    item("no_matches") { Text("No matching songs", modifier = Modifier.padding(AppleTokens.Gutter)) }
                }
                itemsIndexed(
                    items = displayed,
                    key = { _, song -> song.id },
                    contentType = { _, _ -> "song" },
                ) { index, song ->
                    val lifted = moving == song.id
                    val remove by rememberUpdatedState(onRemoveTrack)
                    var swipe by remember(song.id) { mutableFloatStateOf(0f) }
                    var sliding by remember { mutableStateOf(false) }
                    val animated by androidx.compose.animation.core.animateFloatAsState(swipe, label = "Return track")
                    val offset = if (sliding) swipe else animated
                    Box(Modifier.fillMaxWidth().zIndex(if (lifted) 2f else 0f).graphicsLayer {
                        if (lifted) {
                            val row = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == song.id }
                            if (row != null) translationY = center - row.offset - row.size / 2f
                            shadowElevation = 6.dp.toPx()
                        }
                        clip = !lifted
                    }) {
                    if (offset > 0f) Box(Modifier.matchParentSize().background(Color(0xffad2438)).padding(start = 20.dp),
                        contentAlignment = Alignment.CenterStart) { Text("Remove", color = Color.White) }
                    Row(Modifier.fillMaxWidth().graphicsLayer { translationX = offset }
                        .then(if (lifted || offset > 0f) Modifier.background(AppTheme.colorScheme.surface) else Modifier),
                        verticalAlignment = Alignment.CenterVertically) {
                    if (manual) {
                        // Share the leading artwork gutter with the invisible drag target.
                        Box(Modifier.width(20.dp).zIndex(1f)
                            .wrapContentWidth(Alignment.Start, unbounded = true)
                            .size(48.dp).semantics {
                            contentDescription = "Reorder " + song.song.title
                            customActions = listOfNotNull(
                                displayed.getOrNull(index - 1)?.let { CustomAccessibilityAction("Move up") { commit(displayed.toMutableList().apply { add(index - 1, removeAt(index)) }); true } },
                                displayed.getOrNull(index + 1)?.let { CustomAccessibilityAction("Move down") { commit(displayed.toMutableList().apply { add(index + 1, removeAt(index)) }); true } })
                        }.pointerInput(song.id, visibleSongs) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == song.id }?.let { row ->
                                        firstSongIndex = row.index - preview.indexOfFirst { it.id == song.id }
                                        center = row.offset + row.size / 2f
                                        moving = song.id
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    }
                                },
                                onDragCancel = { finishMove(false) },
                                onDragEnd = { finishMove(true) }
                            ) { change, dy ->
                                change.consume()
                                center = (center + dy).coerceIn(0f, lazyListState.layoutInfo.viewportEndOffset.toFloat() - 1f)
                            }
                        }, contentAlignment = Alignment.Center) {
                            val ink = AppTheme.colorScheme.onSurface.copy(alpha = .62f)
                            androidx.compose.foundation.Canvas(Modifier.offset(x = 8.dp).size(12.dp, 6.dp)) {
                                val stroke = 1.4.dp.toPx()
                                for (y in listOf(.18f, .82f)) drawLine(ink, androidx.compose.ui.geometry.Offset(stroke / 2, size.height*y),
                                    androidx.compose.ui.geometry.Offset(size.width - stroke / 2, size.height*y), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
                            }
                        }
                    }
                    Box(Modifier.weight(1f).then(if (selecting || onRemoveTrack == null) Modifier else Modifier
                        .semantics { customActions = listOf(CustomAccessibilityAction("Remove from playlist") { remove?.invoke(song.id); true }) }
                        .pointerInput(song.id) {
                            detectHorizontalDragGestures(
                                onDragStart = { sliding = true },
                                onDragCancel = { sliding = false; swipe = 0f },
                                onDragEnd = {
                                    if (swipe >= size.width * .65f) remove?.invoke(song.id)
                                    sliding = false
                                    swipe = 0f
                                }
                            ) { change, dx ->
                                change.consume()
                                swipe = (swipe + dx).coerceIn(0f, size.width.toFloat())
                            }
                        })) {
                    SongListItem(
                        song = song,
                        isActive = song.id == mediaMetadata?.id,
                        isPlaying = song.id == mediaMetadata?.id && isPlaying,
                        // On-device files carry neither a like state nor a download state.
                        showLikedIcon = false,
                        subtitleColor = AppTheme.colorScheme.onSurface.copy(alpha = .82f),
                        showDownloadIcon = false,
                        shape = listItemShape(index, displayed.size),
                        trailingContent = {
                            if (selecting) {
                                androidx.compose.material3.Checkbox(checked = song.id in selectedIds,
                                    onCheckedChange = { toggleSelection(song.id) })
                            } else Row {
                            rowActions(song, custom)
                            IconButton(
                                onClick = {
                                    menuState.show(opaqueSurface = true) {
                                        SongMenu(
                                            originalSong = song,
                                            navController = navController,
                                            onDismiss = menuState::dismiss,
                                        )
                                    }
                                },
                            ) {
                                SymbolIcon(bounceOnEnter = true, symbol = sf("ellipsis"), contentDescription = "Song options")
                            }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawWithContent {
                                if (song.id in selectedIds) drawRoundRect(highlightColor.copy(alpha = .16f), cornerRadius = CornerRadius(14.dp.toPx()))
                                drawContent()
                                if (focusedId == song.id) drawRoundRect(highlightColor.copy(alpha = 0.28f * pulse.value), cornerRadius = CornerRadius(14.dp.toPx()))
                            }
                            .combinedBounceClick(onLongClick = {
                                keyboard?.hide()
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                selectedIds = selectedIds + selectionRange(displayIds, anchor, song.id)
                                anchor = song.id
                            }, onClick = tap@{
                                if (selecting) {
                                    toggleSelection(song.id)
                                    return@tap
                                }
                                if (finding) keyboard?.hide()
                                if (song.id == mediaMetadata?.id && AllSongsPolicy.sameQueue(songIds, playerConnection.player.mediaItemCount) {
                                        playerConnection.player.getMediaItemAt(it).mediaId
                                    }) {
                                    if (!finding || !isPlaying) playerConnection.togglePlayPause()
                                } else {
                                    val ordered = currentSongs
                                    val start = ordered.indexOfFirst { it.id == song.id }
                                    if (start < 0) return@tap
                                    playerConnection.playQueue(
                                        ListQueue(
                                            title = title,
                                            items = ordered.map { it.toMediaItem() },
                                            startIndex = start,
                                        ),
                                    )
                                }
                            }),
                    )
                    }
                    }
                    }
                }
            }
        }

        if (!selecting && !finding && visibleSongs.isNotEmpty()) ListScrollRail(
            lazyListState = lazyListState,
            modifier = Modifier.padding(top = 52.dp),
            itemCount = visibleSongs.size,
            sectionIndexMap = sectionIndexMap,
        )
        HideOnScrollFAB(
            visible = !selecting && !finding && visibleSongs.isNotEmpty(),
            lazyListState = lazyListState,
            icon = R.drawable.shuffle,
            onClick = { shuffleSongs() },
            hazeState = hazeState,
            onFocusClick = { focusSong() },
            focusEnabled = target != null || hiddenFolder != null,
        )

    }
}

private val LocalSongSortOptions = listOf(
    SortOption(SongSortType.NAME, R.string.sort_by_name),
    SortOption(SongSortType.ARTIST, R.string.sort_by_artist),
    SortOption(SongSortType.CREATE_DATE, R.string.sort_by_create_date),
    SortOption(SongSortType.PLAY_TIME, R.string.sort_by_play_time),
)
