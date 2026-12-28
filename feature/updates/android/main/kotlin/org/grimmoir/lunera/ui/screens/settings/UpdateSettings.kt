package org.grimmoir.lunera.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import org.grimmoir.lunera.BuildConfig
import org.grimmoir.lunera.R
import androidx.compose.ui.res.painterResource
import org.grimmoir.lunera.core.updater.*
import org.grimmoir.lunera.ui.component.*
import org.grimmoir.lunera.ui.ios.compat.*

@Composable
fun UpdateSettings(navController: NavController, scrollBehavior: TopAppBarScrollBehavior) {
    val context = LocalContext.current
    var beta by remember { mutableStateOf(getBetaUpdatesSetting(context)) }
    var automatic by remember { mutableStateOf(getAutoUpdateCheckSetting(context)) }
    var notifications by remember { mutableStateOf(getUpdateNotificationsSetting(context)) }
    val notice = currentReleaseNotice()
    val lastCheck by UpdateReminders.lastBackgroundCheck(context).collectAsState()
    val backgroundTime = if (lastCheck == 0L) "No successful background check yet" else
        "Last background check · " + java.text.DateFormat.getDateTimeInstance(
            java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT
        ).format(java.util.Date(lastCheck))
    val installedPreview by remember(context) { InstalledChannel.observe(context) }.collectAsState()
    val storage by produceState<List<Pair<String, String>>>(emptyList(), context) {
        value = UpdateStorage.summary(context.applicationContext)
    }
    SettingsPage(navController, title = "Updates", horizontalPadding = 16.dp) {
        if (notice != null) {
            IosSettingsGroup(items = listOf(
                IosSettingsItem(icon = painterResource(R.drawable.download),
                    title = { Text("Update available · " + ReminderPolicy.labelWithBuild(notice.version, notice.code)) },
                    description = { Text(ReminderPolicy.label(notice.preview) + " · View details") },
                    onClick = { navController.navigate("update") { launchSingleTop = true } })
            ))
            Spacer(Modifier.height(16.dp))
        }
        IosSettingsGroup(items = listOf(
            IosSettingsItem(icon = painterResource(R.drawable.info), title = { Text("Installed version") }, description = { Text(InstalledRelease.title(BuildConfig.VERSION_NAME, installedPreview) + " · Build " + BuildConfig.VERSION_CODE) }),
            IosSettingsItem(icon = painterResource(R.drawable.network_update), title = { Text("Check for updates") }, description = { Text("Latest stable release or eligible pre-release") }, onClick = { navController.navigate("update") }),
            IosSettingsItem(icon = painterResource(R.drawable.sparks), title = { Text("Include pre-releases") }, trailingContent = { Switch(beta, { beta = it; saveBetaUpdatesSetting(context, it) }) }, onClick = { beta = !beta; saveBetaUpdatesSetting(context, beta) }),
            IosSettingsItem(icon = painterResource(R.drawable.sync), title = { Text("Check automatically") }, description = { Text(backgroundTime) }, trailingContent = { Switch(automatic, { automatic = it; saveAutoUpdateCheckSetting(context, it) }) }, onClick = { automatic = !automatic; saveAutoUpdateCheckSetting(context, automatic) }),
            IosSettingsItem(icon = painterResource(R.drawable.notification), title = { Text("Update notifications") }, trailingContent = { Switch(notifications, { notifications = it; saveUpdateNotificationsSetting(context, it) }) }, onClick = { notifications = !notifications; saveUpdateNotificationsSetting(context, notifications) }),
            IosSettingsItem(icon = painterResource(R.drawable.history), title = { Text("What's new") }, onClick = { navController.navigate("settings/changelog") })
        ))
        Spacer(Modifier.height(16.dp))
        Text("Storage", style = AppTheme.typography.titleSmall, color = AppTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        if (storage.isEmpty()) {
            Text("Checking storage…", color = AppTheme.colorScheme.onSurface)
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                storage.forEach { (label, amount) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(label, modifier = Modifier.weight(1f), color = AppTheme.colorScheme.onSurface)
                        Text(amount, color = AppTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Music playback stays offline. Only update checks and downloads use the internet.", style = AppTheme.typography.bodySmall)
    }
}
