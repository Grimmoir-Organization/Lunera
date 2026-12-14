/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
// Apple Music player UI adapted from an open-source (GPL-3.0) base.

package org.grimmoir.lunera.ui.player
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.flow.first
import androidx.compose.ui.graphics.graphicsLayer
import org.grimmoir.lunera.ui.player.customize.AnimatedPlayerGlyph
import kotlinx.coroutines.launch

/** Shows a translucent disc while pressed, then fades it after release. */
@Composable
internal fun Modifier.transportPressDisc(
    interactionSource: MutableInteractionSource,
    color: androidx.compose.ui.graphics.Color,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val disc by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
            // Apply press feedback immediately, then ease it away after release.
        animationSpec = if (pressed) tween(60) else spring(dampingRatio = 1f, stiffness = 260f),
        label = "transportDisc",
    )
    return drawBehind {
        if (disc > 0f) {
            drawCircle(
                color = color,
                radius = size.minDimension / 2f * (0.85f + 0.15f * disc),
                alpha = disc,
            )
        }
    }
}

/**
 * Play/pause glyph under the finger: shrinks toward 0.2x over ~200ms while held; on release
 * the swapped glyph springs back up (AnimatedPlayerGlyph's enter). Same capture as above.
 */
@Composable
internal fun Modifier.playGlyphPress(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.2f else 1f,
        animationSpec = if (pressed) {
            tween(220, easing = FastOutSlowInEasing)
        } else {
            // A touch more give on the rebound: playful, still settles inside ~350ms.
            spring(dampingRatio = 0.6f, stiffness = 420f)
        },
        label = "playGlyphPress",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Skip glyph: dips slightly under the finger, and on release nudges in the skip direction
 * and back -- the reference's arrows step forward rather than scale.
 */
@Composable
internal fun Modifier.skipGlyphPress(interactionSource: MutableInteractionSource, direction: Float): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 900f),
        label = "skipGlyphScale",
    )
    val nudge = remember { androidx.compose.animation.core.Animatable(0f) }
    var wasPressed by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (wasPressed && !pressed) {
            nudge.animateTo(0f, keyframes {
                durationMillis = 340
                0f at 0
                1f at 130 using SeamlessEasing
                0f at 340 using SeamlessEasing
            })
        }
        wasPressed = pressed
    }
    val nudgePx = with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.toPx() }
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationX = nudge.value * nudgePx * direction
    }
}

/**
 * Apple Music's favourite pop, keyframed off 60fps.design apple-music-animated-favourite-icon
 * (60fps, glyph bbox per frame, outline star = 25px):
 *  - 0..100ms: glyph crossfades outline -> filled, nearly invisible at ~60ms, 0.88x -> 1.08x
 *  - 100..283ms: swells to 1.56x, ease-out (27,31,32,34,35,36,36,38,38,39px)
 *  - 283..517ms: holds
 *  - 517..700ms: settles back to 1x
 * The same timeline plays on unliking (user ask), onto the outline glyph. The first
 * composition, and a song change, stay still.
 */
@Composable
internal fun Modifier.likePop(isLiked: Boolean, songId: String?): Modifier {
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    val alpha = remember { androidx.compose.animation.core.Animatable(1f) }
    // Re-keyed per song: skipping to a song with a different liked state is not a tap.
    var previous by remember(songId) { mutableStateOf(isLiked) }
    LaunchedEffect(isLiked, songId) {
        val changed = previous != isLiked
        previous = isLiked
        if (!changed) return@LaunchedEffect
        launch {
            scale.animateTo(1f, keyframes {
                durationMillis = 700
                0.88f at 0
                1.08f at 100 using LinearEasing
                1.56f at 283 using CubicBezierEasing(0.2f, 0.8f, 0.3f, 1f)
                1.56f at 517 using LinearEasing
                1f at 700 using FastOutSlowInEasing
            })
        }
        launch {
            alpha.animateTo(1f, keyframes {
                durationMillis = 110
                1f at 0
                0.08f at 60 using LinearEasing
                1f at 110 using LinearEasing
            })
        }
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        this.alpha = alpha.value
    }
}

/**
 * The like glyph across a track change: crossfades (eased, no visible edges) only when the
 * SONG changes. Keyed on the song id, so tapping like on the same song recomposes in place
 * and [likePop] plays exactly as before.
 */
@Composable
internal fun LikeGlyphSwap(
    like: Pair<String, Boolean>?,
    content: @Composable (isLiked: Boolean, songId: String?) -> Unit,
) {
    androidx.compose.animation.AnimatedContent(
        targetState = like,
        contentKey = { it?.first },
        transitionSpec = {
            fadeIn(tween(320, easing = SeamlessEasing)) togetherWith fadeOut(tween(200, easing = SeamlessEasing))
        },
        label = "likeGlyphSwap",
    ) { state ->
        content(state?.second == true, state?.first)
    }
}
