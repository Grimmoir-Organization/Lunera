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
import org.grimmoir.lunera.core.updater.*

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.grimmoir.lunera.ui.ios.foundation.IosTheme
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt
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

private fun duration(ms: Long): String = when {
    ms >= 3600000 -> "${ms / 3600000}h ${ms / 60000 % 60}m"
    ms >= 60000 -> "${ms / 60000}m"
    ms > 0 -> "${(ms / 1000).coerceAtLeast(1)}s"
    else -> "0m"
}

private val periods = listOf(7, 30, 90, 0, 1)
private val periodNames = listOf("7D", "30D", "90D", "All", "Today")
private val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val slots = listOf("AM", "Noon", "Eve", "Night")
private val slotHours = listOf("6 am–noon", "noon–5 pm", "5–9 pm", "9 pm–6 am")
private val rotationNames = listOf("Songs", "Folders", "Artists")
private fun percent(part: Long, total: Long) = (100.0 * part / total.coerceAtLeast(1)).roundToInt()

@Composable
internal fun UsagePage(nav: NavController) {
    val c = LocalContext.current
    val db = LocalDatabase.current.get()
    var period by rememberSaveable { mutableIntStateOf(1) }
    var reset by remember { mutableStateOf(false) }
    var since by remember { mutableLongStateOf(UsageClock.prefs(c).getLong("since", 0L)) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    var app by remember(period, since) { mutableLongStateOf(0L) }
    val range = periods[period]
    LaunchedEffect(range, since) {
        while (isActive) {
            UsageClock.flush(c)
            today = LocalDate.now()
            val first = if (range == 0) "" else today.minusDays(range - 1L).toString()
            app = UsageClock.prefs(c).all.entries.sumOf { (key, value) ->
                if (key >= first && key <= today.toString()) value as? Long ?: 0L else 0L
            }
            delay(15000)
        }
    }
    var summary by remember(range, since, today) { mutableStateOf<Insights?>(null) }
    LaunchedEffect(db, range, since, today) {
        val date = today
        combine(db.events(), LocalFolderIndex.updates) { all, folders ->
            val index = folders.flatMap { folder -> folder.songIds.map { it to folder } }.toMap()
            val backdrops = c.getSharedPreferences("listening_backdrops", 0)
            val rows = all.filter { it.event.id > since && it.event.playTime > 0 }.map { row ->
                val event = row.event
                val folder = index[event.songId]
                Listen(event.songId, row.song.title, event.timestamp, event.playTime, folder?.path, folder?.name,
                    row.song.artists.map { it.name }.filter {
                        it.isNotBlank() && !it.equals("<unknown>", true) && !it.equals("Unknown artist", true)
                    }, backdrops.getString(event.id.toString(), null))
            }
            insights(rows, date, range)
        }.flowOn(Dispatchers.Default).collect { summary = it }
    }
    UtilityPage(nav, "Listening Insights") {
        val data = summary
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Offline · From your listening history", Modifier.weight(1f), fontSize = 13.sp,
                color = IosTheme.colors.secondaryLabel)
            if (data != null) IconButton(onClick = {
                val message = "Lunera · ${periodNames[period]}\n${duration(data.ms)} of music · ${data.plays} plays · ${data.tracks} songs"
                c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                }, "Share listening insights"))
            }) {
                androidx.compose.material3.Icon(painterResource(R.drawable.ios_share), "Share listening insights",
                    Modifier.size(22.dp), tint = IosTheme.tint)
            }
        }
        Choices(periodNames, period) { period = it }
        if (data == null) Note("Loading listening history…") else {
            Pulse(data, app)
            ActivityMap(data)
            RotationPanel(data)
            InsightCard("Top backdrop pairing") {
                val pair = data.backdrop
                if (pair == null) Note("Play music with Lunera 2.2 or later to see your most used background.")
                else {
                    Text(pair.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Note("${percent(pair.ms, data.pairedTime)}% of tracked listening · ${duration(pair.ms)}")
                }
            }
        }
        TextButton(onClick = { reset = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Reset statistics")
        }
    }
    val scope = rememberCoroutineScope()
    if (reset) AlertDialog(onDismissRequest = { reset = false }, title = { Text("Reset statistics?") },
        text = { Text("History and playlists will be kept.") },
        confirmButton = { TextButton(onClick = { scope.launch {
            val last = db.latestEvent().first()?.event?.id ?: 0L
            UsageClock.prefs(c).edit().clear().putLong("since", last).apply()
            c.getSharedPreferences("listening_backdrops", 0).edit().clear().apply()
            UsageClock.start()
            since = last
            app = 0L
            reset = false
        } }) { Text("Reset") } }, dismissButton = { TextButton(onClick = { reset = false }) { Text("Cancel") } })
}

@Composable
private fun Choices(labels: List<String>, selected: Int, choose: (Int) -> Unit) {
    val colors = IosTheme.colors
    Row(Modifier.fillMaxWidth().background(colors.label.copy(.07f), CircleShape).padding(3.dp)) {
        labels.forEachIndexed { index, name ->
            val active = selected == index
            Box(Modifier.weight(1f).clip(CircleShape)
                .background(if (active) IosTheme.tint.copy(.2f) else Color.Transparent)
                .selectable(active, role = Role.Tab, onClick = { choose(index) })
                .heightIn(min = 42.dp).padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                Text(name, fontSize = 14.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) colors.label else colors.secondaryLabel)
            }
        }
    }
}

@Composable
private fun InsightCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = IosTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.secondarySystemGroupedBackground.copy(.88f))
        .border(1.dp, colors.label.copy(.12f), shape).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title.uppercase(java.util.Locale.ROOT), Modifier.semantics { heading() },
            fontSize = 13.sp, letterSpacing = .6.sp, fontWeight = FontWeight.SemiBold, color = colors.secondaryLabel)
        content()
    }
}

@Composable
private fun Pulse(data: Insights, app: Long) {
    val green = Color(0xFF39C987)
    val gold = Color(0xFFF2AC45)
    InsightCard("Listening pulse") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(duration(data.ms), Modifier.weight(1f), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
            data.peak?.let {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(listOf("Early bird", "Midday", "Evening", "Night owl")[it],
                        Modifier.background(IosTheme.tint.copy(.16f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("${data.streak}-day streak", fontSize = 13.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(IosTheme.colors.label.copy(.08f)),
            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (data.ms > 0) Spacer(Modifier.weight(data.ms.toFloat()).fillMaxHeight().background(green, CircleShape))
            if (app > 0) Spacer(Modifier.weight(app.toFloat()).fillMaxHeight().background(gold, CircleShape))
        }
        Row(Modifier.fillMaxWidth()) {
            listOf(green to "Audio · ${duration(data.ms)}", gold to "App open · ${duration(app)}").forEach { (color, label) ->
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.size(8.dp).background(color, CircleShape))
                    Text(label, Modifier.padding(start = 5.dp), fontSize = 12.sp)
                }
            }
        }
        Note(if (data.plays == 0) "No listening history for this period." else if (data.plays == 1) "1 play · 1 song" else "${data.plays} plays · ${data.tracks} " + if (data.tracks == 1) "song" else "songs")
    }
}

@Composable
private fun ActivityMap(data: Insights) {
    var selected by remember(data.cells) { mutableIntStateOf(data.cells.indices.maxByOrNull { data.cells[it].ms } ?: 0) }
    val max = data.cells.maxOf { it.ms }.coerceAtLeast(1)
    val colors = IosTheme.colors
    val tint = IosTheme.tint
    InsightCard("Time-of-day activity") {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(40.dp))
            weekdays.forEach { Text(it, Modifier.weight(1f), fontSize = 11.sp, textAlign = TextAlign.Center) }
        }
        Column {
            slots.forEachIndexed { row, name ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.width(40.dp), color = colors.secondaryLabel, fontSize = 12.sp)
                    repeat(7) { col ->
                        val index = row * 7 + col
                        val cell = data.cells[index]
                        val shape = RoundedCornerShape(7.dp)
                        Box(Modifier.weight(1f).height(39.dp)
                            .semantics { contentDescription = "${weekdays[col]} $name, ${duration(cell.ms)}" }
                            .selectable(selected == index, onClick = { selected = index }).padding(2.dp)
                            .background(if (cell.ms == 0L) colors.label.copy(.06f)
                                else tint.copy(.17f + .75f * cell.ms.toFloat() / max), shape)
                            .border(if (selected == index) 2.dp else 1.dp,
                                if (selected == index) colors.label else colors.label.copy(.1f), shape))
                    }
                }
            }
        }
        val cell = data.cells[selected]
        Column(Modifier.fillMaxWidth().background(colors.label.copy(.06f), RoundedCornerShape(12.dp)).padding(10.dp)) {
            Text("${weekdays[selected % 7]} · ${slotHours[selected / 7]} · ${duration(cell.ms)}",
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(cell.track?.let { "Top track · $it" } ?: "No plays in this time slot", fontSize = 13.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis, color = colors.secondaryLabel)
        }
    }
}

@Composable
private fun RotationPanel(data: Insights) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    InsightCard("Top rotation") {
        Choices(rotationNames, tab) { tab = it }
        val ranking = data.rotation[tab]
        if (ranking.isEmpty()) Note("No ${rotationNames[tab].lowercase()} recorded in this period.")
        ranking.forEachIndexed { i, item ->
            Row(Modifier.fillMaxWidth().background(IosTheme.colors.label.copy(.055f), RoundedCornerShape(14.dp))
                .padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(30.dp).background(IosTheme.tint.copy(.16f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center) { Text((i + 1).toString(), fontWeight = FontWeight.Bold) }
                Column(Modifier.weight(1f)) {
                    Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(item.detail, if (item.plays == 1) "1 play" else "${item.plays} plays", duration(item.ms)).joinToString(" · "),
                        color = IosTheme.colors.secondaryLabel, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Column(Modifier.width(57.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${percent(item.ms, data.ms)}%", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Box(Modifier.fillMaxWidth().height(5.dp).background(IosTheme.colors.label.copy(.12f), CircleShape)) {
                        Spacer(Modifier.fillMaxWidth(item.ms.toFloat() / data.ms).fillMaxHeight().background(IosTheme.tint, CircleShape))
                    }
                }
            }
        }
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
