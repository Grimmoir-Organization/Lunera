/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package org.grimmoir.lunera.ui.component
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.grimmoir.lunera.constants.ThumbnailCornerRadius
import kotlin.math.sin

@Composable
fun PlayingIndicator(
    color: Color,
    modifier: Modifier = Modifier,
    bars: Int = 3,
    barWidth: Dp = 4.dp,
    cornerRadius: Dp = ThumbnailCornerRadius,
) {
    val motion = rememberInfiniteTransition(label = "Playing")
    val phase = motion.animateFloat(
        initialValue = 0f, targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "Beat",
    )
    // Only the artwork layer redraws on each animation frame.
    Canvas(modifier.width(barWidth * bars + 4.dp * (bars - 1)).graphicsLayer()) {
        val radius = CornerRadius(cornerRadius.toPx())
        repeat(bars) { i ->
            val fraction = .6f + .34f * sin(phase.value * (2 + i % 3) + i * 2f)
            val height = size.height * fraction
            drawRoundRect(color, Offset(i * (barWidth + 4.dp).toPx(), size.height - height),
                size.copy(width = barWidth.toPx(), height = height), radius)
        }
    }
}

@Composable
fun PlayingIndicatorBox(
    modifier: Modifier = Modifier,
    isActive: Boolean,
    playWhenReady: Boolean,
    color: Color = Color.White,
    // Speed Dial shows animated bars while playing and no glyph while paused.
    showPausedIcon: Boolean = true,
) {
    if (!isActive || (!playWhenReady && !showPausedIcon)) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.semantics {
            stateDescription = if (playWhenReady) "Playing" else "Paused"
        },
    ) {
        if (playWhenReady) {
            PlayingIndicator(color, Modifier.height(20.dp))
        } else {
            // Keep the current track marked without displaying a transport button.
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) {
                    Canvas(Modifier.size(4.dp)) { drawCircle(color) }
                }
            }
        }
    }
}
