/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight

/**
 * Recovery (D2) card (old showRecoveryPopup): the firmware verdict rows plus
 * the two expert toggles (Recovery Writer / Autorun Writer).
 *
 * [detail] rows are plain label/value strings resolved by MainActivity; the
 * dialog itself stays dumb so the D2 verdict logic lives in one place.
 */
@Composable
fun RecoveryDialog(
    visible: Boolean,
    rows: List<RecoveryRow>,
    writerChecked: Boolean,
    writerEnabled: Boolean,
    writerLabel: String,
    autoChecked: Boolean,
    autoEnabled: Boolean,
    autoLabel: String,
    onWriterChange: (Boolean) -> Unit,
    onAutoChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Filled.Security,
                contentDescription = null,
                Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(stringResource(R.string.recovery)) },
        confirmButton = { AlertDialogDefaults.ConfirmButton(onDismiss) },
    ) {
        val spec = rememberTransformationSpec()
        items(rows.size) { index ->
            val row = rows[index]
            Text(
                text = stringResource(row.labelRes) + "  " + row.value,
                modifier = Modifier
                    .transformedHeight(this, spec)
                    .fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        item {
            SwitchButton(
                checked = writerChecked,
                onCheckedChange = onWriterChange,
                enabled = writerEnabled,
                label = {
                    Text(writerLabel, maxLines = 2, overflow = TextOverflow.Ellipsis)
                },
                modifier = Modifier
                    .transformedHeight(this, spec)
                    .fillMaxWidth(),
            )
        }
        item {
            SwitchButton(
                checked = autoChecked,
                onCheckedChange = onAutoChange,
                enabled = autoEnabled,
                label = {
                    Text(autoLabel, maxLines = 2, overflow = TextOverflow.Ellipsis)
                },
                modifier = Modifier
                    .transformedHeight(this, spec)
                    .fillMaxWidth(),
            )
        }
    }
}

/** One label/value line of the recovery verdict card. */
data class RecoveryRow(
    val labelRes: Int,
    val value: String,
)
