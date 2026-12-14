/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package org.grimmoir.lunera.ui.component
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import org.grimmoir.lunera.ui.ios.compat.BasicAlertDialog
import org.grimmoir.lunera.ui.ios.compat.Card
import androidx.compose.material3.CardDefaults
import org.grimmoir.lunera.ui.ios.compat.FilledTonalButton
import org.grimmoir.lunera.ui.ios.compat.AppTheme
import org.grimmoir.lunera.ui.ios.compat.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.grimmoir.lunera.R
import org.grimmoir.lunera.lyrics.LyricsTranslationHelper

@Composable
internal fun LyricsTranslationStatus(
    status: LyricsTranslationHelper.TranslationStatus,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        when (status) {
            is LyricsTranslationHelper.TranslationStatus.Translating -> {
                TranslationStatusChip(
                    containerColor = AppTheme.colorScheme.primaryContainer,
                    contentColor = AppTheme.colorScheme.onPrimaryContainer,
                    text = stringResource(R.string.ai_translating_lyrics),
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = AppTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            is LyricsTranslationHelper.TranslationStatus.Error -> {
                TranslationStatusChip(
                    containerColor = AppTheme.colorScheme.errorContainer,
                    contentColor = AppTheme.colorScheme.onErrorContainer,
                    text = status.message,
                ) {
                    SymbolIcon(symbol = sf("exclamationmark.circle"), contentDescription = null, size = 16.dp, tint = AppTheme.colorScheme.onErrorContainer)
                }
            }

            is LyricsTranslationHelper.TranslationStatus.Success -> {
                TranslationStatusChip(
                    containerColor = AppTheme.colorScheme.tertiaryContainer,
                    contentColor = AppTheme.colorScheme.onTertiaryContainer,
                    text = stringResource(R.string.ai_lyrics_translated),
                ) {
                    SymbolIcon(symbol = sf("checkmark"), contentDescription = null, size = 16.dp, tint = AppTheme.colorScheme.onTertiaryContainer)
                }
            }

            LyricsTranslationHelper.TranslationStatus.Idle -> Unit
        }
    }
}

@Composable
internal fun TranslationStatusChip(
    containerColor: Color,
    contentColor: Color,
    text: String,
    indicator: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            indicator()
            Text(
                text = text,
                style = AppTheme.typography.labelMedium,
                color = contentColor,
            )
        }
    }
}

@Composable
internal fun ShareLyricsDialog(
    onDismiss: () -> Unit,
    onShareText: () -> Unit,
    onShareImage: () -> Unit,
) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Card(
            shape = AppTheme.shapes.medium,
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            colors = CardDefaults.cardColors(containerColor = AppTheme.colorScheme.surface),
            modifier = Modifier.padding(16.dp).fillMaxWidth(0.85f),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.share_lyrics),
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = AppTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(16.dp))
                ShareLyricsOption(
                    text = stringResource(R.string.share_as_text),
                    onClick = onShareText,
                )
                ShareLyricsOption(
                    text = stringResource(R.string.share_as_image),
                    onClick = onShareImage,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        fontSize = 16.sp,
                        color = AppTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(onClick = onDismiss)
                            .padding(vertical = 8.dp, horizontal = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun ShareLyricsOption(
    text: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SymbolIcon(symbol = sf("square.and.arrow.up"), contentDescription = null, tint = AppTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            fontSize = 16.sp,
            color = AppTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun LyricsBottomControls(
    modifier: Modifier = Modifier,
    showAutoScroll: Boolean,
    isSelectionModeActive: Boolean,
    hasSelection: Boolean,
    onAutoScroll: () -> Unit,
    onCancelSelection: () -> Unit,
    onShareSelection: () -> Unit,
) {
    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = showAutoScroll && !isSelectionModeActive,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            FilledTonalButton(onClick = onAutoScroll) {
                SymbolIcon(symbol = sf("arrow.triangle.2.circlepath"), contentDescription = stringResource(R.string.auto_scroll), size = 20.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.auto_scroll))
            }
        }

        AnimatedVisibility(
            visible = isSelectionModeActive,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(onClick = onCancelSelection) {
                    SymbolIcon(symbol = sf("xmark"), contentDescription = stringResource(R.string.cancel), size = 20.dp)
                }
                FilledTonalButton(onClick = onShareSelection, enabled = hasSelection) {
                    SymbolIcon(symbol = sf("square.and.arrow.up"), contentDescription = stringResource(R.string.share_selected), size = 20.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.share))
                }
            }
        }
    }
}

@Composable
internal fun LyricsColorSwatches(
    colors: List<Color>,
    selectedColor: Color,
    onColorSelected: (Color) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 8.dp),
    ) {
        colors.distinct().take(8).forEach { color ->
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(color, shape = RoundedCornerShape(8.dp))
                    .clickable { onColorSelected(color) }
                    .border(
                        2.dp,
                        if (selectedColor == color) AppTheme.colorScheme.primary else Color.Transparent,
                        RoundedCornerShape(8.dp),
                    ),
            )
        }
    }
}
