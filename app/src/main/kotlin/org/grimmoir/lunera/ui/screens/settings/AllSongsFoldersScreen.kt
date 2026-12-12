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
    val prefs by context.dataStore.data.collectAsStateWithLifecycle(initialValue = androidx.datastore.preferences.core.emptyPreferences())
    val excluded = prefs[ExcludedFromAllSongs].orEmpty()
    val scope = rememberCoroutineScope()
    SettingsLazyPage(navController, "Folders in All Songs", horizontalPadding = 16.dp, actions = {
        TextButton(onClick = { scope.launch { context.dataStore.edit { it.remove(ExcludedFromAllSongs) } } },
            enabled = excluded.isNotEmpty()) { Text("Include all") }
    }) {
        item {
            Text("New folders are included by default. Unchecked folders still play separately in Folders and appear in History.",
                style = AppTheme.typography.bodyMedium, color = AppTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp))
            if (folders.isEmpty()) TextButton(onClick = { navController.navigate("settings/player/local_folders") }) {
                Text("Choose music folders")
            }
        }
        items(folders, key = { it.path }) { folder ->
            val included = folder.path !in excluded
            Row(Modifier.fillMaxWidth().toggleable(included, role = Role.Checkbox) { checked ->
                scope.launch {
                    context.dataStore.edit {
                        val previous = it[ExcludedFromAllSongs].orEmpty()
                        it[ExcludedFromAllSongs] = if (checked) previous - folder.path else previous + folder.path
                    }
                }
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
