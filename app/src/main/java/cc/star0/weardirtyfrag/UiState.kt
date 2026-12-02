/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource

/**
 * The single observable UI state. Every composable reads from this; MainActivity
 * writes it from the ExploitRunner reporter thread (via runOnUiThread) and from
 * the background executor (prefs, recovery vault, SU-manager scan).
 *
 * The old View UI scattered this across ~20 binding fields; here it is one
 * immutable snapshot with snapshot-state fields so Compose recomposes only
 * what changed.
 */
class UiState {
    // Root screen toggles.
    var autorun by mutableStateOf(false)
    var autoReboot by mutableStateOf(false)
    var modulesEnabled by mutableStateOf(true)
    var advancedLog by mutableStateOf(false)
    var expertMode by mutableStateOf(false)
    var bootReceiverEnabled by mutableStateOf(false)

    // SU manager picker.
    var suManagerPkg by mutableStateOf<String?>(null)
    var suManagerLabel by mutableStateOf<String?>(null)

    // Run button / status.
    var runArmed by mutableStateOf(false)
    var running by mutableStateOf(false)
    var updateAvailable by mutableStateOf(false)
    var rooted by mutableStateOf(false)
    var hookedNoRoot by mutableStateOf(false)
    var failed by mutableStateOf(false)

    /** EdgeButton enabled: su manager chosen, not failed, not already hooked. */
    val runEnabled: Boolean
        get() = suManagerPkg != null && !failed && !hookedNoRoot && !rooted && !running

    // Two-segment progress (old TwoStepProgressView).
    var seg1 by mutableStateOf(0f)
    var seg2 by mutableStateOf(0f)
    var seg1Label by mutableStateOf("")
    var seg2Label by mutableStateOf("")
    var seg2Failed by mutableStateOf(false)
    var exploitPhase by mutableStateOf("")

    // Log window.
    var logLines by mutableStateOf(listOf<LogLine>())

    // Recovery (D2) card.
    var recoverySupported by mutableStateOf(false)
    var recoveryDetail by mutableStateOf("")
    var recoveryArmed by mutableStateOf(false)
    var recoveryVaultOk by mutableStateOf(false)
    var recoveryGated by mutableStateOf(false)
    var recoveryAuto by mutableStateOf(false)
    var recoveryWriterLabel by mutableStateOf("")
    var recoveryAutoLabel by mutableStateOf("")
}

/**
 * Status line under the app header (the old odin pill + recovery dot, now one
 * card row). Recovery dot colors ported from MainActivity.applyRecoveryDot:
 * lime 0xFFAEEA00 / red 0xFFE57373 / amber 0xFFFFB300 / grey 0xFF6E6E6E.
 */
@Composable
fun statusLine(state: UiState): String = when {
    state.rooted -> stringResource(R.string.rooted)
    state.hookedNoRoot -> stringResource(R.string.progress_reboot)
    state.failed -> stringResource(R.string.progress_failure)
    state.running -> stringResource(R.string.running)
    state.runArmed -> stringResource(R.string.run_confirm)
    else -> stringResource(R.string.progress_waiting)
}

@Composable
fun recoveryDotColor(state: UiState): androidx.compose.ui.graphics.Color = when {
    state.recoveryVaultOk && state.recoveryGated -> FailureRed
    state.recoveryVaultOk -> RecoveryLime
    state.recoveryArmed -> RecoveryAmber
    else -> RecoveryGrey
}

val RecoveryLime = androidx.compose.ui.graphics.Color(0xFFAEEA00)
val FailureRed = androidx.compose.ui.graphics.Color(0xFFE57373)
val RecoveryAmber = androidx.compose.ui.graphics.Color(0xFFFFB300)
val RecoveryGrey = androidx.compose.ui.graphics.Color(0xFF6E6E6E)

/** Scan result row for the SU-manager picker (old SuManagerEntry). */
data class SuManagerEntry(
    val packageName: String,
    val label: String,
)
