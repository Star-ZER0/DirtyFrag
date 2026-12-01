/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.runtime.Composable
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.MotionScheme

/**
 * Wear DirtyFrag theme.
 *
 * The Wear Compose Material3 library default is already a dark scheme
 * (background = black); we only override the accents that carry meaning:
 * the exploit blue that used to fill TwoStepProgressView, and the failure
 * red used for "no su" / "reboot" states. Everything else keeps the
 * library's dark defaults so the watch face neighbourhood stays familiar.
 */
private val ExploitBlue = androidx.compose.ui.graphics.Color(0xFF4E8AE8)
private val FailureRed = androidx.compose.ui.graphics.Color(0xFFE57373)

private val DirtyFragColors: ColorScheme = ColorScheme(
    primary = ExploitBlue,
    onPrimary = androidx.compose.ui.graphics.Color(0xFF101418),
    error = FailureRed,
)

@Composable
fun WearDirtyFragTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DirtyFragColors,
        motionScheme = MaterialTheme.motionScheme,
        content = content,
    )
}
