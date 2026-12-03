/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.launch

/**
 * Wear Compose entry point (replaces the old View-based MainActivity).
 *
 * All behaviour survives: the same prefs, the same ExploitRunner/BootReceiver
 * plumbing, the same report() line filtering and localization — only the
 * presentation moved to Wear Compose Material 3 (screens in *.kt siblings).
 */
class MainActivity : ComponentActivity() {

    private val mainExecutor by lazy { Executors.newSingleThreadExecutor() }

    private var deCtx: Context? = null

    private var state = UiState()

    private val logBuffer = StringBuilder()

    private var lastLogFile: File? = null


    private var suManagers by mutableStateOf(listOf<SuManagerEntry>())

    private var showSuManagerDialog by mutableStateOf(false)
    private var showMenuDialog by mutableStateOf(false)
    private var showRunScreen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deCtx = createDeviceProtectedStorageContext()

        lastLogFile = File(deCtx!!.filesDir, "last_run.log")
        state.lastRunLines = parseLastRunLog()
        ensureQueryAllPackages()
        loadSuManagers()
        loadPrefs()

        setContent {
            WearDirtyFragTheme {
                // Wear M3 has no Surface composable; the themed background box
                // is what Surface would have provided.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(androidx.wear.compose.material3.MaterialTheme.colorScheme.background),
                ) {
                    RootNavHost()
                }
            }
        }
    }

    /**
     * Main pages live in a SwipeDismissableNavHost for the standard Wear Compose
     * page transitions. Edge-swipe dismissal is disabled; BackHandler keeps the
     * system back key and system back gesture available.
     */
    @androidx.compose.runtime.Composable
    private fun RootNavHost() {
        BackHandler(enabled = showRunScreen) { showRunScreen = false }
        when {
            showRunScreen -> RunScreen(
                state = state,
                onBack = { showRunScreen = false },
                onOpenManager = { openSuManager() },
            )
            else -> LogNavHost()
        }

        SuManagerDialog(
            visible = showSuManagerDialog,
            managers = suManagers,
            selectedPkg = state.suManagerPkg,
            onConfirm = { entry ->
                entry?.let { selectSuManager(it) }
                showSuManagerDialog = false
            },
            onDismiss = { showSuManagerDialog = false },
        )
        MenuDialog(
            visible = showMenuDialog,
            expertMode = state.expertMode,
            onExpertModeChange = { checked ->
                state.expertMode = checked
                prefs().edit().putBoolean(PREF_EXPERT_MODE, checked).apply()
            },
            onDismiss = { showMenuDialog = false },
        )
    }

    /**
     * Pages: root -> log -> log-menu, in a SwipeDismissableNavHost. Each
     * destination is its own screen with the standard Wear page transition.
     * Right-swipe dismissal is disabled; the system back key and gesture pop
     * one level, or dismiss the app on the root screen.
     */
    @androidx.compose.runtime.Composable
    private fun LogNavHost() {
        val navController = rememberSwipeDismissableNavController()
        BackHandler(enabled = navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
        SwipeDismissableNavHost(
            navController = navController,
            startDestination = "root",
            userSwipeEnabled = false,
        ) {
            composable("root") {
                RootScreen(
                    state = state,
                    onRunConfirmed = { startRun() },
                    onOpenManager = { openSuManager() },
                    onPickSuManager = { showSuManagerDialog = true },
                    onOpenMenu = { showMenuDialog = true },
                    onOpenLog = { navController.navigate("log") },
                    onExpertModeChange = { checked ->
                        state.expertMode = checked
                        prefs().edit().putBoolean(PREF_EXPERT_MODE, checked).apply()
                    },
                    onAutorunChange = { checked ->
                        state.autorun = checked
                        persistBootSettings(autorun = checked)
                        setBootReceiverEnabled(checked)
                    },
                    onAutoRebootChange = { checked ->
                        state.autoReboot = checked
                        persistBootSettings(autoSoftReboot = checked)
                    },
                    onModulesChange = { checked -> applyModuleState(checked) },
                    onOpenAbout = { navController.navigate("about") },
                )
            }
            composable("log") {
                LogScreen(
                    lines = if (state.logLines.size > 1) state.logLines else state.lastRunLines,
                    onOpenMenu = { navController.navigate("logMenu") },
                )
            }
            composable("logMenu") {
                LogMenuScreen(
                    lines = if (state.logLines.size > 1) state.logLines else state.lastRunLines,
                    onSave = { saveLogToDownloads() },
                    onExport = { shareLogText() },
                )
            }
            composable("about") {
                AboutScreen(
                    onOpenUrl = { url -> openUrl(url) },
                )
            }
        }
    }

    /**
     * Hand a URL to the browser. The app itself makes no connections - this
     * only starts another app (used by the about page's link buttons).
     */
    private fun openUrl(url: String) {
        startActivity(
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Launch the selected SU-manager app (used by the run screen and the rooted status card). */
    private fun openSuManager() {
        val pkg = state.suManagerPkg
        if (pkg != null) {
            packageManager.getLaunchIntentForPackage(pkg)?.let { intent ->
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
            }
        }
    }

    private fun startRun() {
        state.running = true
        state.failed = false
        state.runStep = 0
        state.logLines = listOf(LogLine(LOG_HEADER, true))
        logBuffer.setLength(0)
        RunLog.reset(this)
        RunLog.append(this, LOG_HEADER)
        logBuffer.append(LOG_HEADER).append('\n')
        prefs().edit().putInt(PREF_LOG_BOOT_COUNT, bootCount()).apply()
        prefs().edit().putBoolean(PREF_LAST_RUN_SUCCESS, false).apply()
        showRunScreen = true
        // The exploit runs in the separate ":jailbreak" process (JailbreakService):
        // ExploitRunner blocks for the whole run, and keeping it out of the UI
        // process means a stalled or dying run can never freeze the watch UI.
        // Progress and log lines come back through the reply Messenger below.
        val intent = Intent(this, JailbreakService::class.java)
            .putExtra(JailbreakService.EXTRA_AUTO_REBOOT, state.autoReboot)
            .putExtra(
                JailbreakService.EXTRA_REPLY,
                Messenger(object : Handler(Looper.getMainLooper()) {
                    override fun handleMessage(m: Message) {
                        when (m.what) {
                            JailbreakService.MSG_LOG -> onReportText(m.data.getString("log") ?: "")
                            JailbreakService.MSG_DONE -> finishRun(m.arg1)
                        }
                    }
                }),
            )
        startService(intent)
    }

    // ---------------------------------------------------------------- exploit

    /** Run result arrived from the :jailbreak process - settle the UI state. */
    private fun finishRun(rc: Int) {
        state.running = false
        val rooted = rc == 0 || RootState.state() == RootState.State.ROOTED
        state.rooted = rooted
        state.hookedNoRoot = !rooted && RootState.hooked()
        state.failed = !rooted && !RootState.hooked()
        // The run screen stays open (its own back/confirm buttons close it).
    }

    // ------------------------------------------------------------------ log

    /**
     * One report chunk arrived from the :jailbreak process (main-looper handler,
     * no runOnUiThread needed). Splits into lines, drives the progress steps and
     * appends the display-worthy lines to the log window.
     */
    private fun onReportText(msg: String) {
        logBuffer.append(msg)
        if (!msg.endsWith("\n")) logBuffer.append('\n')
        msg.split("\n").forEach { line -> driveProgress(line.trim()) }
        msg.split("\n")
            .map { it.trim() }
            .filter { t ->
                when {
                    t.isEmpty() -> false
                    t.matches(Regex("\\d+\\s*([\u2026]|\\.{3})?")) -> false
                    t.contains("hook=") -> false
                    t == "ksud start: SUCCESS" -> false
                    t.contains("ERROR - ") -> false
                    else -> true
                }
            }
            .forEach { t ->
                val stripped = t.replace(Regex("\\+0x[0-9a-fA-F]+$"), "")
                appendLog(stripHeader(stripped))
            }
    }

    private fun driveProgress(t: String) {
        if (t.isEmpty()) return
        when (t) {
            "=== setup ===" -> state.exploitPhase = "setup"
            "=== exploit (patching files) ===" -> state.exploitPhase = "exploit"
            "=== init  ===" -> state.exploitPhase = "init"
            "=== cleanup ===" -> state.exploitPhase = "cleanup"
        }
        // One ring segment per step; only ever advance (lines arrive in
        // order, but poll prints can lag the blob's own /dev/dfp markers).
        val step = when {
            t.startsWith("=== setup") -> 1
            t.startsWith("found ko_target:") -> 2
            t.startsWith("patch: crash_dump64") || t.startsWith("patch: crash_dump32") -> 3
            t.contains("<- dfroot.ko") -> 4
            t.startsWith("Finding symbol offsets") -> 5
            t.contains("<- shellcode") -> 6
            t.startsWith("selfmap shell") -> 7
            t.contains("<- trampoline") -> 8
            t.startsWith("selfmap hook") -> 9
            t.startsWith("Triggering hook") -> 10
            t.startsWith("libc++: loading custom module") -> 11
            t.startsWith("blob: gate") -> 12
            t.startsWith("blob: grandchild execve insmod") -> 13
            t.startsWith("kernel module: launching bootstrap") -> 14
            t.startsWith("bootstrap: loading app preferences file") -> 15
            t.startsWith("bootstrap: cloning zygote env") ||
                t.startsWith("bootstrap: WARNING - clone zygote env failed") -> 16
            t.startsWith("bootstrap: setting partitions ro") ||
                t.startsWith("bootstrap: WARNING - set partitions ro failed") -> 17
            t.startsWith("bootstrap: disabling ksu modules") -> 18
            t.startsWith("bootstrap: starting SU daemon") -> 19
            t == "ksud start: SUCCESS" -> UiState.RUN_STEPS
            else -> 0
        }
        if (step > state.runStep) state.runStep = step
    }

    private fun appendLog(line: String) {
        val isHeader = isHeader(line)
        // The window shows the localized line (same as the old View UI);
        // logBuffer keeps the raw English for sharing. The separate run process
        // persists every report chunk immediately, including lines hidden here.
        state.logLines = state.logLines + LogLine(localizeLogLine(line), isHeader)
    }

    private fun stripHeader(t: String): String {
        val m = Regex("^===\\s*(.*?)\\s*===$").find(t) ?: return t
        return m.groupValues[1].uppercase().let {
            if (it == "EXPLOIT (PATCHING FILES)") "PATCHING" else it
        }
    }

    private fun isHeader(line: String): Boolean =
        line == "SETUP" || line == "PATCHING" || line == "EXPLOIT (PATCHING FILES)" ||
            line == "INIT" || line == "CLEANUP" || line.startsWith("EXPLOIT FAILED") ||
            line == "SYSTEM"

    private fun localizeLogLine(line: String): String {
        // Parity with old styleLogLine: headers pass through, everything else
        // is localized by key: value or exact string.
        return LocalizedLogLines.localize(this, line)
    }

    private fun bootCount(): Int =
        try {
            Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT)
        } catch (e: Exception) {
            -1
        }

    private fun restoreLastLog() {
        val f = lastLogFile ?: return
        if (!f.exists()) return
        val savedBoot = prefs().getInt(PREF_LOG_BOOT_COUNT, -1)
        if (savedBoot != bootCount()) {
            try {
                RunLog.append(this, "=== log preserved from a previous boot (device restarted mid-run) ===")
            } catch (e: Exception) {
                Log.e(TAG, "append preserved marker failed", e)
            }
            prefs().edit()
                .putInt(PREF_LOG_BOOT_COUNT, bootCount())
                .putBoolean(PREF_LAST_RUN_SUCCESS, false)
                .apply()
        }
        try {
            val normalized = readLastLog()
            appendLog(LOG_HEADER)
            normalized.split("\n").forEach { line ->
                val t = line.trim()
                if (t.isEmpty() || t == "LAST RUN" || t == "EXPLOIT SUCCESS" ||
                    t == LOG_HEADER && state.logLines.isNotEmpty()
                ) return@forEach
                appendLog(t)
            }
        } catch (e: Exception) {
            Log.e(TAG, "read last log failed", e)
        }
    }

    private fun readLastLog(): String {
        val raw = lastLogFile?.readText()?.trim().orEmpty()
        return Regex("(===\\s*exploit\\s+(?:success|failed[^=]*)\\s*===)")
            .replace(raw) { m -> m.value.lowercase() }
    }

    /**
     * The persisted last_run.log parsed into display lines for the root
     * screen card and the log screen (used when no run is live).
     */
    private fun parseLastRunLog(): List<LogLine> {
        val f = lastLogFile ?: return emptyList()
        if (!f.exists()) return emptyList()
        return try {
            readLastLog().split("\n").mapNotNull { line ->
                val t = line.trim()
                when {
                    t.isEmpty() || t == "LAST RUN" || t == "EXPLOIT SUCCESS" -> null
                    else -> LogLine(t, isHeader(t))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "parse last log failed", e)
            emptyList()
        }
    }

    private fun saveLogToDownloads() {
        val log = if (logBuffer.isNotEmpty()) logBuffer.toString() else readLastLog()
        if (log.isBlank()) return
        try {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, "dirtyfrag_log.txt")
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain")
            }
            val uri = contentResolver.insert(
                android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
            ) ?: return
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(log.toByteArray(Charsets.UTF_8))
            }
            startActivity(Intent(DownloadManager_ACTION_VIEW_DOWNLOADS))
        } catch (e: Exception) {
            Log.e(TAG, "save log failed", e)
        }
    }

    private fun shareLogText() {
        val log = if (logBuffer.isNotEmpty()) logBuffer.toString() else readLastLog()
        if (log.isBlank()) return
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "dirtyfrag_log.txt")
                putExtra(Intent.EXTRA_TEXT, log)
            }
            startActivity(Intent.createChooser(send, getString(R.string.share_log)))
        } catch (e: Exception) {
            Log.e(TAG, "share log failed", e)
        }
    }

    // ------------------------------------------------------------------ prefs

    private fun prefs() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun loadPrefs() {
        val sp = prefs()
        state.expertMode = sp.getBoolean(PREF_EXPERT_MODE, false)
        state.autoReboot = sp.getBoolean(PREF_AUTO_SOFT_REBOOT, false)
        state.autorun = if (sp.contains(PREF_AUTORUN)) {
            sp.getBoolean(PREF_AUTORUN, false)
        } else {
            sp.getBoolean(PREF_AUTORUN_LEGACY, false)
        }
        state.modulesEnabled = !deCtx!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("disable_modules", false)
        state.running = false
        persistBootSettings(autorun = state.autorun, autoSoftReboot = state.autoReboot)
        setBootReceiverEnabled(state.autorun)
        state.bootReceiverEnabled = isBootReceiverEnabled()
        restoreLastLog()
        restoreStatus()
    }

    private fun persistBootSettings(
        autorun: Boolean? = null,
        autoSoftReboot: Boolean? = null,
    ) {
        val ce = prefs().edit()
        val de = deCtx!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        autorun?.let {
            ce.putBoolean(PREF_AUTORUN, it)
            de.putBoolean(PREF_AUTORUN, it)
        }
        autoSoftReboot?.let {
            ce.putBoolean(PREF_AUTO_SOFT_REBOOT, it)
            de.putBoolean(PREF_AUTO_SOFT_REBOOT, it)
        }
        ce.apply()
        de.apply()
    }

    private fun isBootReceiverEnabled(): Boolean =
        packageManager.getComponentEnabledSetting(ComponentName(this, BootReceiver::class.java)) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    private fun setBootReceiverEnabled(enabled: Boolean) {
        packageManager.setComponentEnabledSetting(
            ComponentName(this, BootReceiver::class.java),
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
        state.bootReceiverEnabled = enabled
    }

    private fun restoreStatus() {
        when (RootState.state()) {
            RootState.State.ROOTED -> {
                state.rooted = true
            }
            RootState.State.HOOKED_NO_ROOT -> {
                state.hookedNoRoot = true
                state.failed = true
            }
            RootState.State.NOT_HOOKED -> {
                // PREF_LAST_RUN_SUCCESS records a past successful run; the
                // root screen reflects it via RootState/StatusCard only.
            }
        }
    }

    private fun applyModuleState(on: Boolean) {
        state.modulesEnabled = on
        val e = deCtx!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (on) e.remove("disable_modules") else e.putBoolean("disable_modules", true)
        e.apply()
    }

    // ------------------------------------------------------------ SU managers

    private fun scanSuManagers(ctx: Context): List<SuManagerEntry> {
        val pm = ctx.packageManager
        val self = ctx.packageName
        val found = mutableListOf<SuManagerEntry>()
        for (ai in pm.getInstalledApplications(0)) {
            if (ai.packageName == self) continue
            val dir = ai.nativeLibraryDir ?: continue
            if (!File(dir, "libksud.so").exists()) continue
            found.add(
                SuManagerEntry(
                    packageName = ai.packageName,
                    label = pm.getApplicationLabel(ai).toString(),
                    icon = try {
                        pm.getApplicationIcon(ai)
                    } catch (e: Exception) {
                        null
                    },
                )
            )
        }
        return found.sortedBy { it.label.lowercase() }
    }

    private fun loadSuManagers() {
        suManagers = scanSuManagers(this)
        val saved = prefs().getString(PREF_SU_MANAGER, null)
        state.suManagerPkg = null
        state.suManagerLabel = null
        state.suManagerIcon = null
        if (saved != null) {
            val match = suManagers.firstOrNull { it.packageName == saved }
            if (match != null) {
                deCtx!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString(PREF_SU_MANAGER, match.packageName).apply()
                state.suManagerPkg = match.packageName
                state.suManagerLabel = match.label
                state.suManagerIcon = match.icon
            } else {
                prefs().edit().remove(PREF_SU_MANAGER).apply()
                deCtx!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().remove(PREF_SU_MANAGER).apply()
            }
        }
    }

    private fun selectSuManager(entry: SuManagerEntry) {
        prefs().edit().putString(PREF_SU_MANAGER, entry.packageName).apply()
        deCtx!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(PREF_SU_MANAGER, entry.packageName).apply()
        state.suManagerPkg = entry.packageName
        state.suManagerLabel = entry.label
        state.suManagerIcon = entry.icon
    }

    private fun ensureQueryAllPackages() {
        if (!hasPackageVisibility()) {
            requestPermissions(arrayOf(android.Manifest.permission.QUERY_ALL_PACKAGES), 1)
        }
    }

    private fun hasPackageVisibility(): Boolean =
        try {
            checkSelfPermission(android.Manifest.permission.QUERY_ALL_PACKAGES) ==
                PackageManager.PERMISSION_GRANTED &&
                packageManager.getInstalledApplications(0).size > 1
        } catch (e: Exception) {
            false
        }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        if (requestCode == 1 && !hasPackageVisibility()) {
            Toast.makeText(this, R.string.query_all_packages_denied, Toast.LENGTH_LONG).show()
        }
    }

    // ------------------------------------------------------------------ misc

    companion object {
        private const val TAG = "dfroot"
        private const val PREFS = "dfroot"
        private const val PREF_SOFT_REBOOT = "soft_reboot"
        private const val PREF_SU_MANAGER = "su_manager"
        private const val PREF_EXPERT_MODE = "expert_mode"
        private const val PREF_AUTO_SOFT_REBOOT = "auto_soft_reboot"
        private const val PREF_AUTORUN = "autorun"
        private const val PREF_AUTORUN_LEGACY = "autorun_expert_hint"
        private const val PREF_LAST_RUN_SUCCESS = "last_run_success"
        private const val PREF_LOG_BOOT_COUNT = "log_boot_count"
        private const val LOG_HEADER = "SYSTEM"
        private val DownloadManager_ACTION_VIEW_DOWNLOADS =
            "android.app.DownloadManager.ACTION_VIEW_DOWNLOADS"
    }
}
