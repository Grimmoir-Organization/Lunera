package org.grimmoir.lunera.ui.screens.settings
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.compose.ui.unit.dp
import org.grimmoir.lunera.constants.*
import org.grimmoir.lunera.utils.rememberPreference
import org.grimmoir.lunera.ui.ios.compat.*
@Composable
fun SongTransitionsScreen(navController: NavController) {
    val (enabled, setEnabled) = rememberPreference(CrossfadeEnabledKey, false)
    val (duration, setDuration) = rememberPreference(CrossfadeDurationKey, 5f)
    SettingsPage(navController = navController, title = "Song transitions", horizontalPadding = 20.dp) {
        org.grimmoir.lunera.ui.component.SwitchPreference(title = { Text("Crossfade") }, checked = enabled, onCheckedChange = setEnabled)
        Text("Duration: ${duration.toInt()} seconds")
        Slider(value = duration, onValueChange = setDuration, valueRange = 1f..12f, enabled = enabled)
    }
}
