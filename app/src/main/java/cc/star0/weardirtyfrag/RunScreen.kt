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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.wear.compose.material3.SegmentedCircularProgressIndicator
import androidx.wear.compose.material3.Text

/**
 * Run screen: full-screen segmented ring while the exploit drives - one
 * segment per escalation step (patching + bootstrap milestones, see
 * [UiState.runStep]) - with the latest log lines centered inside the ring.
 *
 * Once the run ends the ring gives way to the full run log (scrollable) with
 * the outcome buttons underneath it: a successful run offers a confirm button
 * (back to root) plus an accent "open SU manager" button; a failed run offers
 * a red back button. The screen stays open (MainActivity no longer closes it).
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
        if (state.running) {
            Box(contentAlignment = Alignment.Center) {
                SegmentedCircularProgressIndicator(
                    segmentCount = UiState.RUN_STEPS,
                    segmentValue = { it < state.runStep },
                    enabled = true,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    state.logLines.takeLast(5).forEach { line -> RunLogLine(line) }
                    Text(
                        text = stringResource(
                            R.string.run_step_counter,
                            state.runStep,
                            UiState.RUN_STEPS,
                        ),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        } else {
            // Finished: the full log (scrollable) with the outcome buttons below it.
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    state.logLines.forEach { line -> RunLogLine(line) }
                }
                if (state.rooted) {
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
                            contentDescription = stringResource(R.string.progress_failure),
                            Modifier.size(ButtonDefaults.IconSize),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RunLogLine(line: LogLine) {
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
