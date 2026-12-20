/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package org.grimmoir.lunera.core.changelog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import org.grimmoir.lunera.core.updater.InstalledNotes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.grimmoir.lunera.BuildConfig
import org.grimmoir.lunera.R
import org.grimmoir.lunera.ui.ios.foundation.IosTheme
import org.grimmoir.lunera.ui.screens.settings.UtilityPage
import org.json.JSONObject

private data class Group(val title: String, val icon: Int, val changes: List<String>)

private val previous = listOf(
    Group("2.1.10.1", R.drawable.update, listOf("The update offer gained rounded corners and space at the sides.")),
    Group("2.1.10", R.drawable.update, listOf("Offline release notes appear once after an update. Lunera reopens when Android allows it.")),
    Group("2.1.9", R.drawable.update, listOf("Installed version follows the release status from GitHub and remembers it offline.")),
    Group("2.1.8", R.drawable.update, listOf("Saved songs appear during startup. Verified updates use Android’s installer.")),
    Group("2.1.7", R.drawable.update, listOf("Update downloads and verifies the APK before opening the installer.")),
    Group("2.1.6", R.drawable.update, listOf("What’s new groups fixes and improvements by version and works offline.")),
    Group("2.1.5", R.drawable.update, listOf(
        "Download progress stays silent. Lunera checks for updates more often in the background.",
        "The reminder button now says Later.")),
    Group("2.1.4", R.drawable.edit, listOf(
        "Preview the banner crop before saving. Use the pencil to edit it again.",
        "Listening charts now show labels and play counts.")),
    Group("2.1.3", R.drawable.history, listOf(
        "Update alerts show the release type. Choosing Later pauses both reminders for that version.")),
    Group("2.1.2", R.drawable.tune, listOf(
        "Search the current list with a simpler search bar.",
        "Rotate, reset or crop your background. View listening time on a chart.")),
    Group("2.1.1", R.drawable.graphic_eq, listOf(
        "Animated bars identify the playing song. Backups have separate import and export sections.")),
    Group("2.1.0", R.drawable.music_note, listOf(
        "Search keeps your queue intact. History has its own tab.",
        "Customize folder and playlist banners, back up local data and compare listening time with time in the app.")),
    Group("2.0.0", R.drawable.library_music, listOf(
        "Choose which scanned folders appear in All Songs.",
        "Play or shuffle one folder at a time. History includes songs from every folder."))
)

private fun readNotes(json: String): List<Group> {
    val release = JSONObject(json)
    require(release.getString("description").substringBefore(" ·") == "Lunera ${BuildConfig.VERSION_NAME}")
    val sections = release.getJSONArray("changelog")
    return List(sections.length()) { index ->
        val section = sections.getJSONObject(index)
        val title = section.getString("title")
        val items = section.getJSONArray("items")
        val icon = when (title) {
            "Fixed" -> R.drawable.check
            "Improved" -> R.drawable.tune
            else -> R.drawable.star
        }
        Group(title, icon, List(items.length()) { items.getString(it) })
    }
}

@Composable
fun ChangelogScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    versionTag: String = "v${BuildConfig.VERSION_NAME}",
) {
    val assets = LocalContext.current.assets
    val groups by produceState<List<Group>?>(null, assets) {
        value = withContext(Dispatchers.IO) {
            runCatching { assets.open("changelog.json").bufferedReader().use { readNotes(it.readText()) } }
                .getOrDefault(emptyList())
        }
    }
    val colors = IosTheme.colors
    UtilityPage(navController, "What's new") {
        Column(Modifier.fillMaxWidth().background(colors.secondarySystemGroupedBackground,
            RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Lunera ${BuildConfig.VERSION_NAME}", Modifier.semantics { heading() },
                color = colors.label, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (groups?.isEmpty() == true) Text("No notes available for this version.", color = colors.label)
            groups.orEmpty().forEach { group ->
                HorizontalDivider(color = colors.label.copy(alpha = .12f))
                GroupTitle(group)
                Changes(group)
            }
        }
        Text("Previous versions", Modifier.padding(start = 8.dp, top = 8.dp)
            .semantics { heading() }, color = colors.label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.fillMaxWidth().background(colors.secondarySystemGroupedBackground, RoundedCornerShape(22.dp))) {
            previous.forEachIndexed { index, group ->
                var open by rememberSaveable(group.title) { mutableStateOf(false) }
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = colors.label.copy(alpha = .12f))
                Row(Modifier.fillMaxWidth().semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                    .clickable(role = Role.Button) { open = !open }.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    GroupTitle(group)
                    Spacer(Modifier.weight(1f))
                    Icon(painterResource(if (open) R.drawable.arrow_upward else R.drawable.arrow_downward),
                        null, Modifier.size(20.dp), tint = colors.label)
                }
                AnimatedVisibility(open) {
                    Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) { Changes(group) }
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(group: Group) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(group.icon), null, Modifier.size(34.dp)
            .background(IosTheme.tint.copy(alpha = .14f), CircleShape).padding(7.dp), tint = IosTheme.tint)
        Text(group.title, color = IosTheme.colors.label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Changes(group: Group) {
    group.changes.forEach { change ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.padding(top = 9.dp, start = 14.dp, end = 14.dp).size(6.dp).background(IosTheme.tint, CircleShape))
            Text(change, color = IosTheme.colors.label, fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}

/** True while deciding or showing notes so an available update never overlaps them. */
@Composable
internal fun InstalledNotesDialog(route: String?, onDone: () -> Unit): Boolean {
    val context = LocalContext.current.applicationContext
    val groups by produceState<List<Group>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (!InstalledNotes.pending(context)) emptyList()
                else context.assets.open("changelog.json").bufferedReader().use { readNotes(it.readText()) }
            }.getOrDefault(emptyList())
        }
    }
    var closed by remember { mutableStateOf(false) }
    if (closed || groups?.isEmpty() == true) return false
    if (groups == null || route == null) return true
    // Keep explicit links and the installer usable. Show the summary on returning to the library.
    if (route !in listOf("songs", "library", "playlists", "history", "update", "settings/update")) return true
    val colors = IosTheme.colors
    val done = {
        InstalledNotes.acknowledge(context)
        closed = true
        onDone()
    }
    org.grimmoir.lunera.core.updater.UpdateDialogFrame(
        onDismiss = done,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("What’s new", color = colors.label, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Lunera ${BuildConfig.VERSION_NAME}", color = colors.secondaryLabel, fontSize = 15.sp)
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                groups.orEmpty().forEachIndexed { index, group ->
                    if (index > 0) HorizontalDivider(color = colors.label.copy(alpha = .12f))
                    GroupTitle(group)
                    Changes(group)
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.Button(onClick = done, modifier = Modifier.fillMaxWidth()) {
                Text("OK", fontWeight = FontWeight.SemiBold)
            }
        }
    )
    return true
}
