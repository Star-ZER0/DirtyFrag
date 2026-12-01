/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.runtime.Composable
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
    var autorun by androidx.compose.runtime.mutableStateOf(false)
    var autoReboot by androidx.compose.runtime.mutableStateOf(false)
    var modulesEnabled by androidx.compose.runtime.mutableStateOf(true)
    var advancedLog by androidx.compose.runtime.mutableStateOf(false)
    var expertMode by androidx.compose.runtime.mutableStateOf(false)
    var bootReceiverEnabled by androidx.compose.runtime.mutableStateOf(false)

    // SU manager picker.
    var suManagerPkg by androidx.compose.runtime.mutableStateOf<String?>(null)
    var suManagerLabel by androidx.compose.runtime.mutableStateOf<String?>(null)

    // Run button / status.
    var runArmed by androidx.compose.runtime.mutableStateOf(false)
    var running by androidx.compose.runtime.mutableStateOf(false)
    var updateAvailable by androidx.compose.runtime.mutableStateOf(false)
    var rooted by androidx.compose.runtime.mutableStateOf(false)
    var hookedNoRoot by androidx.compose.runtime.mutableStateOf(false)
    var failed by androidx.compose.runtime.mutableStateOf(false)

    /** EdgeButton enabled: su manager chosen, not failed, not already hooked. */
    val runEnabled: Boolean
        get() = suManagerPkg != null && !failed && !hookedNoRoot && !rooted && !running

    // Two-segment progress (old TwoStepProgressView).
    var seg1 by androidx.compose.runtime.mutableStateOf(0f)
    var seg2 by androidx.compose.runtime.mutableStateOf(0f)
    var seg1Label by androidx.compose.runtime.mutableStateOf("")
    var seg2Label by androidx.compose.runtime.mutableStateOf("")
    var seg2Failed by androidx.compose.runtime.mutableStateOf(false)
    var exploitPhase by androidx.compose.runtime.mutableStateOf("")

    // Log window.
    var logLines by androidx.compose.runtime.mutableStateOf(listOf<LogLine>())

    // Recovery (D2) card.
    var recoverySupported by androidx.compose.runtime.mutableStateOf(false)
    var recoveryDetail by androidx.compose.runtime.mutableStateOf("")
    var recoveryArmed by androidx.compose.runtime.mutableStateOf(false)
    var recoveryVaultOk by androidx.compose.runtime.mutableStateOf(false)
    var recoveryGated by androidx.compose.runtime.mutableStateOf(false)
    var recoveryAuto by androidx.compose.runtime.mutableStateOf(false)
    var recoveryWriterLabel by androidx.compose.runtime.mutableStateOf("")
    var recoveryAutoLabel by androidx.compose.runtime.mutableStateOf("")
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
