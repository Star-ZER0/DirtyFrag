/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CircularProgressIndicatorDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

/**
 * Run screen: full-screen indeterminate progress while the exploit drives,
 * with the current phase label centered under the ring.
 *
 * The old UI showed two linear bars (exploit / verification); on the round
 * watch display one ring + phase text is the M3-expressive equivalent. The
 * two-segment numbers still live in [UiState.seg1]/[seg2] for the log screen.
 */
@Composable
fun RunScreen(
    state: UiState,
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
            CircularProgressIndicator(
                modifier = Modifier.fillMaxSize(),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (state.failed) Icons.Filled.Error else Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = state.seg1Label.ifEmpty { stringResource(R.string.progress_waiting) },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/**
 * Two-segment numeric readout for the log screen header — the direct port of
 * TwoStepProgressView's bars as text (exploit % / verification %).
 */
@Composable
fun TwoSegmentReadout(
    state: UiState,
    modifier: Modifier = Modifier,
) {
    val seg1Pct = stringResource(R.string.progress_percent, (state.seg1 * 100).toInt())
    val seg2Pct = stringResource(R.string.progress_percent, (state.seg2 * 100).toInt())
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = state.seg1Label.ifEmpty { seg1Pct },
            style = MaterialTheme.typography.labelSmall,
            color = if (state.seg2Failed) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            text = state.seg2Label.ifEmpty { seg2Pct },
            style = MaterialTheme.typography.labelSmall,
            color = if (state.seg2Failed) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
