package org.grimmoir.lunera.ui.screens.settings

import android.content.Context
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

private fun duration(ms: Long) = "${ms / 3600000}h ${ms / 60000 % 60}m ${ms / 1000 % 60}s"

@Composable
internal fun UsagePage(nav: NavController) {
    val c = LocalContext.current
    val db = LocalDatabase.current.get()
    val days = listOf(1, 7, 30, 0)
    var range by remember { mutableIntStateOf(7) }
    var reset by remember { mutableStateOf(false) }
    var app by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf(emptyList<String>()) }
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
            fun ranked(names: List<String>) = names.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
                .take(5).joinToString("\n") { "${it.key}  ·  ${it.value}" }.ifEmpty { "No plays yet" }
            listOf("Listening time   " + duration(rows.sumOf { it.event.playTime }),
                "${rows.size} plays   ·   ${rows.distinctBy { it.event.songId }.size} tracks",
                "${byDay.size} active days   ·   $streak consecutive days",
                "Top songs\n" + ranked(rows.map { it.song.title }),
                "Top artists\n" + ranked(rows.flatMap { r -> r.song.artists.map { it.name.replace("<unknown>", "Unknown artist") } }),
                "Top folders\n" + ranked(rows.mapNotNull { folder[it.event.songId] }),
                "Recent listening\n" + byDay.toSortedMap(reverseOrder()).entries.take(7).joinToString("\n") { (day, plays) -> "$day    " + duration(plays.sumOf { it.event.playTime }) })
        }.flowOn(Dispatchers.Default).collect { summary = it }
    }
    SettingsPage(nav, "Listening & app usage", horizontalPadding = 16.dp) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            days.forEach { n -> FilterChip(selected = range == n, onClick = { range = n },
                label = { Text(when(n) { 0 -> "All time"; 1 -> "Today"; else -> "$n days" }) }, modifier = Modifier.padding(end = 6.dp)) }
        }
        (listOf("App open   $app") + summary).forEach { line ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { Text(line, Modifier.padding(16.dp)) }
        }
        Text("App time counts foreground use since this update. Listening includes background plays recorded in History.")
        TextButton(onClick = { reset = true }) { Text("Reset statistics") }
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
