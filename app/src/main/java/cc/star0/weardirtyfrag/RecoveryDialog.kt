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
import androidx.wear.compose.material3.SurfaceTransformation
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
    // The TransformingLazyColumn content overload of AlertDialog requires the
    // spec to be hoisted outside the dialog; it selects the overload itself.
    val spec = rememberTransformationSpec()
    AlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        transformationSpec = spec,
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
                transformation = SurfaceTransformation(spec),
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
                transformation = SurfaceTransformation(spec),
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
