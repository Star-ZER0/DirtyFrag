/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

/**
 * Status card at the top of the root list: device state text plus the
 * recovery (D2) dot from the old odinPill.
 *
 * Dot colours, ported from MainActivity.applyRecoveryDot:
 *  - lime  #FFAEEA00  vault readable, download mode NOT gated
 *  - red   #FFE57373  vault readable AND gated (blocked)
 *  - amber #FFFFB300  armed (writer wants the byte on)
 *  - grey  #FF6E6E6E  unknown / no vault
 */
@Composable
fun StatusChip(
    state: UiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(recoveryDotColor(state), CircleShape),
            )
            Text(
                text = statusLine(state),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .weight(1f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = if (state.updateAvailable) {
                    Icons.Filled.Refresh
                } else {
                    Icons.Filled.Usb
                },
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
