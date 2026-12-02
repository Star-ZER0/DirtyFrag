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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CircularProgressIndicatorDefaults
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.SegmentedCircularProgressIndicator
import androidx.wear.compose.material3.Text

// Success/failure hues live in UiState.kt - the status button tints with
// the same colors as this run ring.

/**
 * Run screen. The segmented ring fills the whole screen (one segment per
 * escalation step, see [UiState.RUN_STEPS]); the state title (escalating /
 * escalated / escalation failed), the step counter and the live log tape sit
 * in the ring's center, layered UNDER the indicator. The bottom slot holds an
 * indeterminate spinner while the run lasts, and the outcome buttons (confirm
 * + open SU manager, or a red close) once it ends. The ring stays visible and
 * turns green on success, red on failure.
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
    ) {
        // Layer 1: centered title/subtitle/log, under the ring layer.
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(
                    when {
                        state.running -> R.string.running
                        state.rooted -> R.string.rooted
                        else -> R.string.progress_failure
                    },
                ),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(R.string.run_step_counter, state.runStep, UiState.RUN_STEPS),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LogTape(lines = state.logLines)
        }
        // Layer 2: the full-screen segmented ring, over the log.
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
        // Layer 3: the bottom button slot.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp),
        ) {
            if (state.running) {
                // Spinner occupies the outcome-button slot until the run ends.
                CircularProgressIndicator()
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
                        Icons.Filled.Close,
                        contentDescription = stringResource(android.R.string.cancel),
                        Modifier.size(ButtonDefaults.IconSize),
                    )
                }
            }
        }
    }
}

/**
 * The log tape: the newest lines anchored to the bottom, so arriving lines
 * push the older ones up (an automatic scroll that cannot be driven by
 * hand), on a transparent background.
 */
@Composable
private fun LogTape(lines: List<LogLine>) {
    Column(
        modifier = Modifier.padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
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
}
