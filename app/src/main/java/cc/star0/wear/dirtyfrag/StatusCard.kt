/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.wear.dirtyfrag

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
import androidx.compose.ui.graphics.luminance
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
private const val HoldReleaseMillis = 180

/**
 * The root-status card at the top of the root list: a circled glyph plus a
 * tinted card say the boot's verdict at a glance.
 *
 * - green check - rooted; the subtitle reports a successful handoff and
 *   a tap opens that manager app instead of running the exploit.
 * - accent info - this exact kernel build is listed; hold to escalate.
 * - red bang - app-list permission or root manager needs attention, unsupported
 *   kernel, a failed run, or the spent exploit entry.
 * - info glyph - the hook was used but root was not confirmed by the app;
 *   check this app's authorization in the selected root manager before
 *   deciding whether a reboot is needed.
 * - unlisted build - hold to try only when its exact KMI is shipped; a missing
 *   KMI shows a fully unsupported verdict and never starts a run.
 *
 * A tap never runs the exploit: only a hold that fills a gray sweep across
 * the card from left to right fires [onRunConfirmed] (a direct, unconfirmed
 * run) when the sweep completes (with a haptic on completion) - a long
 * accidental press can't kick off a run, a half-held press changes nothing
 * on release, and a plain tap is a no-op (except when rooted or root
 * authorization needs checking, where it opens the manager app; when app-list
 * visibility is missing it requests the required permission; when no root
 * manager is selected it opens the picker). The card participates in the
 * TransformingLazyColumn scaling via [transformation].
 */
@Composable
fun StatusCard(
    state: UiState,
    onRunConfirmed: () -> Unit,
    onOpenManager: () -> Unit,
    onPickSuManager: () -> Unit,
    onRequestPackageVisibility: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
) {
    val permissionMissing = !state.hasPackageVisibility
    val managerMissing = state.suManagerPkg == null
    val setupRequired = permissionMissing || managerMissing
    val red = setupRequired ||
        (!state.rooted && !state.rootAuthorizationPending &&
            (state.hookedNoRoot || state.failed || !state.kernelSupported))
    val statusBackground = when {
        setupRequired -> MaterialTheme.colorScheme.error
        state.rooted -> RunSuccessGreen
        state.rootAuthorizationPending -> MaterialTheme.colorScheme.primary
        red -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val statusContent = if (statusBackground.luminance() > 0.179f) Color.Black else Color.White
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hold = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pressed, state.runEnabled) {
        if (pressed && state.runEnabled) {
            hold.snapTo(0f)
            hold.animateTo(1f, tween(HoldToConfirmMillis, easing = LinearEasing))
            if (hold.value >= 1f && state.runEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onRunConfirmed()
            }
        } else {
            hold.animateTo(0f, tween(HoldReleaseMillis, easing = LinearEasing))
        }
    }
    Card(
        onClick = {
            when {
                permissionMissing -> onRequestPackageVisibility()
                managerMissing -> onPickSuManager()
                state.rooted || state.rootAuthorizationPending -> onOpenManager()
            }
        },
        // Taps never run the exploit - only a completed hold does. A tap
        // resolves a missing permission/manager before opening rooted state.
        // Enabled keeps the ripple alive.
        enabled = true,
        // No built-in padding: the Row pads itself so the hold-to-confirm
        // sweep covers the whole card background, edge to edge.
        interactionSource = interactionSource,
        colors = CardDefaults.cardColors(
            containerColor = statusBackground,
            contentColor = statusContent,
        ),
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
                    tint = statusContent,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = statusTitle(state),
                        style = MaterialTheme.typography.labelLarge,
                        color = statusContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statusSubtitle(state),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusContent,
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
    !state.hasPackageVisibility -> Icons.Filled.Error
    state.suManagerPkg == null -> Icons.Filled.Error
    state.rooted -> Icons.Filled.CheckCircle
    state.rootAuthorizationPending -> Icons.Filled.Info
    state.hookedNoRoot -> Icons.Filled.RestartAlt
    state.failed || !state.kernelSupported -> Icons.Filled.Error
    else -> Icons.Filled.Info
}

@Composable
private fun statusTitle(state: UiState): String = when {
    !state.hasPackageVisibility || state.suManagerPkg == null ->
        stringResource(R.string.status_permission_action)
    state.rooted -> stringResource(R.string.rooted)
    state.rootAuthorizationPending -> stringResource(R.string.status_root_check_manager)
    state.hookedNoRoot -> stringResource(R.string.progress_reboot)
    state.failed -> stringResource(R.string.progress_failure)
    state.running -> stringResource(R.string.running)
    !state.kernelKmiSupported -> stringResource(R.string.status_kernel_incompatible_title)
    state.kernelSupported -> stringResource(R.string.status_supported_title)
    else -> stringResource(R.string.status_unsupported_title)
}

/** The explainer line under the title; every state gets one. */
@Composable
private fun statusSubtitle(state: UiState): String = when {
    !state.hasPackageVisibility && state.suManagerPkg == null -> stringResource(
        R.string.status_permission_and_manager_missing,
        stringResource(R.string.permission_read_app_list),
    )
    !state.hasPackageVisibility -> stringResource(
        R.string.status_permission_missing,
        stringResource(R.string.permission_read_app_list),
    )
    state.suManagerPkg == null -> stringResource(R.string.status_manager_missing)
    state.rootAuthorizationPending -> stringResource(R.string.status_root_check_manager_sub)
    state.rooted -> stringResource(R.string.status_rooted_manager)
    state.hookedNoRoot -> stringResource(R.string.status_reboot_reason)
    !state.kernelKmiSupported -> stringResource(R.string.status_kernel_incompatible_sub)
    state.kernelSupported -> stringResource(R.string.status_supported_sub)
    else -> stringResource(R.string.status_unsupported_sub)
}
