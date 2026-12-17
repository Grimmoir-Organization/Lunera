package org.grimmoir.lunera.ui.screens.settings

import androidx.compose.foundation.layout.*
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
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(context) {
        draft = context.dataStore.data.first()[ExcludedFromAllSongs].orEmpty()
    }
    val excluded = draft.orEmpty()
    val editable = draft != null && !saving
    androidx.activity.compose.BackHandler(saving) {}
    SettingsLazyPage(navController, "Folders in All Songs", horizontalPadding = 16.dp, actions = {
        TextButton(enabled = editable, onClick = {
            saving = true
            scope.launch {
                try {
                    context.dataStore.edit { it[ExcludedFromAllSongs] = excluded }
                    navController.navigateUp()
                } catch (_: java.io.IOException) {
                    failed = true
                } finally {
                    saving = false
                }
            }
        }) { Text(if (saving) "Saving…" else "Done") }
    }) {
        item {
            if (failed) Text("Couldn’t save the changes. Tap Done to retry.")
            TextButton(onClick = { draft = emptySet() }, enabled = editable && excluded.isNotEmpty()) { Text("Include all") }
            Text("New folders are included by default. Unchecked folders still play separately in Folders and appear in History.",
                style = AppTheme.typography.bodyMedium, color = AppTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp))
            if (folders.isEmpty()) TextButton(onClick = { navController.navigate("settings/player/local_folders") }) {
                Text("Choose music folders")
            }
        }
        items(folders, key = { it.path }) { folder ->
            val included = folder.path !in excluded
            Row(Modifier.fillMaxWidth().toggleable(included, enabled = editable, role = Role.Checkbox) { checked ->
                draft = if (checked) draft.orEmpty() - folder.path else draft.orEmpty() + folder.path
            }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(folder.name, style = AppTheme.typography.titleMedium)
                    Text(StorageLabels.storageName(context, folder.storageId) + " / " + folder.relativePath + " · " + folder.songIds.size,
                        style = AppTheme.typography.bodySmall, color = AppTheme.colorScheme.onSurfaceVariant)
                }
                Checkbox(checked = included, onCheckedChange = null)
            }
        }
    }
}
