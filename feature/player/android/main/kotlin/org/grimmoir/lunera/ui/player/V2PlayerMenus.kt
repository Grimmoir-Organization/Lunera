/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package org.grimmoir.lunera.ui.player
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import org.grimmoir.lunera.ui.ios.foundation.iosMenuSurface
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.width
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.composables.sfsymbols.SfSymbols
import com.composables.sfsymbols.SfSymbol
import com.composables.sfsymbols.monochrome.SFDotRadiowavesLeftAndRight
import com.composables.sfsymbols.monochrome.SFInfoCircle
import com.composables.sfsymbols.monochrome.SFMusicMicrophone
import com.composables.sfsymbols.monochrome.SFPlusCircle
import com.composables.sfsymbols.monochrome.SFQuoteBubble
import com.composables.sfsymbols.monochrome.SFSquareAndArrowUp
import com.composables.sfsymbols.monochrome.SFSquareStack
import com.composables.sfsymbols.monochrome.SFStar
import com.composables.sfsymbols.monochrome.SFStarFill
import com.composables.sfsymbols.monochrome.SFTextBadgePlus
import org.grimmoir.lunera.R
import org.grimmoir.lunera.ui.ios.compat.Icon
import org.grimmoir.lunera.ui.ios.component.IosMenu
import org.grimmoir.lunera.ui.ios.component.IosMenuItem
import org.grimmoir.lunera.ui.ios.component.IosMenuSection
import org.grimmoir.lunera.ui.ios.foundation.IosMenuMaterial
import org.grimmoir.lunera.ui.ios.foundation.IosTheme
import org.grimmoir.lunera.ui.ios.foundation.LocalIosContentColor
import org.grimmoir.lunera.ui.ios.foundation.LocalIosTextStyle

/** Panel, no sheet (a sheet ducked the player), drawn in-window over the player -- see [V2Floating]. */
@Composable
private fun V2MenuPopup(
    onDismiss: () -> Unit,
    sections: List<IosMenuSection>,
    quickActions: List<IosMenuItem> = emptyList(),
) {
    V2Floating(onDismiss = onDismiss, placement = AboveEnd) {
        // Liquid glass, like every other floating player control.
        CompositionLocalProvider(org.grimmoir.lunera.ui.ios.foundation.LocalMenuLiquid provides true) {
            CompositionLocalProvider(
                LocalIosTextStyle provides IosTheme.typography.body,
                LocalIosContentColor provides IosMenuMaterial.colors.label,
            ) {
                IosMenu(sections = sections, quickActions = quickActions, onDismissRequest = onDismiss)
            }
        }
    }
}

private fun glyph(vector: ImageVector): @Composable (Color) -> Unit = { tint ->
    Icon(vector, null, tint = tint, modifier = Modifier.size(17.dp))
}

private fun symbolGlyph(symbol: SfSymbol): @Composable (Color) -> Unit = { tint ->
    org.grimmoir.lunera.ui.component.SymbolIcon(symbol, null, size = 17.dp, tint = tint)
}

/**
 * The Now Playing ellipsis menu: Add / Favourite / Share quick actions,
 * then Add to a Playlist, Create Station, Go to (submenu), View Credits, Share Lyrics.
 * "More" keeps every other player action one tap away in the full sheet.
 */
@Composable
fun V2OptionsMenu(
    isLiked: Boolean,
    isInLibrary: Boolean,
    onDismiss: () -> Unit,
    onToggleLibrary: () -> Unit,
    onToggleLike: () -> Unit,
    /** Null hides the action, e.g. for a file on the device that has no YouTube link or station. */
    onShare: (() -> Unit)?,
    onAddToPlaylist: () -> Unit,
    onCreateStation: (() -> Unit)?,
    onGoTo: () -> Unit,
    onViewCredits: () -> Unit,
    onShareLyrics: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAudioDevices: () -> Unit,
) {
    V2MenuPopup(
        onDismiss = onDismiss,
        quickActions = listOfNotNull(
            IosMenuItem(
                title = stringResource(if (isInLibrary) R.string.v2_menu_added else R.string.v2_menu_add),
                icon = glyph(SfSymbols.Monochrome.SFPlusCircle),
                onClick = onToggleLibrary,
            ),
            IosMenuItem(
                title = stringResource(R.string.v2_menu_favourite),
                icon = glyph(if (isLiked) SfSymbols.Monochrome.SFStarFill else SfSymbols.Monochrome.SFStar),
                onClick = onToggleLike,
            ),
            onShare?.let {
                IosMenuItem(
                    title = stringResource(R.string.share),
                    icon = glyph(SfSymbols.Monochrome.SFSquareAndArrowUp),
                    onClick = it,
                )
            },
        ),
        sections = listOf(
            IosMenuSection(listOf(
                IosMenuItem(stringResource(R.string.v2_menu_add_to_playlist), icon = glyph(SfSymbols.Monochrome.SFTextBadgePlus), onClick = onAddToPlaylist),
            )),
            IosMenuSection(listOfNotNull(
                onCreateStation?.let {
                    IosMenuItem(stringResource(R.string.v2_menu_create_station), icon = glyph(SfSymbols.Monochrome.SFDotRadiowavesLeftAndRight), onClick = it)
                },
            )),
            IosMenuSection(listOf(
                IosMenuItem(stringResource(R.string.v2_menu_go_to), icon = glyph(SfSymbols.Monochrome.SFSquareStack), onClick = onGoTo),
                IosMenuItem(stringResource(R.string.v2_menu_view_credits), icon = glyph(SfSymbols.Monochrome.SFInfoCircle), onClick = onViewCredits),
                IosMenuItem(stringResource(R.string.v2_menu_share_lyrics), icon = glyph(SfSymbols.Monochrome.SFQuoteBubble), onClick = onShareLyrics),
            )),
            IosMenuSection(listOf(
                IosMenuItem(stringResource(R.string.sleep_timer), icon = symbolGlyph(org.grimmoir.lunera.ui.component.sf("moon.zzz.fill")), onClick = { onDismiss(); onOpenSleepTimer() }),
                IosMenuItem(stringResource(R.string.audio_devices), icon = symbolGlyph(org.grimmoir.lunera.ui.component.sf("airplayaudio")), onClick = { onDismiss(); onOpenAudioDevices() }),
            )),
            IosMenuSection(listOf(
                IosMenuItem(stringResource(R.string.v2_menu_more), onClick = onMore),
            )),
        ).filter { it.items.isNotEmpty() },
    )
}

/** Offers album and artist destinations for the current track. */
@Composable
fun V2GoToMenu(
    albumTitle: String?,
    artistName: String?,
    onDismiss: () -> Unit,
    onGoToAlbum: (() -> Unit)?,
    onGoToArtist: (() -> Unit)?,
) {
    V2MenuPopup(
        onDismiss = onDismiss,
        sections = listOf(
            IosMenuSection(buildList {
                if (onGoToAlbum != null) add(IosMenuItem(
                    title = stringResource(R.string.v2_menu_go_to_album),
                    description = albumTitle,
                    icon = glyph(SfSymbols.Monochrome.SFSquareStack),
                    onClick = onGoToAlbum,
                ))
                if (onGoToArtist != null) add(IosMenuItem(
                    title = stringResource(R.string.v2_menu_go_to_artist),
                    description = artistName,
                    icon = glyph(SfSymbols.Monochrome.SFMusicMicrophone),
                    onClick = onGoToArtist,
                ))
            }),
        ),
    )
}

/**
 * Everything behind V2's ellipsis: the options panel, its Go to submenu and the
 * add-to-playlist dialog. Owns its own state so each call site is one line plus an
 * `expanded` flag. Place it inside the ellipsis button's content: the popup anchors to
 * that button's bounds.
 */
@Composable
fun V2OptionsMenuHost(
    expanded: Boolean,
    onDismiss: () -> Unit,
    mediaMetadata: org.grimmoir.lunera.models.MediaMetadata,
    isLiked: Boolean,
    playerConnection: org.grimmoir.lunera.playback.PlayerConnection,
    navController: androidx.navigation.NavController,
    playerBottomSheetState: org.grimmoir.lunera.ui.component.BottomSheetState,
    onViewCredits: () -> Unit,
    onShareLyrics: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAudioDevices: () -> Unit,
) {
    // Local tracks open the existing five-action editor menu in one step.
    if (mediaMetadata.isLocalFile) {
        if (expanded) V2Floating(onDismiss = onDismiss, placement = AboveEnd) {
            org.grimmoir.lunera.ui.menu.LuneraLocalPlayerMenu(mediaMetadata, onDismiss, playerMenu = true)
        }
        return
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val database = org.grimmoir.lunera.LocalDatabase.current.get()
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    val librarySong by database.song(mediaMetadata.id).collectAsState(initial = null)
    var showGoTo by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }

    if (expanded) {
        V2OptionsMenu(
            isLiked = isLiked,
            isInLibrary = librarySong?.song?.inLibrary != null,
            onDismiss = onDismiss,
            onToggleLibrary = playerConnection::toggleLibrary,
            onToggleLike = playerConnection::toggleLike,
            onShare = if (mediaMetadata.isLocalFile) null else {
                {
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, org.grimmoir.lunera.utils.ShareUtils.songUrl(mediaMetadata.id))
                    }
                    context.startActivity(android.content.Intent.createChooser(intent, null))
                }
            },
            onAddToPlaylist = { showAddToPlaylist = true },
            onCreateStation = if (mediaMetadata.isLocalFile) null else playerConnection::startRadioSeamlessly,
            onGoTo = { showGoTo = true },
            onViewCredits = onViewCredits,
            onShareLyrics = onShareLyrics,
            onMore = onMore,
            onOpenSleepTimer = onOpenSleepTimer,
            onOpenAudioDevices = onOpenAudioDevices,
        )
    }
    if (showGoTo) {
        V2GoToMenu(
            albumTitle = mediaMetadata.album?.title,
            artistName = mediaMetadata.artists.firstOrNull()?.name,
            onDismiss = { showGoTo = false },
            onGoToAlbum = mediaMetadata.album?.let { album ->
                {
                    navController.navigate("album/${album.id}")
                    playerBottomSheetState.collapseSoft()
                }
            },
            onGoToArtist = mediaMetadata.artists.firstOrNull()?.id?.let { id ->
                {
                    navController.navigate("artist/$id")
                    playerBottomSheetState.collapseSoft()
                }
            },
        )
    }
    org.grimmoir.lunera.ui.menu.AddToPlaylistDialog(
        isVisible = showAddToPlaylist,
        onGetSong = { playlist ->
            database.transaction { insert(mediaMetadata) }
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                playlist.playlist.browseId?.let { com.music.innertube.YouTube.addToPlaylist(it, mediaMetadata.id) }
            }
            listOf(mediaMetadata.id)
        },
        onDismiss = { showAddToPlaylist = false },
    )
}

// Clip the same label and icon at the volume boundary. This also works
// when the fill crosses a letter and keeps a single accessibility node.
private fun Modifier.volumeFill(fraction: Float): Modifier = drawWithCache {
    val edge = (size.width * fraction).roundToInt().toFloat()
    val ink = Paint().apply { colorFilter = ColorFilter.tint(Color.Black) }
    val filled = androidx.compose.ui.geometry.Rect(0f, 0f, edge, size.height)
    onDrawWithContent {
        if (edge < size.width) clipRect(left = edge) {
            this@onDrawWithContent.drawContent()
        }
        if (edge > 0f) clipRect(right = edge) {
            drawRect(Color.White)
            val canvas = drawContext.canvas
            canvas.saveLayer(filled, ink)
            try {
                this@onDrawWithContent.drawContent()
            } finally {
                canvas.restore()
            }
        }
    }
}

/**
 * Output picker: a dark glass panel over the route button, with a now-playing header and
 * one capsule per output. The active output shows a white volume fill and live percentage.
 */
@Composable
fun V2RoutePopover(
    onDismiss: () -> Unit,
    title: String,
    artist: String,
    artworkUrl: String?,
    onMore: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val service = org.grimmoir.lunera.LocalPlayerConnection.current?.service
    val deviceIcons = org.grimmoir.lunera.core.rememberAudioDeviceIcons()
    val deviceNames = org.grimmoir.lunera.core.rememberAudioDeviceNames()
    val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    var devices by remember { mutableStateOf<List<org.grimmoir.lunera.core.AudioDevice>>(emptyList()) }
    fun reload() = org.grimmoir.lunera.core.loadDevices(context, service?.preferredDeviceId, onSuccess = { devices = it }, onError = {})
    val stream = android.media.AudioManager.STREAM_MUSIC
    var maxSystemVolume by remember { mutableStateOf(audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)) }
    var level by remember { mutableStateOf(audioManager.getStreamVolume(stream)) }
    fun readVolume() {
        maxSystemVolume = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        level = audioManager.getStreamVolume(stream)
    }
    // Only observe while this popup exists. Hardware buttons and route changes may
    // adjust the media stream without delivering a volume broadcast to the app.
    androidx.compose.runtime.LaunchedEffect(audioManager) {
        while (true) {
            readVolume()
            kotlinx.coroutines.delay(180)
        }
    }
    var preferred by remember { mutableStateOf(service?.preferredDeviceId) }
    androidx.compose.runtime.DisposableEffect(audioManager, service) {
        val callback = object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out android.media.AudioDeviceInfo>) { reload(); readVolume() }
            override fun onAudioDevicesRemoved(removed: Array<out android.media.AudioDeviceInfo>) { reload(); readVolume() }
        }
        audioManager.registerAudioDeviceCallback(callback, android.os.Handler(android.os.Looper.getMainLooper()))
        reload()
        onDispose { audioManager.unregisterAudioDeviceCallback(callback) }
    }
    var dragPercent by remember(preferred) { mutableStateOf<Int?>(null) }
    val fraction = dragPercent?.let { it / 100f } ?: (level.toFloat() / maxSystemVolume).coerceIn(0f, 1f)
    val percent = "${(fraction * 100).roundToInt()}%"
    fun adjust(value: Float): Boolean {
        if (audioManager.isVolumeFixed) return false
        val step = (value.coerceIn(0f, 1f) * maxSystemVolume).roundToInt()
        if (step != level) audioManager.setStreamVolume(stream, step, 0)
        readVolume()
        return true
    }
    fun Modifier.routeControl(active: Boolean, choose: () -> Unit): Modifier {
        if (!active) return clickable(onClick = choose)
        return semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f, maxSystemVolume - 1)
            setProgress { adjust(it) }
        }.pointerInput(maxSystemVolume, preferred) {
            // Relative movement avoids jumping to the touch-down coordinate.
            // Keep fractional movement until it crosses a percentage boundary.
            var cursor = 0f
            try {
                detectHorizontalDragGestures(
                    onDragStart = {
                        readVolume()
                        cursor = level * 100f / maxSystemVolume
                    },
                    onDragEnd = { dragPercent = null; readVolume() },
                    onDragCancel = { dragPercent = null; readVolume() }
                ) { change, dx ->
                    change.consume()
                    cursor = (cursor + dx * 100f / size.width.coerceAtLeast(1)).coerceIn(0f, 100f)
                    val next = cursor.roundToInt()
                    if (next != dragPercent && adjust(next / 100f)) dragPercent = next
                }
            } finally {
                dragPercent = null
            }
        }
    }
    val menuStretch = androidx.compose.runtime.rememberCoroutineScope().let { scope ->
        remember(scope) { org.grimmoir.lunera.ui.component.backdrop.catalog.utils.InteractiveHighlight(animationScope = scope, radiusScale = 0.6f, sheenAlpha = 0.06f, spotAlpha = 0.32f, releasePulse = true) }
    }
    V2Floating(onDismiss = onDismiss, placement = AboveCenter) {
        CompositionLocalProvider(org.grimmoir.lunera.ui.ios.foundation.LocalMenuLiquid provides true) {
        androidx.compose.foundation.layout.Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .width(300.dp)
                .iosMenuSurface(org.grimmoir.lunera.ui.component.shapes.ContinuousRoundedRectangle(34.dp), menuStretch)
                .padding(14.dp),
        ) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                coil3.compose.AsyncImage(
                    model = artworkUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(org.grimmoir.lunera.ui.component.shapes.ContinuousRoundedRectangle(7.dp)),
                )
                androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
                androidx.compose.foundation.layout.Column {
                    org.grimmoir.lunera.ui.ios.compat.Text(title, color = Color.White, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1)
                    org.grimmoir.lunera.ui.ios.compat.Text(artist, color = Color.White, fontSize = 17.sp, maxLines = 1)
                }
            }
            val automatic = preferred == null || devices.none { it.deviceId == preferred }
            androidx.compose.foundation.layout.Box(
                contentAlignment = androidx.compose.ui.Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (automatic) 60.dp else 48.dp)
                    .clip(org.grimmoir.lunera.ui.component.shapes.ContinuousRoundedRectangle(percent = 50))
                    .background(Color.White.copy(alpha = if (automatic) 0.14f else 0.12f))
                    .routeControl(automatic) {
                        service?.setPreferredAudioDevice(null)
                        reload()
                        preferred = service?.preferredDeviceId
                        readVolume()
                    },
            ) {
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight()
                        .then(if (automatic) Modifier.volumeFill(fraction) else Modifier)
                        .padding(horizontal = 16.dp),
                ) {
                    org.grimmoir.lunera.ui.component.SymbolIcon(
                        symbol = org.grimmoir.lunera.ui.component.sf("speaker.wave.2.fill"),
                        contentDescription = null,
                        size = 20.dp,
                        tint = if (automatic) Color.White else Color.White.copy(alpha = 0.82f),
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
                    org.grimmoir.lunera.ui.ios.compat.Text(
                        "Automatic",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (automatic) org.grimmoir.lunera.ui.ios.compat.Text(percent, color = Color.White, fontSize = 15.sp)
                }
            }
            devices.forEach { device ->
                val active = device.deviceId == preferred
                val selected = active && !automatic
                androidx.compose.foundation.layout.Box(
                    contentAlignment = androidx.compose.ui.Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (selected) 60.dp else 48.dp)
                        .clip(org.grimmoir.lunera.ui.component.shapes.ContinuousRoundedRectangle(percent = 50))
                        .background(Color.White.copy(alpha = if (selected) 0.14f else 0.12f))
                        .routeControl(selected) {
                            service?.setPreferredAudioDevice(device.deviceId)
                            preferred = service?.preferredDeviceId
                            reload()
                            readVolume()
                        },
                ) {
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().fillMaxHeight()
                        .then(if (selected) Modifier.volumeFill(fraction) else Modifier)
                        .padding(horizontal = 16.dp),
                    ) {
                        org.grimmoir.lunera.ui.component.SymbolIcon(
                            symbol = org.grimmoir.lunera.ui.component.sf(deviceIcons.symbol(device.name, device.type)),
                            contentDescription = null,
                            size = 20.dp,
                            tint = if (selected) Color.White else Color.White.copy(alpha = 0.82f),
                        )
                        androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
                        org.grimmoir.lunera.ui.ios.compat.Text(
                            deviceNames.displayName(device.name),
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) org.grimmoir.lunera.ui.ios.compat.Text(percent, color = Color.White, fontSize = 15.sp)
                    }
                }
            }
            org.grimmoir.lunera.ui.ios.compat.Text(
                stringResource(R.string.v2_route_more),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 15.sp,
                modifier = Modifier
                    .clickable { onDismiss(); onMore() }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
        }
    }
}
