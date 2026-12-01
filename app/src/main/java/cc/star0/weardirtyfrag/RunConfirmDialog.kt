/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

/**
 * Run confirmation (the old two-tap arm: btnRun shows run_confirm first, the
 * second press starts). As a dialog the same intent is clearer on a round
 * display: "Are you sure?" with Confirm / Dismiss.
 */
@Composable
fun RunConfirmDialog(
    visible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(stringResource(R.string.run_confirm)) },
        confirmButton = { AlertDialogDefaults.ConfirmButton(onConfirm) },
        dismissButton = { AlertDialogDefaults.DismissButton(onDismiss) },
    )
}
