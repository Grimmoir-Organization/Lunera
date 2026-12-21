package org.grimmoir.lunera.ui.screens.settings
import androidx.compose.runtime.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import org.grimmoir.lunera.ui.component.IosSettingsGroup
import org.grimmoir.lunera.ui.component.IosSettingsItem
import kotlin.math.roundToInt
import androidx.navigation.NavController
import androidx.compose.ui.unit.dp
import org.grimmoir.lunera.constants.*
import org.grimmoir.lunera.utils.rememberPreference
import org.grimmoir.lunera.ui.ios.compat.*
@Composable
fun SongTransitionsScreen(navController: NavController) {
    val (enabled, setEnabled) = rememberPreference(CrossfadeEnabledKey, false)
    val (duration, setDuration) = rememberPreference(CrossfadeDurationKey, 5f)
    val (bitPerfect) = rememberPreference(BitPerfectKey, false)
    var seconds by remember(duration) { mutableFloatStateOf(if (duration.isFinite()) duration.coerceIn(1f, 12f) else 5f) }
    val active = enabled && !bitPerfect
    val accent = AppTheme.colorScheme.primary
    val neutral = AppTheme.colorScheme.onSurfaceVariant
    SettingsPage(navController, title = "Song transitions", horizontalPadding = 16.dp) {
        IosSettingsGroup(items = listOf(
            IosSettingsItem(title = { Text("Crossfade") },
                description = { Text(if (bitPerfect) "Bit-perfect playback bypasses crossfade." else
                    "Fade out the current song as the next one starts.") },
                trailingContent = { Switch(enabled, setEnabled) }, onClick = { setEnabled(!enabled) })
        ))
        Spacer(Modifier.height(18.dp))
        IosSettingsGroup(title = "Overlap", items = listOf(
            IosSettingsItem(title = {
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(if (!active) "No overlap" else if (seconds.roundToInt() == 1) "1 second" else "${seconds.roundToInt()} seconds",
                        style = AppTheme.typography.titleLarge)
                    Canvas(Modifier.fillMaxWidth().height(86.dp).padding(vertical = 14.dp, horizontal = 4.dp)) {
                        val span = if (active) size.width * seconds / 32f else 0f
                        val left = center.x - span
                        val right = center.x + span
                        val line = 4.dp.toPx()
                        drawLine(neutral, Offset.Zero, Offset(left, 0f), line, StrokeCap.Round)
                        drawLine(neutral, Offset(left, 0f), Offset(right, size.height), line, StrokeCap.Round)
                        drawLine(accent, Offset(left, size.height), Offset(right, 0f), line, StrokeCap.Round)
                        drawLine(accent, Offset(right, 0f), Offset(size.width, 0f), line, StrokeCap.Round)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Current song", color = neutral, style = AppTheme.typography.bodySmall)
                        Text("Next song", color = accent, style = AppTheme.typography.bodySmall)
                    }
                    Slider(value = seconds, onValueChange = { seconds = it.roundToInt().toFloat() },
                        onValueChangeFinished = { setDuration(seconds) }, valueRange = 1f..12f, steps = 10,
                        enabled = active, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("1 s", style = AppTheme.typography.bodySmall)
                        Text("12 s", style = AppTheme.typography.bodySmall)
                    }
                }
            })
        ))
    }
}
