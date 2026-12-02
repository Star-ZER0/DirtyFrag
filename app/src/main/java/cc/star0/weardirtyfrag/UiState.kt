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
 * the background executor (prefs, SU-manager scan).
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
    var expertMode by mutableStateOf(false)
    var bootReceiverEnabled by mutableStateOf(false)

    // SU manager picker.
    var suManagerPkg by mutableStateOf<String?>(null)
    var suManagerLabel by mutableStateOf<String?>(null)
    var suManagerIcon by mutableStateOf<android.graphics.drawable.Drawable?>(null)

    // Run button / status.
    var runArmed by mutableStateOf(false)
    var running by mutableStateOf(false)
    var rooted by mutableStateOf(false)
    var hookedNoRoot by mutableStateOf(false)
    var failed by mutableStateOf(false)

    /** Escalation steps completed so far (0..RUN_STEPS) - drives the run ring. */
    var runStep by mutableStateOf(0)

    companion object {
        /** Total escalation steps shown as ring segments (one per milestone). */
        const val RUN_STEPS = 20
    }

    /** EdgeButton enabled: su manager chosen, not failed, not already hooked. */
    val runEnabled: Boolean
        get() = suManagerPkg != null && !failed && !hookedNoRoot && !rooted && !running

    // Fine-grained run progress: one ring segment per escalation step,
    // advanced by driveProgress (see MainActivity).
    var exploitPhase by mutableStateOf("")

    // Log window: logLines is the live run, lastRunLines is what was parsed
    // out of last_run.log at startup (shown on the root screen and in the
    // log screen when nothing is running).
    var logLines by mutableStateOf(listOf<LogLine>())
    var lastRunLines by mutableStateOf(listOf<LogLine>())
}

/**
 * Status line under the app header (one card row).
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

/** Scan result row for the SU-manager picker (old SuManagerEntry). */
data class SuManagerEntry(
    val packageName: String,
    val label: String,
    val icon: android.graphics.drawable.Drawable? = null,
)
