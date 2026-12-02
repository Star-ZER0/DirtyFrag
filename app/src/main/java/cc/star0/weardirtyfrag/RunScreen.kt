/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicatorDefaults
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.SegmentedCircularProgressIndicator
import androidx.wear.compose.material3.Text

/** Semantic status colors for the finished ring: the color scheme has no slots. */
// Success/failure hues live in UiState.kt now - the status button tints with
// the same colors as this run ring.

/**
 * Run screen: full-screen segmented ring - one segment per escalation step
 * (patching, shellcode, insmod, bootstrap and ksud milestones, see
 * [UiState.RUN_STEPS]) - with a log tape centered inside the ring that
 * follows the newest lines automatically (no manual scrolling) and fades
 * out at its top and bottom edges.
 *
 * The ring stays visible once the run ends, turning green on success and
 * red on failure, with the outcome buttons underneath the tape: a
 * successful run offers a confirm button (back to root) plus an accent
 * "open SU manager" button; a failed run offers a red back button.
 */
@Composable
fun RunScreen(
    state: UiState,
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(CircularProgressIndicatorDefaults.FullScreenPadding),
        contentAlignment = Alignment.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            val ringColors = when {
                state.running -> ProgressIndicatorDefaults.colors()
                state.rooted -> ProgressIndicatorDefaults.colors(
                    indicatorColor = RunSuccessGreen,
                    trackColor = RunSuccessGreen.copy(alpha = 0.25f),
                )
                else -> ProgressIndicatorDefaults.colors(
                    indicatorColor = RunFailedRed,
                    trackColor = RunFailedRed.copy(alpha = 0.25f),
                )
            }
            SegmentedCircularProgressIndicator(
                segmentCount = UiState.RUN_STEPS,
                segmentValue = { it < state.runStep },
                colors = ringColors,
                enabled = true,
                modifier = Modifier.fillMaxSize(),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LogTape(lines = state.logLines)
                if (state.running) {
                    Text(
                        text = stringResource(
                            R.string.run_step_counter,
                            state.runStep,
                            UiState.RUN_STEPS,
                        ),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                    )
                } else if (state.rooted) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = stringResource(R.string.progress_verified),
                                Modifier.size(ButtonDefaults.IconSize),
                            )
                        }
                        FilledIconButton(onClick = onOpenManager) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(R.string.open_su_manager),
                                Modifier.size(ButtonDefaults.IconSize),
                            )
                        }
                    }
                } else {
                    FilledIconButton(
                        onClick = onBack,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(android.R.string.cancel),
                            Modifier.size(ButtonDefaults.IconSize),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The log tape: the newest lines anchored to the bottom, so arriving lines
 * push the older ones up (an automatic scroll that cannot be driven by
 * hand), with soft fade-out overlays at the top and bottom edges.
 */
@Composable
private fun LogTape(lines: List<LogLine>) {
    Box(
        modifier = Modifier
            .background(
                MaterialTheme.colorScheme.surfaceContainer,
                RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            lines.takeLast(5).forEach { line ->
                Text(
                    text = line.text,
                    color = if (line.header) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyExtraSmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(12.dp)
                .background(
                    Brush.verticalGradient(
                        0f to MaterialTheme.colorScheme.surfaceContainer,
                        1f to Color.Transparent,
                    ),
                ),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(12.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to MaterialTheme.colorScheme.surfaceContainer,
                    ),
                ),
        )
    }
}
