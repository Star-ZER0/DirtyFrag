/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

/**
 * The root-status button at the top of the root list: a circled glyph plus a
 * tinted card say the boot's verdict at a glance.
 *
 * - green check - rooted; the subtitle names the manager that owns root.
 * - accent info - this kernel is supported; long-press to escalate.
 * - red bang - unsupported kernel, a failed run, or the spent exploit entry.
 * - red restart glyph - the hook mutex is one-shot per boot, so a reboot is
 *   the only way back to a runnable state (the subtitle says why).
 *
 * Long-press runs the exploit - the same armed, confirm-then-run flow the
 * run EdgeButton used to drive before it became the back-to-top button. A
 * tap goes through the same flow, so both gestures land on [onRun]. The
 * button is enabled only while a run is actually possible ([UiState.runEnabled]);
 * when it is not, the tint still reads the state.
 */
@Composable
fun StatusButton(
    state: UiState,
    onRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val red = !state.rooted && (state.hookedNoRoot || state.failed || !state.kernelSupported)
    Card(
        onClick = onRun,
        onLongClick = onRun,
        onLongClickLabel = stringResource(R.string.run_exploit),
        enabled = state.runEnabled,
        colors = when {
            state.rooted -> CardDefaults.cardColors(
                containerColor = RunSuccessGreen,
                contentColor = Color.White,
            )
            red -> CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            )
            else -> CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = statusGlyph(state),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = statusTitle(state),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                statusSubtitle(state)?.let { sub ->
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The circled glyph that names the state: check, info, restart or bang. */
@Composable
private fun statusGlyph(state: UiState): ImageVector = when {
    state.rooted -> Icons.Filled.CheckCircle
    state.hookedNoRoot -> Icons.Filled.RestartAlt
    state.failed || !state.kernelSupported -> Icons.Filled.Error
    else -> Icons.Filled.Info
}

@Composable
private fun statusTitle(state: UiState): String = when {
    state.rooted -> stringResource(R.string.rooted)
    state.hookedNoRoot -> stringResource(R.string.progress_reboot)
    state.failed -> stringResource(R.string.progress_failure)
    state.running -> stringResource(R.string.running)
    state.runArmed -> stringResource(R.string.run_confirm)
    state.kernelSupported -> stringResource(R.string.status_supported_title)
    else -> stringResource(R.string.status_unsupported_title)
}

/** The explainer line; null where the title alone says everything. */
@Composable
private fun statusSubtitle(state: UiState): String? = when {
    state.rooted -> stringResource(
        R.string.status_rooted_manager,
        state.suManagerLabel ?: state.suManagerPkg ?: stringResource(R.string.status_manager_unknown),
    )
    state.hookedNoRoot -> stringResource(R.string.status_reboot_reason)
    state.failed || state.running || state.runArmed -> null
    state.kernelSupported -> stringResource(R.string.status_supported_sub)
    else -> stringResource(R.string.status_unsupported_sub)
}
