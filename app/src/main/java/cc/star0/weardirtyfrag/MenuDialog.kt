/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight

/**
 * Overflow menu (old btnMenu popup): Open GitHub Page / Reset UI Layout /
 * Expert Mode switch. "Reset UI Layout" is inert on the Wear UI (the card
 * drag layout is gone) and only clears the stored prefs.
 */
@Composable
fun MenuDialog(
    visible: Boolean,
    expertMode: Boolean,
    onExpertModeChange: (Boolean) -> Unit,
    onOpenGitHub: () -> Unit,
    onResetLayout: () -> Unit,
    onDismiss: () -> Unit,
) {
    // The TransformingLazyColumn content overload of AlertDialog requires the
    // spec to be hoisted outside the dialog; it selects the overload itself.
    val spec = rememberTransformationSpec()
    AlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        transformationSpec = spec,
        icon = {
            Icon(
                Icons.Filled.Settings,
                contentDescription = null,
                Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(stringResource(R.string.menu)) },
        confirmButton = { AlertDialogDefaults.ConfirmButton(onDismiss) },
    ) {
        item {
            androidx.wear.compose.material3.Button(
                onClick = {
                    onDismiss()
                    onOpenGitHub()
                },
                icon = {
                    Icon(
                        Icons.Filled.Link,
                        contentDescription = null,
                        Modifier.size(24.dp),
                    )
                },
                label = { Text(stringResource(R.string.open_github)) },
                transformation = SurfaceTransformation(spec),
                modifier = Modifier
                    .transformedHeight(this, spec)
                    .fillMaxWidth(),
            )
        }
        item {
            androidx.wear.compose.material3.Button(
                onClick = {
                    onDismiss()
                    onResetLayout()
                },
                icon = {
                    Icon(
                        Icons.Filled.RestartAlt,
                        contentDescription = null,
                        Modifier.size(24.dp),
                    )
                },
                label = { Text(stringResource(R.string.reset_ui_layout)) },
                transformation = SurfaceTransformation(spec),
                modifier = Modifier
                    .transformedHeight(this, spec)
                    .fillMaxWidth(),
            )
        }
        item {
            SwitchButton(
                checked = expertMode,
                onCheckedChange = onExpertModeChange,
                label = { Text(stringResource(R.string.expert_mode)) },
                transformation = SurfaceTransformation(spec),
                modifier = Modifier
                    .transformedHeight(this, spec)
                    .fillMaxWidth(),
            )
        }
    }
}
