/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight

/**
 * One modifier chain shared by every TransformingLazyColumn row in this app:
 * the height transformation that drives the M3 expressive list morph, the
 * minimum content padding that keeps rows tappable at the viewport edges,
 * and full width.
 *
 * [minListPadding] is the standard ButtonDefaults row padding used by the
 * root screen's buttons and switches; dialogs pass rows without it.
 */
@Composable
internal fun TransformingLazyColumnItemScope.listItem(
    spec: TransformationSpec,
    minListPadding: Boolean = false,
): Modifier {
    val transformed = Modifier.transformedHeight(this, spec)
    val padded = if (minListPadding) {
        transformed.minimumVerticalContentPadding(
            ButtonDefaults.minimumVerticalListContentPadding,
        )
    } else {
        transformed
    }
    return padded.fillMaxWidth()
}
