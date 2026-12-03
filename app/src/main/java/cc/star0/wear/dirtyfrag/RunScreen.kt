/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.wear.dirtyfrag

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CircularProgressIndicatorDefaults
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.SegmentedCircularProgressIndicator
import androidx.wear.compose.material3.Text

// Success/failure hues live in UiState.kt - the status card tints with
// the same colors as this run ring.

/**
 * Run screen. The segmented ring (one segment per escalation step, see
 * [UiState.RUN_STEPS]) covers the whole screen; the title and step counter
 * stay near the top, the live log tape occupies the center, and the button
 * slot stays anchored at the bottom. These layers do not shift as log lines
 * arrive. The ring turns green on success and red on failure.
 */
@Composable
fun RunScreen(
    state: UiState,
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(CircularProgressIndicatorDefaults.FullScreenPadding),
    ) {
        // Keep the segmented ring at the full-screen bounds; the overlaid
        // status and controls are positioned clear of its arcs instead.
        SegmentedCircularProgressIndicator(
            segmentCount = UiState.RUN_STEPS,
            segmentValue = { it < state.runStep },
            colors = ringColors,
            enabled = true,
            modifier = Modifier
                .fillMaxSize(),
        )
        // Pin status below the top edge so it clears the full-screen ring.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(
                    when {
                        state.running -> R.string.running
                        state.rooted -> R.string.rooted
                        else -> R.string.progress_failure
                    },
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.run_step_counter, state.runStep, UiState.RUN_STEPS),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Keep the live log independent from both pinned status and controls.
        LogTape(
            lines = state.logLines,
            isRunning = state.running,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize()
                .padding(vertical = 72.dp),
        )
        // Raise the bottom slot clear of the full-screen ring: spinner while
        // running, outcome buttons once the run ends.
        if (state.running) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (-20).dp),
            )
        } else if (state.rooted) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (-20).dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledIconButton(
                    onClick = onBack,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = RunSuccessGreen,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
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
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (-20).dp),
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

/**
 * The log tape stays within the space between the pinned status and bottom
 * controls. While running, it follows new lines and disables user scrolling;
 * once the run ends, touch and crown scrolling can review the full log.
 */
@Composable
private fun LogTape(
    lines: List<LogLine>,
    isRunning: Boolean,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isRunning, lines.size) {
        if (isRunning && lines.isNotEmpty()) {
            listState.scrollToItem(lines.lastIndex)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth(0.82f)
            .padding(horizontal = 20.dp)
            .then(
                if (isRunning) {
                    Modifier
                } else {
                    Modifier
                        .requestFocusOnHierarchyActive()
                        .rotaryScrollable(
                            behavior = RotaryScrollableDefaults.behavior(listState),
                            focusRequester = focusRequester,
                        )
                },
            ),
        state = listState,
        userScrollEnabled = !isRunning,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(lines) { line ->
            Text(
                text = line.text,
                color = if (line.header) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyExtraSmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
