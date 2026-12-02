/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text

/**
 * Secondary log menu page (replaces the old swipe overlay): copy / save /
 * export stacked top to bottom, one Wear Compose Button each. Opened from
 * the menu button in the log screen's top spacer.
 */
@Composable
fun LogMenuScreen(
    lines: List<LogLine>,
    onSave: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppScaffold {
        ScreenScaffold(modifier = modifier) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val clipboard = LocalClipboardManager.current
                val raw = lines.joinToString("\n") { it.text }
                Button(
                    onClick = { clipboard.setText(AnnotatedString(raw)) },
                    modifier = Modifier.fillMaxWidth(0.82f),
                ) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = null,
                        Modifier.size(InnerIconSize),
                    )
                    Text(stringResource(R.string.copy_log))
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier.fillMaxWidth(0.82f),
                ) {
                    Icon(
                        Icons.Filled.Save,
                        contentDescription = null,
                        Modifier.size(InnerIconSize),
                    )
                    Text(stringResource(R.string.save_log))
                }
                Button(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth(0.82f),
                ) {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = null,
                        Modifier.size(InnerIconSize),
                    )
                    Text(stringResource(R.string.export_log))
                }
            }
        }
    }
}

private val InnerIconSize = 20.dp
