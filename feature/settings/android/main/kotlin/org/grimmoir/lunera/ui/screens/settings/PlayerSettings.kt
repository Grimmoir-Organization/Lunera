package org.grimmoir.lunera.ui.screens.settings
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import org.grimmoir.lunera.constants.*
import org.grimmoir.lunera.utils.rememberPreference
import org.grimmoir.lunera.ui.ios.compat.*
import org.grimmoir.lunera.ui.component.IosSettingsGroup
import org.grimmoir.lunera.ui.component.IosSettingsItem
@Composable
fun PlayerSettings(navController: NavController, scrollBehavior: TopAppBarScrollBehavior) {
    val (queue, setQueue) = rememberPreference(PersistentQueueKey, true)
    val (silence, setSilence) = rememberPreference(SkipSilenceKey, false)
    val (normal, setNormal) = rememberPreference(AudioNormalizationKey, true)
    val (repeat, setRepeat) = rememberPreference(RememberShuffleAndRepeatKey, true)
    val (mute, setMute) = rememberPreference(PauseOnMute, false)
    val (screen, setScreen) = rememberPreference(KeepScreenOn, false)
    SettingsPage(navController, title = "Playback controls", horizontalPadding = 16.dp) {
        IosSettingsGroup(title = "Queue", items = listOf(
            playbackToggle("Remember last queue", "Restore your song list when you reopen Lunera.", queue, setQueue),
            playbackToggle("Remember shuffle and repeat", "Keep your playback order between sessions.", repeat, setRepeat)
        ))
        Spacer(Modifier.height(12.dp))
        IosSettingsGroup(title = "Sound", items = listOf(
            playbackToggle("Normalize volume", "Reduce loudness changes between songs.", normal, setNormal),
            playbackToggle("Skip silence", "Skip quiet gaps within a track.", silence, setSilence),
            playbackToggle("Pause when muted", "Pause when media volume reaches zero.", mute, setMute)
        ))
        Spacer(Modifier.height(12.dp))
        IosSettingsGroup(title = "Display", items = listOf(
            playbackToggle("Keep screen on", "Prevent the display from sleeping while using Lunera.", screen, setScreen)
        ))
    }
}

private fun playbackToggle(title: String, detail: String, checked: Boolean, change: (Boolean) -> Unit) =
    IosSettingsItem(title = { Text(title) }, description = { Text(detail) },
        trailingContent = { Switch(checked, change) }, onClick = { change(!checked) })
