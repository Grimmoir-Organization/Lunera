package org.grimmoir.lunera.core.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.work.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.grimmoir.lunera.BuildConfig
import org.grimmoir.lunera.core.UpdateNotificationHelper
import org.grimmoir.lunera.core.updater.LuneraUpdateStatus.Available
import org.grimmoir.lunera.ui.component.shapes.ContinuousRoundedRectangle
import org.grimmoir.lunera.ui.ios.foundation.IosTheme

object UpdateReminders {
    const val OPEN = "org.grimmoir.lunera.OPEN_UPDATE"
    private const val PERIODIC = "release-check"
    private const val RETRY = "release-after-later"
    private const val UPGRADE = "release-after-upgrade"
    private val lastScheduled = MutableStateFlow(0L)
    fun lastBackgroundCheck(c: Context): kotlinx.coroutines.flow.StateFlow<Long> {
        if (lastScheduled.value == 0L) lastScheduled.value = prefs(c).getLong("lastBackground", 0L)
        return lastScheduled
    }

    fun afterUpgrade(c: Context) {
        if (!getAutoUpdateCheckSetting(c)) return
        clear(c)
        WorkManager.getInstance(c).enqueueUniqueWork(UPGRADE, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ReleaseWorker>().setConstraints(online)
                .addTag(ReminderPolicy.BACKGROUND)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES).build())
    }

    private const val START = "release-foreground"
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    val prompt = MutableStateFlow<Available?>(null)
    private fun prefs(c: Context) = c.getSharedPreferences("lunera_update_checks", 0)

    fun configure(c: Context) {
        val wm = WorkManager.getInstance(c)
        if (!getAutoUpdateCheckSetting(c)) {
            listOf(PERIODIC, RETRY, START, UPGRADE).forEach { wm.cancelUniqueWork(it) }
            clear(c)
            return
        }
        // Migrate existing jobs once. KEEP preserves their schedule across process starts.
        val policy = if (prefs(c).getInt("scheduleRevision", 0) == 2)
            ExistingPeriodicWorkPolicy.KEEP else ExistingPeriodicWorkPolicy.UPDATE
        wm.enqueueUniquePeriodicWork(PERIODIC, policy,
            PeriodicWorkRequestBuilder<ReleaseWorker>(ReminderPolicy.CHECK_MINUTES, TimeUnit.MINUTES)
                .setConstraints(online).addTag(ReminderPolicy.BACKGROUND)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES).build())
        if (policy == ExistingPeriodicWorkPolicy.UPDATE) {
            prefs(c).edit().putInt("scheduleRevision", 2).apply()
        }
        val remaining = prefs(c).getLong("until", 0) - System.currentTimeMillis()
        if (remaining > 0) scheduleLater(c, remaining, ExistingWorkPolicy.KEEP)
    }

    fun foreground(c: Context, force: Boolean = false) {
        if (!getAutoUpdateCheckSetting(c)) return
        val age = System.currentTimeMillis() - prefs(c).getLong("lastSuccess", 0)
        val p = prefs(c)
        val snoozed = p.getLong("until", 0) > System.currentTimeMillis()
        if (!force && age in 0L until TimeUnit.MINUTES.toMillis(ReminderPolicy.CHECK_MINUTES) &&
            (!getUpdateAvailableState(c) || prompt.value != null || snoozed)) return
        WorkManager.getInstance(c).enqueueUniqueWork(START, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<ReleaseWorker>().setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .apply { if (!force) addTag("skip-if-fresh") }.build())
    }

    private fun scheduleLater(c: Context, delay: Long, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        WorkManager.getInstance(c).enqueueUniqueWork(RETRY, policy,
            OneTimeWorkRequestBuilder<ReleaseWorker>().setConstraints(online)
                .addTag(ReminderPolicy.BACKGROUND)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS).build())
    }

    fun clear(c: Context) {
        prompt.value = null
        UpdateNotificationHelper.cancelUpdateNotification(c)
    }

    fun resetChannel(c: Context) {
        clear(c)
        saveLastNotifiedUpdateTag("")
        saveUpdateAvailableState(c, false)
        prefs(c).edit().remove("shown").remove("lastSuccess").apply()
        foreground(c, true)
    }

    fun later(c: Context, tag: String) {
        val until = System.currentTimeMillis() + ReminderPolicy.DAY
        prefs(c).edit().putString("snoozed", tag).putLong("until", until).remove("shown").apply()
        saveLastNotifiedUpdateTag("")
        clear(c)
        if (getAutoUpdateCheckSetting(c)) scheduleLater(c, ReminderPolicy.DAY)
    }

    fun review(c: Context, tag: String) {
        val p = prefs(c)
        if (p.getString("snoozed", null) == tag && System.currentTimeMillis() < p.getLong("until", 0)) {
            clear(c)
            return
        }
        prefs(c).edit().putString("shown", tag).apply()
        saveLastNotifiedUpdateTag(tag)
        clear(c)
    }

    fun accept(c: Context, release: Available?, scheduled: Boolean) {
        if (!getAutoUpdateCheckSetting(c)) return
        val p = prefs(c)
        val now = System.currentTimeMillis()
        p.edit().putLong("lastSuccess", now).apply()
        if (scheduled) {
            p.edit().putLong("lastBackground", now).apply()
            lastScheduled.value = now
        }
        saveUpdateAvailableState(c, release != null, release?.version.orEmpty(), release?.preview == true, release?.code ?: 0)
        if (release == null || !ReminderPolicy.eligible(release.key, release.preview,
                getBetaUpdatesSetting(c), p.getString("snoozed", null), p.getLong("until", 0), now)) {
            clear(c)
            return
        }
        if (p.getString("shown", null) != release.key) prompt.value = release
        if (getUpdateNotificationsSetting(c) && getLastNotifiedUpdateTag() != release.key &&
            UpdateNotificationHelper.showUpdateNotification(c, release.version, release.preview, release.code)) {
            saveLastNotifiedUpdateTag(release.key)
        }
    }
}

class SnoozeUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        UpdateReminders.later(context, intent.getStringExtra("version") ?: return)
    }
}

class ReleaseWorker(c: Context, params: WorkerParameters) : CoroutineWorker(c, params) {
    companion object { private val lock = Mutex() }
    override suspend fun doWork(): Result = lock.withLock {
        val c = applicationContext
        if (!getAutoUpdateCheckSetting(c)) return@withLock Result.success()
        val last = c.getSharedPreferences("lunera_update_checks", 0)
        val now = System.currentTimeMillis()
        if (tags.contains("skip-if-fresh") && now - last.getLong("lastSuccess", 0) in 0L..60_000L &&
            (!getUpdateAvailableState(c) || UpdateReminders.prompt.value != null)) return@withLock Result.success()
        val channel = getBetaUpdatesSetting(c)
        var success = false
        checkForUpdate(c, { tag, available, changes, size, date, description, image, url, preview, code ->
            if (getBetaUpdatesSetting(c) == channel && !isStopped) {
                UpdateReminders.accept(c, if (available) Available(tag, changes, size, date, description, image, preview, url, code) else null,
                    ReminderPolicy.BACKGROUND in tags)
                success = true
            }
        }, {})
        when {
            success -> Result.success()
            runAttemptCount < ReminderPolicy.RETRIES -> Result.retry()
            // A periodic request must stay scheduled even after its retry budget is spent.
            else -> Result.failure()
        }
    }
}

@Composable
fun UpdatePrompt(nav: NavHostController, route: String?, introVisible: Boolean) {
    val c = LocalContext.current
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        UpdateReminders.foreground(c)
        onPauseOrDispose {}
    }
    // Dialogs have their own window above the intro. Wait for a resumed library frame.
    if (introVisible || route == null) return
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    if (state != androidx.lifecycle.Lifecycle.State.RESUMED) return
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        kotlinx.coroutines.delay(500)
        ready = true
    }
    if (!ready) return
    val showingNotes = org.grimmoir.lunera.core.changelog.InstalledNotesDialog(route) {
        if (route == "update" || route == "settings/update") {
            nav.navigate("songs") {
                popUpTo(nav.graph.startDestinationId)
                launchSingleTop = true
            }
        }
    }
    if (showingNotes) return
    val pending by UpdateReminders.prompt.collectAsStateWithLifecycle()
    val release = pending ?: return
    if (route == "update") return
    val later = { UpdateReminders.later(c, release.key) }
    UpdateDialogFrame(
        onDismiss = later,
        title = { androidx.compose.material3.Text("Lunera " + release.label) },
        text = {
            androidx.compose.material3.Text(buildString {
                append(ReminderPolicy.label(release.preview) + " · " + release.size + " MB")
                release.changelog.forEach { section ->
                    append("\n\n" + section.title)
                    section.items.forEach { append("\n• " + it) }
                }
            }, modifier = Modifier.verticalScroll(rememberScrollState()))
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = later) {
            androidx.compose.material3.Text("Later")
        } },
        confirmButton = { androidx.compose.material3.Button(onClick = {
            UpdateReminders.review(c, release.key)
            InstallRequest.version.value = release.version
            nav.navigate("update") { launchSingleTop = true }
        }) { androidx.compose.material3.Text("Update") } }
    )
}

/** Both the offer and the installed summary use the same inset surface. */
@Composable
internal fun UpdateDialogFrame(
    onDismiss: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
) {
    val outline = ContinuousRoundedRectangle(28.dp)
    val palette = IosTheme.colors
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .shadow(12.dp, outline, clip = false)
            .border(1.dp, palette.label.copy(alpha = .08f), outline),
        shape = outline,
        containerColor = palette.secondarySystemGroupedBackground.copy(alpha = 1f),
        titleContentColor = palette.label,
        textContentColor = palette.secondaryLabel,
        title = title,
        text = text,
        dismissButton = dismissButton,
        confirmButton = confirmButton,
    )
}
