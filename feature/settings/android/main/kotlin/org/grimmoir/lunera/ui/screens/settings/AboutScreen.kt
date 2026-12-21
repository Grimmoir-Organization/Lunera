package org.grimmoir.lunera.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import org.grimmoir.lunera.BuildConfig
import org.grimmoir.lunera.R
import org.grimmoir.lunera.core.updater.InstalledChannel
import org.grimmoir.lunera.core.updater.InstalledRelease
import org.grimmoir.lunera.ui.component.*
import org.grimmoir.lunera.ui.ios.compat.*

@Composable
fun AboutScreen(navController: NavController, scrollBehavior: TopAppBarScrollBehavior, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val preview by remember(context) { InstalledChannel.observe(context) }.collectAsState()
    val repository = "https://github.com/${BuildConfig.RELEASE_REPOSITORY}"
    fun openProject(path: String) {
        try {
            links.openUri(repository + path)
        } catch (_: IllegalArgumentException) {
            android.widget.Toast.makeText(context, "No browser available", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    SettingsPage(navController, title = "About Lunera", onBack = onBack, horizontalPadding = 16.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.lunera_logo), null, Modifier.size(80.dp))
            Spacer(Modifier.height(8.dp))
            Text("Lunera", style = AppTheme.typography.headlineLarge)
            Text("By Grimmoir Organization", color = AppTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(20.dp))
        IosSettingsGroup(items = listOf(
            IosSettingsItem(icon = painterResource(R.drawable.info),
                title = { Text(InstalledRelease.title(BuildConfig.VERSION_NAME, preview)) },
                description = { Text("Build ${BuildConfig.VERSION_CODE} · ${context.packageName}") }),
            IosSettingsItem(icon = painterResource(R.drawable.history),
                title = { Text("What's new") },
                onClick = { navController.navigate("settings/changelog") }),
            IosSettingsItem(icon = painterResource(R.drawable.network_update),
                title = { Text("Software Update") },
                description = { Text("Check for updates or manage release preferences.") },
                onClick = { navController.navigate("settings/update") })
        ))
        Spacer(Modifier.height(20.dp))
        IosSettingsGroup(items = listOf(
            IosSettingsItem(title = { Text("Your music and privacy") },
                description = { Text("Play music from your folders, make playlists and read local lyrics offline. Listening Insights uses history on this device. Update checks and downloads connect to GitHub.") }),
            IosSettingsItem(title = { Text("How patch updates work") },
                description = { Text("When a smaller patch matches your installed APK, Lunera rebuilds and verifies the update on your device. Otherwise it downloads the full APK. Android may ask you to confirm installation.") })
        ))
        Spacer(Modifier.height(20.dp))
        IosSettingsGroup(items = listOf(
            IosSettingsItem(title = { Text("Source code") },
                description = { Text(BuildConfig.RELEASE_REPOSITORY + " on GitHub") },
                onClick = { openProject("") }),
            IosSettingsItem(title = { Text("Report an issue") },
                description = { Text("Include your build number and steps to reproduce the problem.") },
                onClick = { openProject("/issues") }),
            IosSettingsItem(title = { Text("License and credits") },
                description = { Text("Free and open source under GPL-3.0. See the project source for original authors and dependency notices.") },
                onClick = { openProject("/blob/main/LICENSE") })
        ))
    }
}
