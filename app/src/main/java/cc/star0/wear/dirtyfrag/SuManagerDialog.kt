/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.wear.dirtyfrag

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec

/**
 * SU manager picker (old showSuManagerPopup). Lists every installed app that
 * ships libksud.so; the selected one gets a check icon. Empty list shows the
 * localized "not found" message.
 */
@Composable
fun SuManagerDialog(
    visible: Boolean,
    managers: List<SuManagerEntry>,
    selectedPkg: String?,
    onConfirm: (SuManagerEntry?) -> Unit,
    onDismiss: () -> Unit,
) {
    var pendingPkg by remember { mutableStateOf(selectedPkg) }
    LaunchedEffect(visible, selectedPkg) {
        if (visible) pendingPkg = selectedPkg
    }

    // The TransformingLazyColumn content overload of AlertDialog requires the
    // spec to be hoisted outside the dialog; it selects the overload itself.
    val spec = rememberTransformationSpec()
    AlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        transformationSpec = spec,
        icon = {
            Icon(
                Icons.Filled.Terminal,
                contentDescription = null,
                Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(stringResource(R.string.su_manager)) },
        confirmButton = {
            AlertDialogDefaults.ConfirmButton(onClick = {
                onConfirm(managers.firstOrNull { it.packageName == pendingPkg })
            })
        },
    ) {
        if (managers.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.su_manager_not_found),
                    modifier = listItem(spec),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        items(managers.size) { index ->
            val entry = managers[index]
            val selected = entry.packageName == pendingPkg
            androidx.wear.compose.material3.Button(
                onClick = { pendingPkg = entry.packageName },
                icon = {
                    if (selected) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            Modifier.size(ButtonIconSize),
                        )
                    } else {
                        ManagerIcon(entry.icon, Modifier.size(ButtonIconSize))
                    }
                },
                label = {
                    Text(
                        text = entry.label,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                secondaryLabel = {
                    Text(
                        text = entry.packageName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                transformation = SurfaceTransformation(spec),
                modifier = listItem(spec),
            )
        }
    }
}

private val ButtonIconSize = 24.dp
