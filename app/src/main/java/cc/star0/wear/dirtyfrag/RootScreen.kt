/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.wear.dirtyfrag

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import kotlinx.coroutines.launch
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight

/**
 * Root screen: the exploit card list.
 *
 * Mirrors the old card stack (SU manager / autorun / modules / log) with a
 * Wear Material3 TransformingLazyColumn, and the run pill with an EdgeButton.
 * The exploit starts only from the status card's hold-to-confirm sweep.
 */
@Composable
fun RootScreen(
    state: UiState,
    onRunConfirmed: () -> Unit,
    onOpenManager: () -> Unit,
    onPickSuManager: () -> Unit,
    onOpenMenu: @Suppress("UNUSED_PARAMETER") () -> Unit,
    onOpenLog: () -> Unit,
    onRequestPackageVisibility: () -> Unit,
    onExpertModeChange: (Boolean) -> Unit,
    onAutorunChange: (Boolean) -> Unit,
    onAutoRebootChange: (Boolean) -> Unit,
    onModulesChange: (Boolean) -> Unit,
    onOpenAbout: () -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val scope = rememberCoroutineScope()

    AppScaffold {
        ScreenScaffold(
            scrollState = listState,
            edgeButton = {
                EdgeButton(
                    onClick = {
                        // The run moved onto the status card's long-press;
                        // the bottom edge button now only scrolls home.
                        scope.launch { listState.scrollToItem(0) }
                    },
                    buttonSize = EdgeButtonSize.Medium,
                    // In case user starts scrolling from the EdgeButton.
                    modifier = Modifier.scrollable(
                        listState,
                        orientation = Orientation.Vertical,
                        reverseDirection = true,
                        overscrollEffect = rememberOverscrollEffect(),
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.back_to_top),
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                }
            },
        ) { contentPadding ->
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item {
                    ListHeader(
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(
                                ListHeaderDefaults.minimumTopListContentPadding,
                                ListHeaderDefaults.minimumBottomListContentPadding,
                            )
                            .offset(y = (-4).dp),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                item {
                    StatusCard(
                        state = state,
                        onRunConfirmed = onRunConfirmed,
                        onOpenManager = onOpenManager,
                        onPickSuManager = onPickSuManager,
                        onRequestPackageVisibility = onRequestPackageVisibility,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = listItem(transformationSpec, minListPadding = true),
                    )
                }
                if (
                    state.hasPackageVisibility &&
                    state.suManagerPkg != null &&
                    !state.rooted &&
                    (state.rootAuthorizationPending || state.hookedNoRoot)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                                .graphicsLayer {
                                    with(transformationSpec) {
                                        applyContainerTransformation(scrollProgress)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.root_manager_authorization_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.graphicsLayer {
                                    with(transformationSpec) {
                                        applyContentTransformation(scrollProgress)
                                    }
                                },
                            )
                        }
                    }
                }
                item {
                    Button(
                        onClick = onPickSuManager,
                        icon = {
                            if (state.suManagerIcon != null) {
                                ManagerIcon(
                                    state.suManagerIcon,
                                    Modifier.size(ButtonDefaults.IconSize),
                                )
                            } else {
                                Icon(
                                    Icons.Filled.Terminal,
                                    contentDescription = null,
                                    Modifier.size(ButtonDefaults.IconSize),
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.su_manager),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = suManagerSubtitle(state),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = listItem(transformationSpec, minListPadding = true),
                    )
                }
                item {
                    SwitchButton(
                        checked = state.modulesEnabled,
                        onCheckedChange = onModulesChange,
                        icon = {
                            Icon(
                                Icons.Filled.Memory,
                                contentDescription = null,
                                Modifier.size(ButtonDefaults.IconSize),
                            )
                        },
                        label = { Text(stringResource(R.string.ksu_modules)) },
                        secondaryLabel = {
                            Text(
                                stringResource(
                                    if (state.modulesEnabled) R.string.modules_enabled
                                    else R.string.modules_disabled
                                )
                            )
                        },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = listItem(transformationSpec, minListPadding = true),
                    )
                }
                item {
                    SwitchButton(
                        checked = state.expertMode,
                        onCheckedChange = onExpertModeChange,
                        icon = {
                            Icon(
                                Icons.Filled.DeveloperMode,
                                contentDescription = null,
                                Modifier.size(ButtonDefaults.IconSize),
                            )
                        },
                        label = { Text(stringResource(R.string.expert_mode)) },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = listItem(transformationSpec, minListPadding = true),
                    )
                }
                if (state.expertMode) {
                    item {
                        SwitchButton(
                            checked = state.autorun,
                            onCheckedChange = onAutorunChange,
                            icon = {
                                Icon(
                                    Icons.Filled.Power,
                                    contentDescription = null,
                                    Modifier.size(ButtonDefaults.IconSize),
                                )
                            },
                            label = { Text(stringResource(R.string.autorun)) },
                            secondaryLabel = { Text(stringResource(R.string.autorun_description)) },
                            transformation = SurfaceTransformation(transformationSpec),
                            modifier = listItem(transformationSpec, minListPadding = true),
                        )
                    }
                    if (state.autorun) {
                        item {
                            SwitchButton(
                                checked = state.autoReboot,
                                onCheckedChange = onAutoRebootChange,
                                icon = {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = null,
                                        Modifier.size(ButtonDefaults.IconSize),
                                    )
                                },
                                label = { Text(stringResource(R.string.auto_reboot)) },
                                secondaryLabel = { Text(stringResource(R.string.auto_reboot_description)) },
                                transformation = SurfaceTransformation(transformationSpec),
                                modifier = listItem(transformationSpec, minListPadding = true),
                            )
                        }
                    }
                }
                item {
                    val hasLogs = state.availableLogFileNames.isNotEmpty()
                    if (hasLogs) {
                        Card(
                            onClick = onOpenLog,
                            transformation = SurfaceTransformation(transformationSpec),
                            modifier = listItem(transformationSpec, minListPadding = true),
                        ) {
                            LastRunLogContent(state)
                        }
                    } else {
                        Card(
                            transformation = SurfaceTransformation(transformationSpec),
                            modifier = listItem(transformationSpec, minListPadding = true),
                        ) {
                            LastRunLogContent(state)
                        }
                    }
                }
                item {
                    Button(
                        onClick = onOpenAbout,
                        icon = {
                            Icon(
                                Icons.Filled.Info,
                                contentDescription = null,
                                Modifier.size(ButtonDefaults.IconSize),
                            )
                        },
                        label = { Text(stringResource(R.string.about), maxLines = 1) },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = listItem(transformationSpec, minListPadding = true),
                    )
                }
            }
        }
    }
}

@Composable
private fun suManagerSubtitle(state: UiState): String {
    if (!state.hasPackageVisibility) {
        return stringResource(R.string.su_manager_missing_permission)
    }
    val label = state.suManagerLabel
    return if (label != null) {
        stringResource(R.string.su_manager_selected, label, state.suManagerPkg ?: "")
    } else {
        stringResource(R.string.su_manager_required)
    }
}

@Composable
private fun LastRunLogContent(state: UiState) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = stringResource(R.string.last_run_log),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.lastRunLines.isEmpty()) {
            Text(
                text = stringResource(R.string.no_logs),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyExtraSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            state.lastRunLines.takeLast(5).forEach { line ->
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
}
