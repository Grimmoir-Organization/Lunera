package org.grimmoir.lunera.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.grimmoir.lunera.ui.ios.foundation.IosTheme
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import org.grimmoir.lunera.ui.ios.compat.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.grimmoir.lunera.LocalDatabase
import org.grimmoir.lunera.utils.LocalFolderIndex

internal object UsageClock {
    private var started: Long? = null
    fun prefs(c: Context) = c.getSharedPreferences("usage21", Context.MODE_PRIVATE)
    fun start() { started = SystemClock.elapsedRealtime() }
    fun flush(c: Context, stop: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - (started ?: return)
        started = if (stop) null else now
        val store = prefs(c)
        var time = LocalDateTime.now().minusNanos(elapsed * 1000000)
        var left = elapsed
        val editor = store.edit()
        while (left > 0) {
            val day = time.toLocalDate()
            val midnight = day.plusDays(1).atStartOfDay()
            val part = java.time.Duration.between(time, midnight).toMillis().coerceIn(1L, left)
            editor.putLong(day.toString(), store.getLong(day.toString(), 0) + part)
            left -= part
            time = midnight
        }
        editor.apply()
    }
}

private fun duration(ms: Long): String {
    val seconds = ms / 1000
    val minutes = seconds / 60
    return when {
        minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
        minutes > 0 -> "${minutes}m ${seconds % 60}s"
        else -> "${seconds}s"
    }
}

private fun counted(n: Int, unit: String) = "$n $unit" + if (n == 1) "" else "s"
private data class UsageSummary(
    val time: String, val plays: Int, val tracks: Int, val active: Int, val streak: Long,
    val songs: List<Pair<String, Int>>, val artists: List<Pair<String, Int>>,
    val folders: List<Pair<String, Int>>, val recent: List<Pair<String, Long>>,
)

@Composable
internal fun UsagePage(nav: NavController) {
    val c = LocalContext.current
    val db = LocalDatabase.current.get()
    val days = listOf(1, 7, 30, 0)
    var range by remember { mutableIntStateOf(7) }
    var reset by remember { mutableStateOf(false) }
    var app by remember { mutableStateOf("") }
    var summary by remember(range) { mutableStateOf<UsageSummary?>(null) }
    LaunchedEffect(range, reset) {
        while (isActive) {
            UsageClock.flush(c)
            val today = LocalDate.now()
            app = duration(UsageClock.prefs(c).all.entries.sumOf { (key, v) ->
                if (key != "since" && (range == 0 || key > today.minusDays(range.toLong()).toString())) v as? Long ?: 0L else 0L
            })
            delay(15000)
        }
    }
    LaunchedEffect(db, range, reset) {
        val since = UsageClock.prefs(c).getLong("since", 0L)
        combine(db.events(), LocalFolderIndex.updates) { all, folders ->
            val today = LocalDate.now()
            val rows = all.filter { it.event.id > since && it.event.playTime > 0 && (range == 0 || it.event.timestamp.toLocalDate() > today.minusDays(range.toLong())) }
            val folder = buildMap { folders.forEach { f -> f.songIds.forEach { put(it, f.name) } } }
            val byDay = rows.groupBy { it.event.timestamp.toLocalDate() }
            var streak = 0L
            while (today.minusDays(streak) in byDay) streak++
            fun ranked(names: List<String>) = names.groupingBy { it }.eachCount().entries
                .sortedByDescending { it.value }.take(5).map { it.key to it.value }
            UsageSummary(duration(rows.sumOf { it.event.playTime }), rows.size,
                rows.distinctBy { it.event.songId }.size, byDay.size, streak,
                rows.groupBy { it.event.songId }.values.sortedByDescending { it.size }.take(5)
                    .map { it.first().song.title to it.size },
                ranked(rows.flatMap { r -> r.song.artists.map { it.name } }
                    .filter { it.isNotBlank() && !it.equals("<unknown>", true) && !it.equals("Unknown artist", true) }),
                ranked(rows.mapNotNull { folder[it.event.songId] }),
                byDay.toSortedMap(reverseOrder()).entries.take(7).map { (day, plays) ->
                    val label = when (day) {
                        today -> "Today"
                        today.minusDays(1) -> "Yesterday"
                        else -> day.format(java.time.format.DateTimeFormatter.ofPattern(if (day.year == today.year) "d MMM" else "d MMM yyyy"))
                    }
                    label to plays.sumOf { it.event.playTime }
                })
        }.flowOn(Dispatchers.Default).collect { summary = it }
    }
    UtilityPage(nav, "Listening stats") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { n -> FilterChip(selected = range == n, onClick = { range = n },
                label = { Text(when(n) { 0 -> "All time"; 1 -> "Today"; else -> "$n days" }, fontSize = 14.sp) },
                modifier = Modifier.heightIn(min = 48.dp)) }
        }
        val data = summary
        if (data == null) {
            Note("Loading listening history…")
        } else {
            Panel("Listening time") {
                Text(data.time, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
                Note(counted(data.plays, "play") + "  ·  " + counted(data.tracks, "song"))
                if (data.plays > 0) {
                    Note(counted(data.active, "active day") + if (range != 1 && data.streak > 0) "  ·  ${data.streak}-day streak" else "")
                } else {
                    Note("Play a song to see your listening activity here.")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Time in app", Modifier.weight(1f))
                    Text(app, fontWeight = FontWeight.SemiBold)
                }
                Note("Listening includes background playback. Time in app counts only when Lunera is on screen.")
            }
            if (data.recent.isNotEmpty() && range != 1) Panel("Recent listening") {
                val max = data.recent.maxOf { it.second }.coerceAtLeast(1L)
                data.recent.forEach { (day, ms) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(day, fontSize = 14.sp)
                        Text(duration(ms), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    val width by androidx.compose.animation.core.animateFloatAsState(ms.toFloat()/max, label = "Listening time")
                    Box(Modifier.fillMaxWidth().height(6.dp).background(IosTheme.colors.label.copy(alpha = .12f), CircleShape)) {
                        Box(Modifier.fillMaxWidth(width.coerceIn(.01f, 1f)).fillMaxHeight().background(IosTheme.tint, CircleShape))
                    }
                }
            }
            Ranking("Top songs", data.songs)
            Ranking("Top artists", data.artists)
            Ranking("Top folders", data.folders)
        }
        TextButton(onClick = { reset = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Reset statistics") }
    }
    val scope = rememberCoroutineScope()
    if (reset) AlertDialog(onDismissRequest = { reset = false }, title = { Text("Reset statistics?") },
        text = { Text("History and playlists will be kept.") },
        confirmButton = { TextButton(onClick = { scope.launch {
            val last = db.latestEvent().first()?.event?.id ?: 0
            UsageClock.prefs(c).edit().clear().putLong("since", last).apply()
            UsageClock.start()
            reset = false
        } }) { Text("Reset") } }, dismissButton = { TextButton(onClick = { reset = false }) { Text("Cancel") } })
}

@Composable
internal fun NotificationPage(nav: NavController) {
    val c = LocalContext.current
    val manager = androidx.core.app.NotificationManagerCompat.from(c)
    var enabled by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        enabled = manager.areNotificationsEnabled()
        onPauseOrDispose {}
    }
    SettingsPage(nav, "Notifications", horizontalPadding = 20.dp) {
        Text(if (enabled) "App notifications are allowed" else "App notifications are disabled")
        TextButton(onClick = { c.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, c.packageName)) }) { Text("Manage Android notifications") }
        TextButton(onClick = { nav.navigate("settings/update") }) { Text("Update alerts") }
        Text("Use the playback notification to pause, skip or close playback. Android controls which buttons appear on the lock screen.")
    }
}
