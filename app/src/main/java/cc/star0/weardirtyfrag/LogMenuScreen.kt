/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec

/**
 * Secondary log menu page (replaces the old swipe overlay): copy / save /
 * export stacked top to bottom in a [TransformingLazyColumn], one Wear
 * Compose Button each, with a muted (non-accent) [FilledTonalButton] back
 * button at the bottom. Opened from the menu button in the log screen's
 * top spacer.
 */
@Composable
fun LogMenuScreen(
    lines: List<LogLine>,
    onSave: () -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    AppScaffold {
        ScreenScaffold(
            scrollState = listState,
            modifier = modifier,
        ) { contentPadding ->
            val clipboard = LocalClipboardManager.current
            val raw = lines.joinToString("\n") { it.text }
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
            ) {
                item(key = "copy") {
                    Button(
                        onClick = { clipboard.setText(AnnotatedString(raw)) },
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
                    Button(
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
                    Button(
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
                // Back at the bottom, muted rather than accent-colored.
                item(key = "back") {
                    FilledTonalButton(
                        onClick = onBack,
                        icon = {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                        },
                        modifier = listItem(transformationSpec, minListPadding = true),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(stringResource(R.string.back), maxLines = 1)
                    }
                }
            }
        }
    }
}

internal val InnerIconSize = 20.dp
