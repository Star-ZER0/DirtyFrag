/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.wear.dirtyfrag

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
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
    var hasPackageVisibility by mutableStateOf(false)

    // SU manager picker.
    var suManagerPkg by mutableStateOf<String?>(null)
    var suManagerLabel by mutableStateOf<String?>(null)
    var suManagerIcon by mutableStateOf<android.graphics.drawable.Drawable?>(null)

    // Run button / status.
    var running by mutableStateOf(false)
    var rooted by mutableStateOf(false)
    var hookedNoRoot by mutableStateOf(false)
    var rootAuthorizationPending by mutableStateOf(false)
    var failed by mutableStateOf(false)

    /** Escalation steps completed so far (0..RUN_STEPS) - drives the run ring. */
    var runStep by mutableStateOf(0)

    /**
     * Whether this boot's kernel has a shipped dfroot module for it. This is
     * ko_select.h's hard filter (the kernel major.minor pair), read once per
     * construction from os.version - a supported kernel answers "yes" even
     * when the GKI level has to be guessed between two modules.
     */
    val kernelSupported = kernelSupportedNow()

    companion object {
        /** Total escalation steps shown as ring segments (one per milestone). */
        const val RUN_STEPS = 20
    }

    /** EdgeButton enabled: su manager chosen, not failed, not already hooked. */
    val runEnabled: Boolean
        get() = hasPackageVisibility && suManagerPkg != null && !failed && !hookedNoRoot &&
            !rootAuthorizationPending && !rooted && !running

    // Fine-grained run progress: one ring segment per escalation step,
    // advanced by driveProgress (see MainActivity).
    var exploitPhase by mutableStateOf("")

    // Log window: logLines is the live run and lastRunLines is the latest saved run.
    var logLines by mutableStateOf(listOf<LogLine>())
    var lastRunLines by mutableStateOf(listOf<LogLine>())
    var availableLogFileNames by mutableStateOf(listOf<String>())
    var selectedLogFileName by mutableStateOf<String?>(null)
    var selectedLogLines by mutableStateOf(listOf<LogLine>())
}

/**
 * Status accent colors shared by the run ring (RunScreen) and the status
 * card (StatusCard): the color scheme has no status slots, so success and
 * failure are fixed hues with hand-picked contrast.
 */
internal val RunSuccessGreen = Color(0xFF81C995)
internal val RunFailedRed = Color(0xFFFF8A80)

/** The kernel major.minor pairs the shipped dfroot-*.ko prebuilts cover. */
private val SupportedKernelPairs =
    setOf(5 to 10, 5 to 15, 6 to 1, 6 to 6, 6 to 12, 6 to 18)

/**
 * ko_select.h's hard filter as the UI sees it: the kernel pair decides
 * whether a module exists at all (the GKI level only picks between two
 * candidates that share a pair), so support means "this pair is in the
 * shipped set".
 */
private fun kernelSupportedNow(): Boolean {
    val rel = System.getProperty("os.version") ?: return false
    val m = Regex("(\\d+)\\.(\\d+)").find(rel) ?: return false
    val (major, minor) = m.destructured
    return try {
        (major.toInt() to minor.toInt()) in SupportedKernelPairs
    } catch (_: NumberFormatException) {
        false
    }
}

/** Scan result row for the SU-manager picker (old SuManagerEntry). */
data class SuManagerEntry(
    val packageName: String,
    val label: String,
    val icon: android.graphics.drawable.Drawable? = null,
)
