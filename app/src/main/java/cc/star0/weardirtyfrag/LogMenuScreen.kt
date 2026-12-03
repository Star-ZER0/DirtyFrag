/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec

/**
 * Secondary log menu page (replaces the old swipe overlay): log selection,
 * copy, save and export stacked top to bottom in a [TransformingLazyColumn]
 * using muted, non-accent [FilledTonalButton]s. Opened from the menu button
 * in the log screen's top spacer; system back returns to the log screen.
 */
@Composable
fun LogMenuScreen(
    lines: List<LogLine>,
    rawText: String,
    logFileNames: List<String>,
    onSelectLog: (String) -> Unit,
    onCopied: () -> Unit,
    onSave: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    var showLogPicker by remember { mutableStateOf(false) }
    AppScaffold {
        ScreenScaffold(
            scrollState = listState,
            modifier = modifier,
        ) { contentPadding ->
            val clipboard = LocalClipboardManager.current
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
            ) {
                item(key = "select-log") {
                    FilledTonalButton(
                        onClick = { showLogPicker = true },
                        icon = {
                            Icon(
                                Icons.Filled.Description,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                        },
                        modifier = listItem(transformationSpec, minListPadding = true),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(stringResource(R.string.select_log), maxLines = 1)
                    }
                }
                item(key = "copy") {
                    FilledTonalButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(rawText))
                            onCopied()
                        },
                        icon = {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                        },
                        modifier = listItem(transformationSpec, minListPadding = true),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(stringResource(R.string.copy_log), maxLines = 1)
                    }
                }
                item(key = "save") {
                    FilledTonalButton(
                        onClick = onSave,
                        icon = {
                            Icon(
                                Icons.Filled.Save,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                        },
                        modifier = listItem(transformationSpec, minListPadding = true),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(stringResource(R.string.save_log), maxLines = 1)
                    }
                }
                item(key = "export") {
                    FilledTonalButton(
                        onClick = onExport,
                        icon = {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                        },
                        modifier = listItem(transformationSpec, minListPadding = true),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(stringResource(R.string.export_log), maxLines = 1)
                    }
                }
            }
        }
    }
    AlertDialog(
        visible = showLogPicker,
        onDismissRequest = { showLogPicker = false },
        transformationSpec = transformationSpec,
        title = { Text(stringResource(R.string.select_recent_log)) },
        confirmButton = {
            AlertDialogDefaults.DismissButton(onClick = { showLogPicker = false })
        },
    ) {
        items(logFileNames.size) { index ->
            val fileName = logFileNames[index]
            FilledTonalButton(
                onClick = {
                    showLogPicker = false
                    onSelectLog(fileName)
                },
                icon = {
                    Icon(
                        Icons.Filled.Description,
                        contentDescription = null,
                        Modifier.size(InnerIconSize),
                    )
                },
                modifier = listItem(transformationSpec, minListPadding = true),
                transformation = SurfaceTransformation(transformationSpec),
            ) {
                Text(fileName, maxLines = 2)
            }
        }
    }
}

internal val InnerIconSize = 20.dp
