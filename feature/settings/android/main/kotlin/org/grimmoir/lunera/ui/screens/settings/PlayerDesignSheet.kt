/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package org.grimmoir.lunera.ui.screens.settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.datastore.preferences.core.edit
import org.grimmoir.lunera.utils.dataStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.grimmoir.lunera.LocalDatabase
import org.grimmoir.lunera.LocalPlayerConnection
import org.grimmoir.lunera.R
import org.grimmoir.lunera.constants.PlayerArtworkStyle
import org.grimmoir.lunera.constants.PlayerArtworkStyleKey
import org.grimmoir.lunera.constants.PlayerBackgroundStyle
import org.grimmoir.lunera.constants.PlayerBackgroundStyleKey
import org.grimmoir.lunera.constants.PlayerGradientAngleKey
import org.grimmoir.lunera.constants.PlayerGradientStopsKey
import org.grimmoir.lunera.constants.PlayerLook
import org.grimmoir.lunera.constants.PlayerLookKey
import org.grimmoir.lunera.constants.PlayerStaticColorKey
import org.grimmoir.lunera.constants.ShowPlayerThumbnailShadowKey
import org.grimmoir.lunera.constants.ShowUpNextKey
import org.grimmoir.lunera.constants.HideVolumeBarKey
import org.grimmoir.lunera.constants.SliderStyle
import org.grimmoir.lunera.constants.SliderStyleKey
import org.grimmoir.lunera.constants.UseAppleMusicPlayerKey
import org.grimmoir.lunera.ui.component.shapes.ContinuousRoundedRectangle
import org.grimmoir.lunera.ui.ios.compat.HorizontalDivider
import org.grimmoir.lunera.ui.ios.compat.Switch
import org.grimmoir.lunera.ui.ios.compat.Text
import org.grimmoir.lunera.ui.ios.foundation.IosMetrics
import org.grimmoir.lunera.ui.ios.foundation.IosTheme
import org.grimmoir.lunera.ui.player.PlayerBackdropPreview
import org.grimmoir.lunera.ui.player.PlayerDesign
import org.grimmoir.lunera.ui.player.PlayerLookSpec
import org.grimmoir.lunera.ui.player.PlayerPhonePreview
import org.grimmoir.lunera.ui.player.PlayerSeekBarSample
import org.grimmoir.lunera.ui.player.PreviewTrack
import org.grimmoir.lunera.ui.theme.decodeGradientStops
import org.grimmoir.lunera.utils.rememberEnumPreference
import org.grimmoir.lunera.utils.rememberPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs


/** Only one still preview is mounted. Browsing does not write playback preferences. */
@Composable
fun ColumnScope.PlayerDesignSheetContent(onMoreOptions: () -> Unit) {
    val (artworkStyle) = rememberEnumPreference(PlayerArtworkStyleKey, PlayerArtworkStyle.CARD)
    val (background, setBackground) = rememberEnumPreference(PlayerBackgroundStyleKey, PlayerBackgroundStyle.GRADIENT)
    val (sliderStyle, setSliderStyle) = rememberEnumPreference(SliderStyleKey, SliderStyle.DEFAULT)
    val (staticColor) = rememberPreference(PlayerStaticColorKey, 0xFF1A1A1A.toInt())
    val (gradientRaw) = rememberPreference(PlayerGradientStopsKey, "")
    val (gradientAngle) = rememberPreference(PlayerGradientAngleKey, 90f)
    val (useV2) = rememberPreference(UseAppleMusicPlayerKey, true)
    val (look, setLook) = rememberEnumPreference(PlayerLookKey, PlayerLook.SQUARED)
    val (shadow, setShadow) = rememberPreference(ShowPlayerThumbnailShadowKey, false)
    val (showUpNext, setShowUpNext) = rememberPreference(ShowUpNextKey, false)
    val (hideVolumeBar, setHideVolumeBar) = rememberPreference(HideVolumeBarKey, false)

    val design = when {
        useV2 -> PlayerDesign.APPLE_MUSIC_V2
        background == PlayerBackgroundStyle.APPLE_MUSIC -> PlayerDesign.APPLE_MUSIC
        artworkStyle == PlayerArtworkStyle.VINYL -> PlayerDesign.VINYL
        artworkStyle == PlayerArtworkStyle.CLOVER -> PlayerDesign.CLOVER
        else -> PlayerDesign.CARD
    }
    val gradientStops = remember(gradientRaw) { decodeGradientStops(gradientRaw) }
    fun specFor(d: PlayerDesign, lookOverride: PlayerLook = look, backgroundOverride: PlayerBackgroundStyle = background) = PlayerLookSpec(
        design = d,
        background = if (d != PlayerDesign.APPLE_MUSIC && backgroundOverride == PlayerBackgroundStyle.APPLE_MUSIC && d != PlayerDesign.APPLE_MUSIC_V2) {
            PlayerBackgroundStyle.GRADIENT
        } else backgroundOverride,
        sliderStyle = sliderStyle,
        look = lookOverride,
        staticColor = Color(staticColor),
        gradientStops = gradientStops,
        gradientAngle = gradientAngle,
        thumbnailShadow = shadow,
        showUpNext = showUpNext,
        showVolumeBar = !hideVolumeBar,
    )

    val store = LocalContext.current.dataStore
    val scope = rememberCoroutineScope()
    fun apply(d: PlayerDesign) {
        scope.launch {
            // One edit prevents intermediate layouts from rebuilding the actual player.
            store.edit { prefs ->
                prefs[UseAppleMusicPlayerKey] = d == PlayerDesign.APPLE_MUSIC_V2
                if (d == PlayerDesign.APPLE_MUSIC) {
                    prefs[PlayerBackgroundStyleKey] = PlayerBackgroundStyle.APPLE_MUSIC.name
                } else {
                    if (prefs[PlayerBackgroundStyleKey] == PlayerBackgroundStyle.APPLE_MUSIC.name) {
                        prefs[PlayerBackgroundStyleKey] = (if (d == PlayerDesign.APPLE_MUSIC_V2)
                            PlayerBackgroundStyle.LIVE_MESH else PlayerBackgroundStyle.GRADIENT).name
                    }
                    if (d != PlayerDesign.APPLE_MUSIC_V2) {
                        prefs[PlayerArtworkStyleKey] = when (d) {
                            PlayerDesign.VINYL -> PlayerArtworkStyle.VINYL
                            PlayerDesign.CLOVER -> PlayerArtworkStyle.CLOVER
                            else -> PlayerArtworkStyle.CARD
                        }.name
                    }
                }
            }
        }
    }

    val track = rememberPreviewTrack()
    val playerConnection = LocalPlayerConnection.current
    var shown by remember(design) { mutableStateOf(design) }
    val upNext = remember(playerConnection, track?.id) {
        playerConnection?.player?.let { p ->
            val next = p.nextMediaItemIndex
            if (next in 0 until p.mediaItemCount) p.getMediaItemAt(next).mediaMetadata.title?.toString() else null
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 24.dp),
    ) {
        OptionSection(null) {
            Text(
                track?.let { "Previewing “${it.title}”" } ?: "Choose a player style",
                style = IosTheme.typography.footnote, color = IosTheme.colors.secondaryLabel,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(0.46f).pointerInput(shown) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onDragEnd = {
                            if (abs(dx) > 32.dp.toPx()) {
                                val index = shown.ordinal + if (dx < 0) 1 else -1
                                PlayerDesign.entries.getOrNull(index)?.let { shown = it }
                            }
                        },
                        onHorizontalDrag = { change, amount -> change.consume(); dx += amount }
                    )
                }, contentAlignment = Alignment.Center) {
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PlayerPhonePreview(specFor(shown), track, { 0L }, false,
                            width = maxWidth.coerceAtMost(140.dp), upNext = upNext)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(0.54f)) {
                    PlayerDesign.entries.forEach { option ->
                        DesignChoice(designName(option), shown == option, Modifier.fillMaxWidth()) { shown = option }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Divider()
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("In use · " + designName(design), modifier = Modifier.weight(1f),
                    style = IosTheme.typography.footnote, color = IosTheme.colors.secondaryLabel)
                if (shown != design) {
                    DesignChoice("Use " + designName(shown), false, Modifier.weight(1f)) { apply(shown) }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        if (shown != design) {
            OptionSection(null) { LinkRow("Return to " + designName(design)) { shown = design } }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                if (shown == PlayerDesign.APPLE_MUSIC_V2) {
                    OptionSection("Layout") {
                        Row(Modifier.fillMaxWidth().padding(6.dp)) {
                            PlayerLook.entries.forEach { option ->
                                DesignChoice(if (option == PlayerLook.HERO) "Full bleed" else "Square artwork",
                                    look == option, Modifier.weight(1f)) { setLook(option) }
                            }
                        }
                    }
                }
                val classic = shown == PlayerDesign.CARD || shown == PlayerDesign.VINYL || shown == PlayerDesign.CLOVER
                // Classic designs and V2's square layout take a background; full bleed and Apple Music paint their own.
                if (classic || (shown == PlayerDesign.APPLE_MUSIC_V2 && look == PlayerLook.SQUARED)) {
                    OptionSection("Background") {
                        BackgroundPicker(
                            current = specFor(shown).background,
                            design = shown,
                            artworkUrl = null,
                            spec = specFor(shown),
                            onPick = setBackground,
                        )
                        if (background == PlayerBackgroundStyle.STATIC || background == PlayerBackgroundStyle.CUSTOM_GRADIENT) {
                            Divider()
                            LinkRow(
                                if (background == PlayerBackgroundStyle.STATIC) "Edit color" else "Edit gradient",
                                onMoreOptions,
                            )
                        }
                    }
                }
                // Both Apple Music designs draw Apple's own progress bar, so the styles only apply to the classic ones.
                if (classic) OptionSection("Seek bar") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        items(SliderStyle.entries) { style ->
                            PickTile(
                                label = sliderLabelFor(style),
                                selected = sliderStyle == style,
                                onClick = { setSliderStyle(style) },
                            ) {
                                PlayerSeekBarSample(
                                    style = style,
                                    isPlaying = false,
                                    modifier = Modifier
                                        .size(width = 132.dp, height = 64.dp)
                                        .background(Color(0xFF1C1C1E)),
                                )
                            }
                        }
                    }
                }
                OptionSection(null) {
                    val heroLayout = shown == PlayerDesign.APPLE_MUSIC || (shown == PlayerDesign.APPLE_MUSIC_V2 && look == PlayerLook.HERO)
                    if (!heroLayout) {
                        SwitchRow("Artwork shadow", shadow, setShadow)
                        Divider()
                    }
                    SwitchRow("Show next track", showUpNext, setShowUpNext)
                    Divider()
                    SwitchRow("Volume bar", !hideVolumeBar) { setHideVolumeBar(!it) }
                    Divider()
                    LinkRow("More player options", onMoreOptions)
                }
            }
        }
    }
}

/** The song the previews play: what is playing now, else the last thing played. */
@Composable
private fun rememberPreviewTrack(): PreviewTrack? {
    val playerConnection = LocalPlayerConnection.current
    val playing by remember(playerConnection) { playerConnection?.mediaMetadata ?: MutableStateFlow(null) }
        .collectAsStateWithLifecycle()
    playing?.let { m ->
        return PreviewTrack(m.id, m.title, m.artists.joinToString(", ") { it.name }, m.thumbnailUrl, m.duration * 1000L)
    }
    val database = LocalDatabase.current.get()
    val recent by remember(database) {
        database.recentEvents(1).map { it.firstOrNull()?.song }
    }.collectAsStateWithLifecycle(initialValue = null)
    return recent?.let { s ->
        PreviewTrack(s.id, s.song.title, s.artists.joinToString(", ") { it.name }, s.song.thumbnailUrl, s.song.duration * 1000L)
    }
}

@Composable
private fun DesignChoice(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(ContinuousRoundedRectangle(14.dp))
        .background(if (active) IosTheme.tint.copy(alpha = 0.16f) else Color.Transparent)
        .selectable(active, onClick = onClick)
        .defaultMinSize(minHeight = 48.dp).padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center) {
        Text(label, style = IosTheme.typography.subheadline,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            color = IosTheme.colors.label)
    }
}

@Composable
private fun BackgroundPicker(
    current: PlayerBackgroundStyle,
    design: PlayerDesign,
    artworkUrl: String?,
    spec: PlayerLookSpec,
    onPick: (PlayerBackgroundStyle) -> Unit,
) {
    val styles = PlayerBackgroundStyle.entries
        .filter { (it != PlayerBackgroundStyle.BLUR && it != PlayerBackgroundStyle.GLASS) || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }
        .filter { it != PlayerBackgroundStyle.APPLE_MUSIC || design == PlayerDesign.APPLE_MUSIC_V2 }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = styles.indexOf(current).coerceAtLeast(0))
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(14.dp),
    ) {
        items(styles) { style ->
            PickTile(label = backgroundName(style), selected = current == style, onClick = { onPick(style) }) {
                Box(Modifier.size(width = 76.dp, height = 80.dp)) {
                    PlayerBackdropPreview(style, artworkUrl, isPlaying = false, spec = spec, heroArtwork = false, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun PickTile(label: String, selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val ring by animateColorAsState(if (selected) IosTheme.tint else Color.Transparent, tween(180), label = "pickRing")
    val lift by animateFloatAsState(if (selected) 1f else 0.96f, label = "pickLift")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer { scaleX = lift; scaleY = lift }
            .clickable(interactionSource = null, indication = null, onClick = onClick),
    ) {
        Box(
            Modifier
                .border(2.5.dp, ring, ContinuousRoundedRectangle(16.dp))
                .padding(4.dp)
                .clip(ContinuousRoundedRectangle(12.dp)),
        ) { content() }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = IosTheme.typography.caption,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) IosTheme.tint else IosTheme.colors.secondaryLabel,
            maxLines = 1,
        )
    }
}

@Composable
private fun OptionSection(title: String?, content: @Composable ColumnScope.() -> Unit) {
    Column {
        if (title != null) Text(
            title,
            style = IosTheme.typography.footnote,
            fontWeight = FontWeight.SemiBold,
            color = IosTheme.colors.secondaryLabel,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(ContinuousRoundedRectangle(IosMetrics.GroupedCornerRadius))
                .background(IosTheme.colors.secondarySystemGroupedBackground),
            content = content,
        )
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .defaultMinSize(minHeight = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = IosTheme.typography.body, color = IosTheme.colors.label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LinkRow(title: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = IosTheme.typography.body, color = IosTheme.tint, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Divider() = HorizontalDivider(
    Modifier.padding(start = 16.dp),
    color = IosTheme.colors.separator,
    thickness = IosMetrics.SeparatorThickness,
)

private fun designName(d: PlayerDesign) = when (d) {
    PlayerDesign.CARD -> "Card"
    PlayerDesign.VINYL -> "Vinyl"
    PlayerDesign.CLOVER -> "Clover"
    PlayerDesign.APPLE_MUSIC -> "Apple Music"
    PlayerDesign.APPLE_MUSIC_V2 -> "Apple Music v2"
}

private fun backgroundName(style: PlayerBackgroundStyle) = when (style) {
    PlayerBackgroundStyle.DEFAULT -> "Theme"
    PlayerBackgroundStyle.GRADIENT -> "Gradient"
    PlayerBackgroundStyle.BLUR -> "Blur"
    PlayerBackgroundStyle.GLOW_ANIMATED -> "Glow"
    PlayerBackgroundStyle.APPLE_MUSIC -> "Apple"
    PlayerBackgroundStyle.LIVE_MESH -> "Live mesh"
    PlayerBackgroundStyle.FLUID_MESH -> "Colour mesh"
    PlayerBackgroundStyle.STATIC -> "Solid"
    PlayerBackgroundStyle.CUSTOM_GRADIENT -> "Custom"
    PlayerBackgroundStyle.GLASS -> "Glass"
}

private fun sliderLabelFor(style: SliderStyle) = when (style) {
    SliderStyle.DEFAULT -> "Default"
    SliderStyle.WAVY -> "Wavy"
    SliderStyle.SLIM -> "Slim"
    SliderStyle.WAVEFORM -> "Waveform"
}

@Suppress("unused")
private val keepR = R.string.player_theme
