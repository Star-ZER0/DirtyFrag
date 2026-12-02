/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text

/** How long the hold-to-confirm sweep takes before the run fires. */
private const val HoldToConfirmMillis = 1200

/**
 * The root-status button at the top of the root list: a circled glyph plus a
 * tinted card say the boot's verdict at a glance.
 *
 * - green check - rooted; the subtitle names the manager that owns root and
 *   a tap opens that manager app instead of running the exploit.
 * - accent info - this kernel is supported; hold to escalate.
 * - red bang - unsupported kernel, a failed run, or the spent exploit entry.
 * - red restart glyph - the hook mutex is one-shot per boot, so a reboot is
 *   the only way back to a runnable state (the subtitle says why).
 *
 * Otherwise a tap runs through the same armed, confirm-then-run flow
 * immediately; a hold fills a gray sweep across the button from left to
 * right and fires [onRunConfirmed] (a direct, unconfirmed run) only when the
 * sweep completes (with a haptic on completion) - so a long accidental press
 * can't kick off a run, and a half-held press changes nothing on release.
 * The button
 * participates in the TransformingLazyColumn scaling via [transformation]
 * (pass the list's transformationSpec) and is enabled only while a run is
 * actually possible ([UiState.runEnabled]); when it is not, the tint still
 * reads the state.
 */
@Composable
fun StatusButton(
    state: UiState,
    onRun: () -> Unit,
    onRunConfirmed: () -> Unit,
    onOpenManager: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
) {
    val red = !state.rooted && (state.hookedNoRoot || state.failed || !state.kernelSupported)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hold = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pressed) {
        if (pressed && state.runEnabled) {
            hold.snapTo(0f)
            hold.animateTo(1f, tween(HoldToConfirmMillis, easing = LinearEasing))
            if (hold.value >= 1f) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onRunConfirmed()
            }
        } else {
            hold.snapTo(0f)
        }
    }
    Card(
        onClick = if (state.rooted) onOpenManager else onRun,
        // Rooted taps open the manager app; run taps stay gated on runEnabled.
        enabled = state.runEnabled || state.rooted,
        // No built-in padding: the Row pads itself so the hold-to-confirm
        // sweep covers the whole button background, edge to edge.
        interactionSource = interactionSource,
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
        contentPadding = PaddingValues(0.dp),
        transformation = transformation,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(CardDefaults.ContentPadding),
            ) {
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
                    Text(
                        text = statusSubtitle(state),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // Hold-to-confirm sweep: a gray scrim grows from the left edge
            // while the press lasts; at full width the hold has confirmed.
            Box(Modifier.matchParentSize()) {
                if (hold.value > 0f) {
                    Box(
                        Modifier
                            .fillMaxWidth(hold.value)
                            .fillMaxHeight()
                            .background(Color.Black.copy(alpha = 0.35f)),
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

/** The explainer line under the title; every state gets one. */
@Composable
private fun statusSubtitle(state: UiState): String = when {
    state.rooted -> stringResource(
        R.string.status_rooted_manager,
        state.suManagerLabel ?: state.suManagerPkg ?: stringResource(R.string.status_manager_unknown),
    )
    state.hookedNoRoot -> stringResource(R.string.status_reboot_reason)
    state.kernelSupported -> stringResource(R.string.status_supported_sub)
    else -> stringResource(R.string.status_unsupported_sub)
}
