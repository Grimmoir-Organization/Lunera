package org.grimmoir.lunera.ui.screens.settings

import android.content.Context
import androidx.compose.ui.res.painterResource
import org.grimmoir.lunera.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import android.provider.Settings
import android.content.Intent
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import org.grimmoir.lunera.core.updater.*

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
    return "%02d:%02d:%02d".format(java.util.Locale.ROOT, seconds / 3600, seconds / 60 % 60, seconds % 60)
}

private fun counted(n: Int, unit: String) = "$n $unit" + if (n == 1) "" else "s"
private data class UsageSummary(
    val time: String, val plays: Int, val tracks: Int,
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
    var app by remember(range) { mutableStateOf("00:00:00") }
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
            val first = if (range == 0) byDay.keys.minOrNull() ?: today else today.minusDays(range - 1L)
            val span = (today.toEpochDay() - first.toEpochDay() + 1).coerceAtLeast(1)
            val bins = if (range == 1) 24 else minOf(30L, span).toInt()
            val totals = LongArray(bins)
            for (r in rows) {
                val time = r.event.timestamp
                val index = if (range == 1) time.hour else
                    ((time.toLocalDate().toEpochDay() - first.toEpochDay()) * bins / span).toInt()
                totals[index.coerceIn(0, bins - 1)] += r.event.playTime
            }
            val chart = totals.mapIndexed { i, value ->
                val start = first.plusDays((i * span + bins - 1) / bins)
                val label = when (range) {
                    1 -> "%02d:00".format(i)
                    7 -> start.format(java.time.format.DateTimeFormatter.ofPattern("EEE"))
                    else -> start.format(java.time.format.DateTimeFormatter.ofPattern(if (span > 365) "MMM yy" else "d MMM"))
                }
                label to value
            }
            fun ranked(names: List<String>) = names.groupingBy { it }.eachCount().entries
                .sortedByDescending { it.value }.take(3).map { it.key to it.value }
            UsageSummary(duration(rows.sumOf { it.event.playTime }), rows.size,
                rows.distinctBy { it.event.songId }.size,
                rows.groupBy { it.event.songId }.values.sortedByDescending { it.size }.take(3)
                    .map { it.first().song.title to it.size },
                ranked(rows.flatMap { r -> r.song.artists.map { it.name } }
                    .filter { it.isNotBlank() && !it.equals("<unknown>", true) && !it.equals("Unknown artist", true) }),
                ranked(rows.mapNotNull { folder[it.event.songId] }),
                chart)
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
            Panel("Listening time", R.drawable.graphic_eq) {
                Text(data.time, fontSize = 32.sp, lineHeight = 38.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatIcon(R.drawable.play)
                    Note(counted(data.plays, "play"))
                    Spacer(Modifier.width(4.dp))
                    StatIcon(R.drawable.music_note)
                    Note(counted(data.tracks, "song"))
                }
                if (data.plays == 0) Note("No listening history for this period.")
                else ListeningChart(data.recent, range)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatIcon(R.drawable.history)
                    Text("Time in app", Modifier.weight(1f), fontSize = 14.sp)
                    Text(app, fontSize = 16.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
                }
            }
            Ranking("Top songs", R.drawable.music_note, data.songs)
            Ranking("Top artists", R.drawable.artist, data.artists)
            Ranking("Top folders", R.drawable.lunera_folder_outline, data.folders)
        }
        TextButton(onClick = { reset = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            StatIcon(R.drawable.restore)
            Spacer(Modifier.width(8.dp))
            Text("Reset statistics")
        }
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
private fun StatIcon(icon: Int) {
    androidx.compose.material3.Icon(painterResource(icon), null, Modifier.size(18.dp), tint = IosTheme.tint)
}

@Composable
private fun ListeningChart(values: List<Pair<String, Long>>, range: Int) {
    val peak = values.maxOf { it.second }.coerceAtLeast(1L)
    val grid = IosTheme.colors.label.copy(.12f)
    val radius = RoundedCornerShape(5.dp)
    Row(Modifier.fillMaxWidth().height(112.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End) {
            val scale = when {
                peak >= 3_600_000 -> 3_600_000L to "h"
                peak >= 60_000 -> 60_000L to "m"
                else -> 1000L to "s"
            }
            for (fraction in listOf(1f, .5f, 0f)) {
                val n = peak * fraction / scale.first
                val label = if (fraction == 0f) "0" else if (n < .1f) "<0.1" + scale.second
                    else "%.1f".format(java.util.Locale.ROOT, n).removeSuffix(".0") + scale.second
                Text(label, fontSize = 11.sp, color = IosTheme.colors.label.copy(.8f))
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight().padding(vertical = 7.dp)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                repeat(3) { Spacer(Modifier.fillMaxWidth().height(1.dp).background(grid)) }
            }
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.Bottom) {
                for ((label, ms) in values) {
                    Box(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = "$label, ${duration(ms)}" },
                        contentAlignment = Alignment.BottomCenter) {
                        if (ms > 0) Box(Modifier.widthIn(max = 26.dp).fillMaxWidth(.72f)
                            .fillMaxHeight((ms.toFloat() / peak).coerceIn(.03f, 1f))
                            .background(IosTheme.tint.copy(if (ms == peak) 1f else .66f), radius))
                    }
                }
            }
        }
    }
    val ticks = when {
        range == 1 -> listOf(0, 6, 12, 18, 23)
        range == 7 -> (0..6).toList()
        else -> listOf(0, values.size / 2, values.lastIndex).distinct()
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ticks.forEach { Text(values[it].first, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center) }
    }
}

@Composable
internal fun NotificationPage(nav: NavController) {
    val c = LocalContext.current
    val manager = c.getSystemService(android.app.NotificationManager::class.java)
    var enabled by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    var alerts by remember { mutableStateOf(getUpdateNotificationsSetting(c)) }
    val names = mapOf("music_channel_01" to "Playback controls", "updates" to "Available updates",
        "download_progress_channel" to "Download progress")
    var channels by remember { mutableStateOf(manager.notificationChannels) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        enabled = manager.areNotificationsEnabled()
        channels = manager.notificationChannels
        alerts = getUpdateNotificationsSetting(c)
        onPauseOrDispose {}
    }
    fun open(channel: String? = null) {
        val intent = Intent(if (channel == null) Settings.ACTION_APP_NOTIFICATION_SETTINGS else Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)
        if (channel != null) intent.putExtra(Settings.EXTRA_CHANNEL_ID, channel)
        runCatching { c.startActivity(intent) }.onFailure {
            c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + c.packageName)))
        }
    }
    UtilityPage(nav, "Notifications") {
        Panel("Android notifications") {
            TextButton(onClick = { open() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (enabled) "Manage all notifications" else "Allow notifications in Android")
            }
            if (enabled) for ((id, title) in names) {
                val channel = channels.firstOrNull { it.id == id } ?: continue
                TextButton(onClick = { open(id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(title, Modifier.weight(1f))
                    Text(if (channel.importance == 0) "Off  ›" else "On  ›")
                }
            }
        }
        Panel("Software updates") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Notify me about updates", Modifier.weight(1f))
                Switch(alerts, { alerts = it; saveUpdateNotificationsSetting(c, it) })
            }
            if (!getAutoUpdateCheckSetting(c)) TextButton(onClick = { nav.navigate("settings/update") }) {
                Text("Turn on automatic checks in Software Update")
            }
        }
    }
}
