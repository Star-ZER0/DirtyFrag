/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.wear.dirtyfrag

import android.content.Context
import android.system.Os
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import java.io.IOException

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

    /** Loaded before the first screen: exact listed build vs unverified/missing KMI. */
    var kernelSupport by mutableStateOf(KernelSupport.UNSUPPORTED_KMI)
    val kernelSupported: Boolean
        get() = kernelSupport == KernelSupport.SUPPORTED
    val kernelKmiSupported: Boolean
        get() = kernelSupport != KernelSupport.UNSUPPORTED_KMI

    companion object {
        /** Total escalation steps shown as ring segments (one per milestone). */
        const val RUN_STEPS = 20
    }

    /** Unlisted builds may run, but a missing shipped KMI cannot be attempted. */
    val runEnabled: Boolean
        get() = kernelKmiSupported && hasPackageVisibility && suManagerPkg != null &&
            !failed && !hookedNoRoot && !rootAuthorizationPending && !rooted && !running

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

/** Read uname without invoking su or starting an external command. */
internal fun kernelSupportNow(context: Context): KernelSupport {
    val uname = try {
        Os.uname()
    } catch (e: android.system.ErrnoException) {
        Log.w("KernelSupport", "Unable to read kernel identity", e)
        return KernelSupport.UNSUPPORTED_KMI
    }
    val supportedUnameLines = try {
        context.resources.openRawResource(R.raw.supported_kernels).bufferedReader().use {
            it.readLines()
        }
    } catch (e: IOException) {
        Log.w("KernelSupport", "Unable to read supported kernel list", e)
        emptyList()
    }
    return KernelSupport.detect(uname.release, uname.version, supportedUnameLines)
}

/** Scan result row for the SU-manager picker (old SuManagerEntry). */
data class SuManagerEntry(
    val packageName: String,
    val label: String,
    val icon: android.graphics.drawable.Drawable? = null,
)
