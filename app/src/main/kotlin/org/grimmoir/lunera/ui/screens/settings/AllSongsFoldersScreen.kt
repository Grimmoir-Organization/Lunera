package org.grimmoir.lunera.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import org.grimmoir.lunera.LocalPlayerAwareWindowInsets
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import org.grimmoir.lunera.ui.ios.compat.*
import org.grimmoir.lunera.ui.screens.library.LocalMusicViewModel
import org.grimmoir.lunera.utils.StorageLabels
import org.grimmoir.lunera.utils.dataStore

internal val ExcludedFromAllSongs = stringSetPreferencesKey("lunera_all_songs_excluded_paths")

@Composable
fun AllSongsFoldersScreen(navController: NavController) {
    val vm: LocalMusicViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var draft by remember { mutableStateOf<Set<String>?>(null) }
    var saved by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(context) {
        draft = context.dataStore.data.first()[ExcludedFromAllSongs].orEmpty()
    }
    val excluded = draft.orEmpty()
    val editable = draft != null && !saving
    androidx.activity.compose.BackHandler(saving) {}
    val includedCount = folders.count { it.path !in excluded }
    val bottom = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize()) {
        SettingsLazyPage(
            navController, "Folders in All Songs",
            modifier = Modifier.fillMaxSize().padding(bottom = bottom + 80.dp),
            horizontalPadding = 16.dp,
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("$includedCount of ${folders.size} selected", modifier = Modifier.weight(1f),
                        style = AppTheme.typography.titleSmall)
                    TextButton(onClick = {
                        draft = emptySet()
                        saved = false
                        failed = false
                    }, enabled = editable && excluded.isNotEmpty()) { Text("Include all") }
                }
                Text("Unchecked folders stay in Folders and History.",
                    style = AppTheme.typography.bodyMedium, color = AppTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp))
                if (folders.isEmpty()) TextButton(onClick = { navController.navigate("settings/player/local_folders") }) {
                    Text("Choose music folders")
                }
            }
            items(folders, key = { it.path }) { folder ->
                val included = folder.path !in excluded
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    .background(AppTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp))
                    .toggleable(included, enabled = editable, role = Role.Checkbox) { checked ->
                        draft = if (checked) draft.orEmpty() - folder.path else draft.orEmpty() + folder.path
                        saved = false
                        failed = false
                    }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(folder.name, style = AppTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${folder.songIds.size} songs · " + StorageLabels.storageName(context, folder.storageId) + " / " + folder.relativePath,
                            style = AppTheme.typography.bodySmall, color = AppTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Checkbox(checked = included, onCheckedChange = null)
                }
            }
        }
        Button(modifier = Modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp, bottom = bottom + 14.dp)
            .fillMaxWidth().heightIn(min = 50.dp), enabled = editable && !saved, onClick = {
            saving = true
            scope.launch {
                try {
                    context.dataStore.edit { it[ExcludedFromAllSongs] = excluded }
                    saved = true
                    failed = false
                } catch (_: java.io.IOException) {
                    failed = true
                } finally {
                    saving = false
                }
            }
        }) {
            Text(when {
                saving -> "Saving…"
                failed -> "Save failed · Retry"
                saved -> "Saved"
                else -> "Done"
            })
        }
    }
}
