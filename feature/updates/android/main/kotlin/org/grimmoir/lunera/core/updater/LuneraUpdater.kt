/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package org.grimmoir.lunera.core.updater
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.ui.graphics.Color
import org.grimmoir.lunera.ui.ios.compat.CircularProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue


import org.grimmoir.lunera.ui.component.sf
import org.grimmoir.lunera.ui.component.SymbolIcon
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tencent.mmkv.MMKV
import timber.log.Timber
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import org.grimmoir.lunera.ui.ios.compat.Icon
import org.grimmoir.lunera.ui.ios.compat.AppTheme
import org.grimmoir.lunera.ui.ios.compat.Scaffold
import org.grimmoir.lunera.ui.ios.compat.Surface
import org.grimmoir.lunera.ui.ios.compat.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import org.grimmoir.lunera.BuildConfig
import org.grimmoir.lunera.R
import coil3.compose.AsyncImage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import org.grimmoir.lunera.core.updater.downloadmanager.UpdateDownloadWorker
import org.grimmoir.lunera.core.updater.downloadmanager.DownloadNotificationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.regex.Pattern
import org.grimmoir.lunera.ui.component.ChangelogItem
import org.grimmoir.lunera.ui.component.leadingItemShape
import org.grimmoir.lunera.ui.component.middleItemShape
import org.grimmoir.lunera.ui.component.endItemShape
import org.grimmoir.lunera.ui.component.detachedItemShape
import org.grimmoir.lunera.ui.component.AnimatedActionButton
import org.grimmoir.lunera.ui.component.ExpressiveIconButton
import org.grimmoir.lunera.ui.component.ErrorSnackbar
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import org.grimmoir.lunera.ui.ios.compat.LargeTopAppBar
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.text.style.TextDecoration

data class ChangelogSection(val title: String, val items: List<String>)

sealed class LuneraUpdateStatus {
    object Idle : LuneraUpdateStatus()
    object Checking : LuneraUpdateStatus()
    data class Available(
        val version: String,
        val changelog: List<ChangelogSection>,
        val size: String,
        val releaseDate: String,
        val description: String?,
        val imageUrl: String?,
        val preview: Boolean,
        val apkUrl: String?,
        val code: Int = 0,
    ) : LuneraUpdateStatus() {
        val key get() = ReminderPolicy.key(version, code)
        val label get() = ReminderPolicy.labelWithBuild(version, code)
    }

    data class NoUpdate(val version: String) : LuneraUpdateStatus()
    data class Error(val message: String) : LuneraUpdateStatus()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateScreen(navController: NavHostController) {
    if (AUTOMATIC_UPDATE_ALERTS_PAUSED) {
        org.grimmoir.lunera.ui.screens.settings.UpdateSettings(navController, TopAppBarDefaults.pinnedScrollBehavior())
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeOffer = remember { UpdateTransfer.request.value?.offer }
    var status by remember { mutableStateOf<LuneraUpdateStatus>(activeOffer ?: LuneraUpdateStatus.Checking) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var isDownloadComplete by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val currentVersion = BuildConfig.VERSION_NAME


    LaunchedEffect(Unit) {
        DownloadNotificationManager.initialize(context)
    }

    val release = status as? LuneraUpdateStatus.Available
    val requested by InstallRequest.version.collectAsStateWithLifecycle()
    val transfer by UpdateTransfer.request.collectAsStateWithLifecycle()
    val installing by UpdateTransfer.installing.collectAsStateWithLifecycle()
    var observed by remember(release?.key) { mutableStateOf(false) }
    val starting by UpdateTransfer.starting.collectAsStateWithLifecycle()

    // Reuse a verified download on retry. A historical success cannot start an install.
    LaunchedEffect(release?.key, transfer) {
        val offer = release ?: return@LaunchedEffect
        val version = offer.version
        isDownloadComplete = false
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow("update_download").collect { jobs ->
            val matching = jobs.filter { "offer:${offer.key}" in it.tags }
            val work = matching.firstOrNull { !it.state.isFinished }
                ?: matching.firstOrNull { it.id.toString() == transfer?.id }
                ?: matching.firstOrNull { it.hasReadyFile(version) }
            observed = true
            if (work == null) {
                isDownloading = false
                downloadProgress = 0f
                isDownloadComplete = false
                return@collect
            }
            isDownloading = !work.state.isFinished
            downloadProgress = work.progress.getFloat("progress", 0f)
            isDownloadComplete = work.hasReadyFile(version)
        }
    }

    fun begin(update: LuneraUpdateStatus.Available) {
        if (!observed || isDownloading || installing || UpdateTransfer.request.value != null) return
        if (!UpdateTransfer.starting.compareAndSet(false, true)) return
        // The tap belongs to the transfer, independent of the screen's lifetime.
        val app = context.applicationContext
        UpdateTransfer.scope.launch {
            try {
                val id = withContext(Dispatchers.IO) { startUpdateDownload(app, update) }
                if (id != null) UpdateTransfer.request.value = UserInstall(update, id)
                else SessionInstaller.error.value = "Another update is downloading."
            } catch (_: Exception) {
                SessionInstaller.error.value = "Couldn’t start the update. Try again."
            } finally {
                UpdateTransfer.starting.value = false
            }
        }
    }

    fun triggerUpdateCheck() {
        status = LuneraUpdateStatus.Checking
        scope.launch {
            checkForUpdate(
                context = context,
                onSuccess = { tag, isAvailable, changelog, size, date, description, imageUrl, apkUrl, preview, code ->
                    saveLastCheckedTime(context, LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a")))
                    saveUpdateAvailableState(context, isAvailable, tag, preview, code)
                    if (isAvailable) UpdateReminders.review(context, ReminderPolicy.key(tag, code)) else UpdateReminders.clear(context)
                    status = if (isAvailable) {
                        LuneraUpdateStatus.Available(
                            version = tag,
                            preview = preview,
                            changelog = changelog,
                            size = size,
                            releaseDate = date,
                            description = description,
                            imageUrl = imageUrl,
                            apkUrl = apkUrl, code = code
                        )
                    } else {
                        LuneraUpdateStatus.NoUpdate(tag)
                    }
                },
                onError = {
                    status = LuneraUpdateStatus.Error(context.getString(R.string.cant_check_updates))
                }
            )
        }
    }

    LaunchedEffect(Unit) { if (activeOffer == null) triggerUpdateCheck() }

    // Transfer a tap to this navigation entry immediately, even during a slow check.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(requested) {
        val tag = requested ?: return@LaunchedEffect
        if (InstallRequest.version.compareAndSet(tag, null)) pending = tag
    }
    LaunchedEffect(pending, status, observed) {
        if (release != null && !observed) return@LaunchedEffect
        if (status is LuneraUpdateStatus.Checking) return@LaunchedEffect
        val tag = pending ?: return@LaunchedEffect
        pending = null
        if (release != null && release.version == tag) begin(release)
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    val titleText = if (status is LuneraUpdateStatus.Available) {
                        buildAnnotatedString {
                            append(stringResource(R.string.new_update) + " ")
                            withStyle(
                                SpanStyle(
                                    color = AppTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            ) {
                                append((status as LuneraUpdateStatus.Available).label)
                            }
                        }
                    } else {
                        AnnotatedString(stringResource(R.string.settings_check_updates_title))
                    }
                    Text(text = titleText, maxLines = 1)
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp)) {
                        ExpressiveIconButton(
                            onClick = { navController.navigateUp() },
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = stringResource(R.string.cancel),
                            containerColor = AppTheme.colorScheme.surfaceContainerHigh,
                            contentColor = AppTheme.colorScheme.onSurface
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = AppTheme.colorScheme.background,
                    scrolledContainerColor = AppTheme.colorScheme.background,
                    titleContentColor = AppTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            Surface(
                color = AppTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WindowInsets.navigationBars.asPaddingValues())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (val currentStatus = status) {
                        is LuneraUpdateStatus.Idle, is LuneraUpdateStatus.Checking, is LuneraUpdateStatus.NoUpdate, is LuneraUpdateStatus.Error -> {
                            AnimatedActionButton(
                                text = stringResource(R.string.check_for_update),
                                onClick = { triggerUpdateCheck() },
                                enabled = currentStatus !is LuneraUpdateStatus.Checking && !isDownloading,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        is LuneraUpdateStatus.Available -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AnimatedActionButton(
                                    text = "Later",
                                    onClick = {
                                        UpdateReminders.later(context, currentStatus.key)
                                        navController.navigateUp()
                                    },
                                    modifier = Modifier.weight(1f),
                                    isOutlined = true,
                                    enabled = !isDownloading
                                )
                                AnimatedActionButton(
                                    text = if (starting || !observed || installing) "Preparing…" else if (isDownloading) "Cancel · ${(downloadProgress * 100).toInt()}%" else if (isDownloadComplete) "Install" else "Update",
                                    onClick = {
                                        if (isDownloading) {
                                            UpdateTransfer.request.value = null
                                            WorkManager.getInstance(context).cancelUniqueWork("update_download")
                                            isDownloading = false
                                            downloadProgress = 0f
                                        } else {
                                            begin(currentStatus)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = observed && !starting && !installing && (isDownloading || transfer == null)
                                )
                            }
                        }
                    }
                }
            }
        },
        snackbarHost = { ErrorSnackbar(hostState = snackbarHostState) },
        containerColor = AppTheme.colorScheme.background,
        modifier = Modifier
            .statusBarsPadding()
            .widthIn(max = 700.dp)
            .fillMaxSize()

    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Give long descriptions a real scroll viewport between the two fixed bars.
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (release == null) Arrangement.Center else Arrangement.Top
            ) {
                when (val currentStatus = status) {
                    is LuneraUpdateStatus.Checking -> {
                        org.grimmoir.lunera.ui.component.ShimmerBox(
                            modifier = Modifier
                                .size(width = 160.dp, height = 64.dp),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                        )
                    }

                    is LuneraUpdateStatus.NoUpdate -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.deployed_app_update),
                                contentDescription = null,
                                modifier = Modifier.size(120.dp),
                                tint = AppTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = stringResource(R.string.on_latest_version),
                                style = AppTheme.typography.titleLarge,
                                color = AppTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.current_version_v, currentStatus.version),
                                style = AppTheme.typography.bodyMedium,
                                color = AppTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is LuneraUpdateStatus.Error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SymbolIcon(symbol = sf("exclamationmark.circle"), contentDescription = null, size = 120.dp, tint = AppTheme.colorScheme.error)
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = currentStatus.message,
                                style = AppTheme.typography.titleLarge,
                                color = AppTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    is LuneraUpdateStatus.Available -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (currentStatus.preview) "Pre-release" else "Latest stable release",
                                fontWeight = FontWeight.Bold, color = AppTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.release_date_v, currentStatus.releaseDate),
                                style = AppTheme.typography.bodyMedium,
                                color = AppTheme.colorScheme.onSurfaceVariant
                            )
                            if (currentStatus.size.isNotBlank()) {
                                Text(
                                    text = currentStatus.size + " MB",
                                    style = AppTheme.typography.bodyMedium,
                                    color = AppTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            if (!currentStatus.imageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = currentStatus.imageUrl,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .clip(RoundedCornerShape(24.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                            }
                            if (!currentStatus.description.isNullOrBlank()) {
                                val urls = currentStatus.description.extractUrls()
                                val annotatedText = buildAnnotatedString {
                                    append(currentStatus.description.trim())
                                    urls.forEach { (range, url) ->
                                        addStringAnnotation("URL", url, range.first, range.last + 1)
                                        addStyle(
                                            SpanStyle(
                                                color = AppTheme.colorScheme.primary,
                                                textDecoration = TextDecoration.Underline
                                            ),
                                            range.first,
                                            range.last + 1
                                        )
                                    }
                                }

                                ClickableText(
                                    text = annotatedText,
                                    onClick = { offset ->
                                        annotatedText.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                                            ContextCompat.startActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse(it.item)), null)
                                        }
                                    },
                                    style = AppTheme.typography.bodyMedium.copy(
                                        color = AppTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 20.sp
                                    ),
                                    modifier = Modifier.padding(bottom = 24.dp)
                                )
                            }
                            if (isDownloading) {
                                if (downloadProgress > 0f) {
                                    androidx.compose.material3.LinearProgressIndicator(
                                        progress = downloadProgress,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)),
                                        color = AppTheme.colorScheme.primary,
                                        trackColor = AppTheme.colorScheme.surfaceContainerHigh
                                    )
                                } else {
                                    androidx.compose.material3.LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)),
                                        color = AppTheme.colorScheme.primary,
                                        trackColor = AppTheme.colorScheme.surfaceContainerHigh
                                    )
                                }
                                Spacer(modifier = Modifier.height(24.dp))
                            }
                            currentStatus.changelog.forEach { section ->
                                if (section.title.isNotBlank()) {
                                    Text(
                                        text = section.title,
                                        style = AppTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp)
                                    )
                                }
                                section.items.forEachIndexed { index, item ->
                                    val shape = when {
                                        section.items.size == 1 -> org.grimmoir.lunera.ui.component.detachedItemShape()
                                        index == 0 -> org.grimmoir.lunera.ui.component.leadingItemShape()
                                        index == section.items.size - 1 -> org.grimmoir.lunera.ui.component.endItemShape()
                                        else -> org.grimmoir.lunera.ui.component.middleItemShape()
                                    }
                                    org.grimmoir.lunera.ui.component.ChangelogItem(
                                        text = item,
                                        shape = shape,
                                        modifier = Modifier.padding(vertical = 1.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        }
                    }
                    else -> {}
                }
            }
        }
    }
}

private fun WorkInfo.hasReadyFile(version: String): Boolean =
    state == WorkInfo.State.SUCCEEDED && outputData.getString("version") == version &&
        outputData.getString("installed") == BuildConfig.VERSION_NAME &&
        outputData.getString("file_path")?.let { File(it).isFile } == true

// Called on IO only. Resolve the actual work ID even when KEEP rejects a duplicate.
private fun startUpdateDownload(context: Context, release: LuneraUpdateStatus.Available): String? {
    val manager = WorkManager.getInstance(context)
    val offer = "offer:${release.key}"
    fun existing(): String? {
        val jobs = manager.getWorkInfosForUniqueWork("update_download").get()
        val job = jobs.firstOrNull { !it.state.isFinished }
            ?: jobs.firstOrNull { offer in it.tags && it.hasReadyFile(release.version) }
        return job?.takeIf { offer in it.tags }?.id?.toString()
    }
    existing()?.let { return it }
    val request = OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
        .setInputData(workDataOf("apk_url" to requireNotNull(release.apkUrl), "version" to release.version, "file_size" to release.size, "target_code" to release.code))
        .addTag("update_download")
        .addTag("release:${release.version}")
        .addTag("offer:${release.key}")
        .build()
    manager.enqueueUniqueWork("update_download", ExistingWorkPolicy.KEEP, request).result.get()
    return manager.getWorkInfoById(request.id).get()?.id?.toString() ?: existing()
}

const val PREFS_NAME = "settings"
const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
const val KEY_LAST_CHECKED_TIME = "last_checked_time"
const val KEY_BETA_UPDATES = "beta_updates"
const val KEY_UPDATE_AVAILABLE = "update_available"
const val AUTOMATIC_UPDATE_ALERTS_PAUSED = false

const val KEY_LAST_NOTIFIED_TAG = "last_notified_update_tag"

fun getLastNotifiedUpdateTag(): String = updatePrefs().decodeString(KEY_LAST_NOTIFIED_TAG, "") ?: ""

fun saveLastNotifiedUpdateTag(tag: String) {
    updatePrefs().encode(KEY_LAST_NOTIFIED_TAG, tag)
}

private fun updatePrefs(): MMKV = MMKV.mmkvWithID(PREFS_NAME)

data class ReleaseNotice(val version: String, val preview: Boolean, val code: Int = 0)

private val noticeState by lazy {
    val prefs = updatePrefs()
    val tag = prefs.decodeString("release_tag", "").orEmpty()
    val preview = prefs.decodeBool("release_preview", false)
    androidx.compose.runtime.mutableStateOf(
        if (prefs.decodeBool(KEY_UPDATE_AVAILABLE, false) && ReminderPolicy.newer(tag, prefs.decodeInt("release_code", 0), BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE) &&
            (!preview || prefs.decodeBool(KEY_BETA_UPDATES, false))) ReleaseNotice(tag, preview, prefs.decodeInt("release_code", 0)) else null
    )
}

fun currentReleaseNotice(): ReleaseNotice? = noticeState.value

fun getUpdateAvailableState(context: Context): Boolean =
    !AUTOMATIC_UPDATE_ALERTS_PAUSED && currentReleaseNotice() != null

fun saveUpdateAvailableState(context: Context, available: Boolean, tag: String = "", preview: Boolean = false, code: Int = 0) {
    val prefs = updatePrefs()
    prefs.encode("release_tag", if (available) tag else "")
    prefs.encode("release_preview", preview)
    prefs.encode("release_code", if (available) code else 0)
    prefs.encode(KEY_UPDATE_AVAILABLE, available)
    noticeState.value = if (available && tag.isNotBlank()) ReleaseNotice(tag, preview, code) else null
}

fun getAutoUpdateCheckSetting(context: Context): Boolean =
    !AUTOMATIC_UPDATE_ALERTS_PAUSED && updatePrefs().decodeBool(KEY_AUTO_UPDATE_CHECK, true)

fun saveAutoUpdateCheckSetting(context: Context, enabled: Boolean) {
    updatePrefs().encode(KEY_AUTO_UPDATE_CHECK, enabled)
    UpdateReminders.configure(context)
    if (enabled) UpdateReminders.foreground(context, true)
}

const val KEY_UPDATE_NOTIFICATIONS = "update_notifications"

fun getUpdateNotificationsSetting(context: Context): Boolean =
    !AUTOMATIC_UPDATE_ALERTS_PAUSED && updatePrefs().decodeBool(KEY_UPDATE_NOTIFICATIONS, true)

fun saveUpdateNotificationsSetting(context: Context, enabled: Boolean) {
    updatePrefs().encode(KEY_UPDATE_NOTIFICATIONS, enabled)
    if (enabled) {
        saveLastNotifiedUpdateTag("")
        UpdateReminders.foreground(context, true)
    } else org.grimmoir.lunera.core.UpdateNotificationHelper.cancelUpdateNotification(context)
}

fun saveLastCheckedTime(context: Context, timestamp: String) {
    updatePrefs().encode(KEY_LAST_CHECKED_TIME, timestamp)
}

fun getLastCheckedTime(context: Context): String =
    updatePrefs().decodeString(KEY_LAST_CHECKED_TIME, "") ?: ""

fun getBetaUpdatesSetting(context: Context): Boolean =
    updatePrefs().decodeBool(KEY_BETA_UPDATES, false)

fun saveBetaUpdatesSetting(context: Context, enabled: Boolean) {
    updatePrefs().encode(KEY_BETA_UPDATES, enabled)
    UpdateReminders.resetChannel(context)
}

private fun formatGitHubDate(githubDate: String): String = try {
    val githubFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
    val displayFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a")
    val dateTime = LocalDateTime.parse(githubDate, githubFormatter).atZone(java.time.ZoneOffset.UTC).withZoneSameInstant(java.time.ZoneId.systemDefault())
    dateTime.format(displayFormatter)
} catch (e: Exception) {
    githubDate
}

// Avoid downloading an identical feed at each background check. A cached
// response is used only when GitHub confirms it still matches the entity tag.
internal fun fetchReleaseFeed(context: Context): JSONArray {
    val cache = context.getSharedPreferences("release_http_cache", Context.MODE_PRIVATE)
    val snapshot = cache.all
    val tag = snapshot["etag"] as? String
    val body = snapshot["body"] as? String
    val url = URL("https://api.github.com/repos/${BuildConfig.RELEASE_REPOSITORY}/releases")
    val connection = url.openConnection() as java.net.HttpURLConnection
    try {
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.useCaches = false
        if (tag != null && body != null) connection.setRequestProperty("If-None-Match", tag)
        if (connection.responseCode == 304 && body != null) return JSONArray(body)
        val json = connection.inputStream.bufferedReader().use { it.readText() }
        val feed = JSONArray(json)
        val next = connection.getHeaderField("ETag")
        if (next != null && json.length < 512000) {
            cache.edit().putString("etag", next).putString("body", json).apply()
        }
        return feed
    } finally {
        connection.disconnect()
    }
}

// Finds the newest release eligible for the user's update preference.
suspend fun checkForUpdate(
    context: Context,
    onSuccess: (tag: String, isAvailable: Boolean, changelog: List<ChangelogSection>, size: String, date: String, description: String?, imageUrl: String?, apkUrl: String?, preview: Boolean, code: Int) -> Unit,
    onError: () -> Unit,
) {
    withContext(Dispatchers.IO) {
        try {
            val releases = fetchReleaseFeed(context)
            check(releases.length() > 0) { "Empty release feed" }
            InstalledChannel.refresh(context, releases)

            val currentVersion = BuildConfig.VERSION_NAME
            val betaEnabled = getBetaUpdatesSetting(context)

            var bestStableRelease: JSONObject? = null
            var bestOverallRelease: JSONObject? = null

            for (i in 0 until releases.length()) {
                val release = releases.getJSONObject(i)
                if (release.optBoolean("draft")) continue
                val tagName = release.getString("tag_name").removePrefix("Create-")
                // Pre-releases (nightly) only reach users who opted into beta updates.
                val isBeta = tagName.startsWith("b") || release.optBoolean("prerelease", false)

                if (!isBeta) {
                    if (bestStableRelease == null || isNewerVersion(tagName, bestStableRelease.getString("tag_name"))) {
                        bestStableRelease = release
                    }
                }

                if (bestOverallRelease == null || isNewerVersion(tagName, bestOverallRelease.getString("tag_name"))) {
                    bestOverallRelease = release
                }
            }

            val targetRelease = if (betaEnabled) bestOverallRelease else bestStableRelease

            if (targetRelease != null) {
                val targetTagName = targetRelease.getString("tag_name")
                val code = ReminderPolicy.buildNumber(targetRelease.optString("name"), targetRelease.optString("body"))
                if (ReminderPolicy.newer(targetTagName, code, currentVersion, BuildConfig.VERSION_CODE)) {
                    val tagWithPrefix = targetRelease.getString("tag_name")
                    val displayTag = tagWithPrefix

                    // Load the structured changelog asset when available.
                    val changelogList = mutableListOf<ChangelogSection>()
                    var description: String? = targetRelease.optString("body").take(6000)
                    var imageUrl: String? = null
                    try {
                        val changelogUrl =
                            URL("https://github.com/${BuildConfig.RELEASE_REPOSITORY}/releases/download/$tagWithPrefix/changelog.json")
                        val changelogJson = changelogUrl.openConnection().apply { connectTimeout = 8000; readTimeout = 8000 }.getInputStream().bufferedReader().use { it.readText() }
                        val changelogData = JSONObject(changelogJson)

                        description = changelogData.optString("description").takeIf { it.isNotEmpty() }
                        imageUrl = changelogData.optString("image").takeIf { it.isNotEmpty() }

                        val changelogArray = changelogData.getJSONArray("changelog")
                        for (j in 0 until changelogArray.length()) {
                            val sectionObj = changelogArray.getJSONObject(j)
                            val title = sectionObj.getString("title")
                            val itemsArray = sectionObj.getJSONArray("items")
                            val itemsList = mutableListOf<String>()
                            for (k in 0 until itemsArray.length()) {
                                itemsList.add(itemsArray.getString(k))
                            }
                            changelogList.add(ChangelogSection(title, itemsList))
                        }
                    } catch (e: Exception) {
                        // Fall back to the release body when the changelog asset is missing or invalid.
                        val body = targetRelease.optString("body", context.getString(R.string.no_changelog_available))
                        val fallbackItems = body.split("\n").filter { it.isNotBlank() }
                        changelogList.add(ChangelogSection(context.getString(R.string.changelog), fallbackItems))
                    }

                    val publishedAt = targetRelease.getString("published_at")
                    val formattedReleaseDate = formatGitHubDate(publishedAt)
                    val assets = targetRelease.getJSONArray("assets")

                    var downloadSize = ""
                    var apkDownloadUrl = ""
                    for (j in 0 until assets.length()) {
                        val asset = assets.getJSONObject(j)
                        val assetName = asset.getString("name")
                        if (asset.optString("state", "uploaded") == "uploaded" && asset.optLong("size") > 0 && assetName.endsWith(".apk") && assetName.contains("arm32") == (BuildConfig.ARCHITECTURE == "arm32")) {
                            val apkSizeInBytes = asset.getLong("size")
                            apkDownloadUrl = asset.getString("browser_download_url")
                            val patchSize = org.grimmoir.lunera.core.updater.downloadmanager.rememberPatch(context, assets, j, tagWithPrefix)
                            downloadSize = if (patchSize != null) {
                                "Patch · " + String.format("%.1f", patchSize / 1_000_000.0)
                            } else {
                                "Full APK · " + String.format("%.1f", apkSizeInBytes / 1_000_000.0)
                            }
                            break
                        }
                    }

                    if (apkDownloadUrl.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            onSuccess(displayTag, true, changelogList, downloadSize, formattedReleaseDate, description, imageUrl, apkDownloadUrl, targetRelease.optBoolean("prerelease") || targetTagName.startsWith("b"), code)
                        }
                        return@withContext
                    }
                    error("Release APK is not ready")
                }
            }

            withContext(Dispatchers.Main) {
                onSuccess(currentVersion, false, emptyList(), "", "", null, null, null, false, 0)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag("UpdateCheck").e(e, "Error checking for updates: ${e.message}")
            withContext(Dispatchers.Main) { onError() }
        }
    }
}
fun String.extractUrls(): List<Pair<IntRange, String>> {
    val urlPattern = Pattern.compile(
        "(?:^|[\\s])((https?://|www\\.|pic\\.)[\\w-]+(\\.[\\w-]+)+([/?].*)?)"
    )
    val matcher = urlPattern.matcher(this)
    val urlList = mutableListOf<Pair<IntRange, String>>()

    while (matcher.find()) {
        val url = matcher.group(1)?.trim() ?: continue
        val range = IntRange(matcher.start(1), matcher.end(1) - 1)
        val fullUrl = if (url.startsWith("http")) url else "https://$url"
        urlList.add(range to fullUrl)
    }

    return urlList
}

// This token exists only after an explicit tap. Historical jobs and public intents cannot arm it.
private data class UserInstall(val offer: LuneraUpdateStatus.Available, val id: String) {
    val tag get() = offer.version
}
private object UpdateTransfer {
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)
    val starting = kotlinx.coroutines.flow.MutableStateFlow(false)
    val request = kotlinx.coroutines.flow.MutableStateFlow<UserInstall?>(null)
    val installing = kotlinx.coroutines.flow.MutableStateFlow(false)
}

/** Owned by the activity, so navigating away from the offer cannot cancel the handoff. */
@Composable
internal fun UpdateInstallHost() {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val request by UpdateTransfer.request.collectAsStateWithLifecycle()
    val confirmation by SessionInstaller.confirmation.collectAsStateWithLifecycle()
    val error by SessionInstaller.error.collectAsStateWithLifecycle()
    var waiting by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        waiting = false
        if (!context.packageManager.canRequestPackageInstalls()) {
            UpdateTransfer.request.value = null
            SessionInstaller.error.value = "Allow installs from Lunera to continue. The download is saved."
        }
    }
    LaunchedEffect(error, lifecycle) {
        val message = error ?: return@LaunchedEffect
        if (lifecycle == Lifecycle.State.RESUMED && SessionInstaller.error.compareAndSet(message, null)) {
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(confirmation, lifecycle) {
        val prompt = confirmation ?: return@LaunchedEffect
        if (lifecycle == Lifecycle.State.RESUMED && SessionInstaller.confirmation.compareAndSet(prompt, null)) {
            runCatching { context.startActivity(prompt) }.onFailure {
                SessionInstaller.error.value = "Couldn’t open Android’s installer. Retry installation."
            }
        }
    }
    LaunchedEffect(request, lifecycle, waiting) {
        val tap = request ?: return@LaunchedEffect
        if (lifecycle != Lifecycle.State.RESUMED || waiting) return@LaunchedEffect
        try {
            val job = WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow("update_download")
                .first { jobs -> jobs.any { it.id.toString() == tap.id && it.state.isFinished } }
                .first { it.id.toString() == tap.id }
            if (job.state != WorkInfo.State.SUCCEEDED) {
                if (UpdateTransfer.request.compareAndSet(tap, null) && job.state != WorkInfo.State.CANCELLED) {
                    SessionInstaller.error.value = context.getString(R.string.download_failed)
                }
                return@LaunchedEffect
            }
            val data = job.outputData
            check(InstallPolicy.canOpen(tap.tag, data.getString("version"), tap.id, job.id.toString(),
                lifecycle == Lifecycle.State.RESUMED, waiting))
            check(data.getString("installed") == BuildConfig.VERSION_NAME)
            val file = File(requireNotNull(data.getString("file_path")))
            check(withContext(Dispatchers.IO) {
                org.grimmoir.lunera.core.updater.downloadmanager.validUpdate(context, file, tap.tag)
            })
            if (UpdateTransfer.request.value != tap || lifecycle != Lifecycle.State.RESUMED) return@LaunchedEffect
            if (!context.packageManager.canRequestPackageInstalls()) {
                waiting = true
                permission.launch(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")))
                return@LaunchedEffect
            }
            // Once claimed, finish writing the verified APK even during activity recreation.
            if (!UpdateTransfer.request.compareAndSet(tap, null)) return@LaunchedEffect
            UpdateTransfer.installing.value = true
            try {
                withContext(NonCancellable + Dispatchers.IO) {
                    SessionInstaller.install(context.applicationContext, file)
                    DownloadNotificationManager.initialize(context.applicationContext)
                    DownloadNotificationManager.cancelNotification()
                }
            } finally {
                UpdateTransfer.installing.value = false
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            waiting = false
            UpdateTransfer.request.compareAndSet(tap, null)
            SessionInstaller.error.value = "Couldn’t prepare the update. Retry in Software Update."
        }
    }
}
