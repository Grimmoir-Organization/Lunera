package org.grimmoir.lunera.ui.menu

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.grimmoir.lunera.LocalPlayerConnection
import org.grimmoir.lunera.utils.LocalLyricsTiming
import org.grimmoir.lunera.db.entities.LyricsEntity
import org.grimmoir.lunera.db.entities.SongEntity
import org.grimmoir.lunera.models.MediaMetadata
import org.grimmoir.lunera.ui.component.*
import org.grimmoir.lunera.ui.ios.compat.*
import org.grimmoir.lunera.viewmodels.LocalLyricsEditorViewModel

@Composable
fun LyricsMenu(
    playerSheet: BottomSheetState,
    lyricsProvider: () -> LyricsEntity?,
    songProvider: () -> SongEntity?,
    mediaMetadataProvider: () -> MediaMetadata,
    onDismiss: () -> Unit,
    onShowOffsetDialog: () -> Unit = {},
    viewModel: LocalLyricsEditorViewModel = androidx.hilt.navigation.compose.hiltViewModel(),
) {
    // The overlay is hosted above navigation and can outlive the expanded player.
    // Never recompose a previous lyrics popup on the library underneath it.
    if (playerSheet.isCollapsed || playerSheet.isDismissed) {
        SideEffect { onDismiss() }
        return
    }
    val context = LocalContext.current
    val connection = LocalPlayerConnection.current
    val metadata = mediaMetadataProvider()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val entry = lyricsProvider()?.takeIf { it.id == metadata.id }
    val stored = entry?.lyrics.orEmpty()
    val source = when {
        stored.isBlank() || stored == LyricsEntity.LYRICS_NOT_FOUND -> "Place a matching .lrc beside the song in a folder Lunera can read."
        entry?.provider?.startsWith("Manual") == true -> "Saved manually · protected from auto-import"
        else -> "Loaded automatically · local lyrics"
    }
    LaunchedEffect(metadata.id, stored) { viewModel.refresh(metadata.id, stored) }
    var editing by remember(metadata.id) { mutableStateOf(false) }
    var syncing by remember(metadata.id) { mutableStateOf(false) }
    var importId by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && importId == metadata.id && state.id == metadata.id) {
            viewModel.import(context, uri)
            syncing = false
            editing = true
        } else if (!editing) {
            // Cancelling from the editor keeps its draft. Direct import returns to the player.
            onDismiss()
        }
        importId = null
    }
    fun pickFile() {
        importId = metadata.id
        picker.launch(arrayOf("*/*"))
    }
    if (editing && state.id == metadata.id) IosPageSheet("Lyrics", onDismiss = onDismiss) {
        val lines = remember(state.text) { state.text.lines() }
        val indices = remember(lines) { lines.indices.filter { LocalLyricsTiming.isLyric(lines[it]) } }
        val count = indices.count { it < state.nextLine }
        val next = indices.getOrNull(count)?.let { LocalLyricsTiming.words(lines[it]) }
        val playing = connection?.isPlaying?.collectAsStateWithLifecycle()?.value == true
        val panel = Modifier.fillMaxWidth().background(
            AppTheme.colorScheme.background.copy(alpha = 0.88f), RoundedCornerShape(20.dp)
        ).padding(16.dp)
        Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(panel, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(metadata.title, style = AppTheme.typography.titleMedium, maxLines = 2)
                    Text(if (state.dirty) "Unsaved changes" else source, style = AppTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { syncing = !syncing }, enabled = syncing || indices.isNotEmpty()) {
                            Text(if (syncing) "Edit text" else "Sync lines")
                        }
                        TextButton(onClick = ::pickFile, enabled = !state.saving) { Text("Import file") }
                    }
                }
                if (!syncing) {
                    Column(panel, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${indices.size} lines · " + if (LocalLyricsTiming.hasTimestamps(state.text)) "Timed" else "Plain text",
                            style = AppTheme.typography.bodySmall)
                        OutlinedTextField(value = state.text, onValueChange = viewModel::edit,
                            label = { Text("Lyrics") }, modifier = Modifier.fillMaxWidth(), minLines = 7, maxLines = 14)
                    }
                } else {
                    Column(panel, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Synced $count of ${indices.size}", style = AppTheme.typography.bodySmall)
                        Text(next ?: "All lines timed", style = AppTheme.typography.titleMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { connection?.player?.let { if (it.isPlaying) it.pause() else it.play() } }) {
                                Text(if (playing) "Pause" else "Play")
                            }
                            TextButton(onClick = { connection?.player?.seekTo(0); viewModel.restart() }) { Text("Restart sync") }
                        }
                        Button(onClick = { connection?.player?.currentPosition?.let(viewModel::stamp) },
                            enabled = next != null && connection != null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("Stamp line at current time")
                        }
                    }
                }
            }
            state.message?.let { Text(it, style = AppTheme.typography.bodySmall) }
            Button(onClick = viewModel::save, enabled = indices.isNotEmpty() && !state.saving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (state.saving) "Saving…" else "Save lyrics")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp + menuBottomInset())) {
        IosSettingsGroup(items = listOf(
            IosSettingsItem(title = { Text("Edit & sync lyrics") }, description = { Text(source) }, leadingContent = { SymbolIcon(sf("pencil"), null) }, onClick = { editing = true }),
            IosSettingsItem(title = { Text("Import lyric file") }, description = { Text("LRC, SRT, VTT or plain text") }, leadingContent = { SymbolIcon(sf("doc"), null) }, onClick = { pickFile() }),
            IosSettingsItem(title = { Text("Timing offset") }, leadingContent = { SymbolIcon(sf("clock"), null) }, onClick = { onDismiss(); onShowOffsetDialog() })
        ))
    }
}
