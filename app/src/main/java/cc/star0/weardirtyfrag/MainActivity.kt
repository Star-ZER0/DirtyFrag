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
import androidx.activity.compose.setContent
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
    private var showRunConfirmDialog by mutableStateOf(false)
    private var showLogScreen by mutableStateOf(false)
    private var showRunScreen by mutableStateOf(false)

    override fun attachBaseContext(newBase: android.content.Context) {
        // Keep the old zoom lock: it protects the wearer from a font-scale
        // change mid-session on watch faces that multiply density.
        super.attachBaseContext(ScaleFix.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deCtx = createDeviceProtectedStorageContext()

        lastLogFile = File(deCtx!!.filesDir, "last_run.log")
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

    @androidx.compose.runtime.Composable
    private fun RootNavHost() {
        when {
            showLogScreen -> LogScreen(
                lines = state.logLines,
                onSave = { saveLogToDownloads() },
                onShare = { shareLogText() },
                onBack = { showLogScreen = false },
            )
            showRunScreen -> RunScreen(
                state = state,
                onBack = { showRunScreen = false },
                onOpenManager = {
                    val pkg = state.suManagerPkg
                    if (pkg != null) {
                        packageManager.getLaunchIntentForPackage(pkg)?.let { intent ->
                            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(intent)
                        }
                    }
                },
            )
            else -> RootScreen(
                state = state,
                onRun = { onRunClicked() },
                onPickSuManager = { showSuManagerDialog = true },
                onOpenMenu = { showMenuDialog = true },
                onOpenLog = { showLogScreen = true },
                onExpertModeChange = { checked ->
                    state.expertMode = checked
                    prefs().edit().putBoolean(PREF_EXPERT_MODE, checked).apply()
                },
                onAutorunChange = { checked ->
                    state.autorun = checked
                    prefs().edit().putBoolean(PREF_AUTORUN_EXPERT_HINT, checked).apply()
                },
                onAutoRebootChange = { checked ->
                    state.autoReboot = checked
                    prefs().edit().putBoolean(PREF_AUTO_SOFT_REBOOT, checked).apply()
                },
                onModulesChange = { checked -> applyModuleState(checked) },
                onAdvancedLogChange = { checked ->
                    state.advancedLog = checked
                    prefs().edit().putBoolean(PREF_ADVANCED_LOG, checked).apply()
                },
            )
        }

        SuManagerDialog(
            visible = showSuManagerDialog,
            managers = suManagers,
            selectedPkg = state.suManagerPkg,
            onSelect = { entry ->
                selectSuManager(entry)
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
        RunConfirmDialog(
            visible = showRunConfirmDialog,
            onConfirm = {
                showRunConfirmDialog = false
                startRun()
            },
            onDismiss = { showRunConfirmDialog = false },
        )
    }

    private fun onRunClicked() {
        when {
            state.running -> return
            !state.runArmed -> {
                state.runArmed = true
                showRunConfirmDialog = true
            }
            else -> startRun()
        }
    }

    private fun startRun() {
        state.running = true
        state.runArmed = false
        state.failed = false
        state.runStep = 0
        state.seg1 = 0f
        state.seg2 = 0f
        state.seg1Label = ""
        state.seg2Label = ""
        state.logLines = listOf(LogLine(LOG_HEADER, true))
        logBuffer.setLength(0)
        lastLogFile?.delete()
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
        state.seg2Label = getString(R.string.progress_verified)
        // The run screen stays open (its own back/confirm buttons close it).
    }

    // ------------------------------------------------------------------ log

    /**
     * One report chunk arrived from the :jailbreak process (main-looper handler,
     * no runOnUiThread needed). Splits into lines, drives the progress steps and
     * appends the display-worthy lines to the log window.
     */
    private fun onReportText(msg: String) {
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
            "=== setup ===" -> {
                state.exploitPhase = "setup"; state.runStep = 1; setSeg1(0.05f)
            }
            "=== exploit (patching files) ===" -> {
                state.exploitPhase = "exploit"; setSeg1(0.15f)
            }
            "=== init  ===" -> {
                state.exploitPhase = "init"; setSeg1(0.98f)
            }
            "=== cleanup ===" -> {
                state.exploitPhase = "cleanup"
            }
        }
        when (state.exploitPhase) {
            "setup" -> if (t.startsWith("found ko_target:")) {
                state.runStep = 2
                setSeg1(0.10f)
            }
            "exploit" -> when {
                t.startsWith("patch: crash_dump64") || t.startsWith("patch: crash_dump32") -> {
                    state.runStep = 3
                    setSeg1(0.30f)
                }
                t.contains("<- dfroot.ko") -> {
                    state.runStep = 4
                    setSeg1(0.50f)
                }
                t.startsWith("Finding symbol offsets") -> {
                    state.runStep = 5
                    setSeg1(0.60f)
                }
                t.contains("<- shellcode") -> {
                    state.runStep = 6
                    setSeg1(0.75f)
                }
                t.contains("<- trampoline") -> {
                    state.runStep = 7
                    setSeg1(0.90f)
                }
                t.startsWith("Triggering hook") -> {
                    state.runStep = 8
                    setSeg1(0.95f)
                }
            }
        }
        if (t.startsWith("libc++: loading custom module")) {
            state.runStep = 9
            setSeg1(1f)
        }
        when {
            t.startsWith("kernel module: launching bootstrap") -> {
                state.runStep = 10
                setSeg2(0.14f)
            }
            t.startsWith("bootstrap: loading app preferences file") -> {
                state.runStep = 11
                setSeg2(0.28f)
            }
            t.startsWith("bootstrap: cloning zygote env") ||
                t.startsWith("bootstrap: WARNING - clone zygote env failed") -> {
                state.runStep = 12
                setSeg2(0.42f)
            }
            t.startsWith("bootstrap: setting partitions ro") ||
                t.startsWith("bootstrap: WARNING - set partitions ro failed") -> {
                state.runStep = 13
                setSeg2(0.57f)
            }
            t.startsWith("bootstrap: disabling ksu modules") -> {
                state.runStep = 14
                setSeg2(0.71f)
            }
            t.startsWith("bootstrap: starting SU daemon") -> {
                state.runStep = 15
                setSeg2(0.85f)
            }
            t == "ksud start: SUCCESS" -> {
                state.runStep = UiState.RUN_STEPS
                setSeg1(1f); setSeg2(1f, R.string.progress_verified)
            }
        }
    }

    private fun setSeg1(p: Float) {
        state.seg1 = p.coerceIn(0f, 1f)
        state.seg1Label = getString(R.string.progress_percent, Math.round(state.seg1 * 100))
    }

    private fun setSeg2(p: Float, labelRes: Int = R.string.progress_verification) {
        state.seg2 = p.coerceIn(0f, 1f)
        state.seg2Label = getString(labelRes)
    }
    private fun appendLog(line: String) {
        val isHeader = isHeader(line)
        state.logLines = state.logLines + LogLine(line, isHeader)
        logBuffer.append(line).append('\n')
        saveLog()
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

    private fun saveLog() {
        try {
            lastLogFile?.writeText(logBuffer.toString())
            prefs().edit().putInt(PREF_LOG_BOOT_COUNT, bootCount()).apply()
        } catch (e: Exception) {
            Log.e(TAG, "save log failed", e)
        }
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
                f.appendText("\n=== log preserved from a previous boot (device restarted mid-run) ===\n")
            } catch (e: Exception) {
                Log.e(TAG, "append preserved marker failed", e)
            }
            prefs().edit().putBoolean(PREF_LAST_RUN_SUCCESS, false).apply()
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
        state.autorun = sp.getBoolean(PREF_AUTORUN_EXPERT_HINT, false)
        state.modulesEnabled = !deCtx!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("disable_modules", false)
        state.advancedLog = sp.getBoolean(PREF_ADVANCED_LOG, false)
        state.runArmed = false
        state.running = false
        state.bootReceiverEnabled = isBootReceiverEnabled()
        restoreLastLog()
        restoreStatus()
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
                state.seg1 = 1f
                state.seg1Label = getString(R.string.progress_percent, 100)
                state.seg2 = 1f
                state.seg2Label = getString(R.string.progress_verified)
            }
            RootState.State.HOOKED_NO_ROOT -> {
                state.hookedNoRoot = true
                state.failed = true
                state.seg1 = 1f
                state.seg1Label = getString(R.string.progress_percent, 100)
                state.seg2 = 1f
                state.seg2Label = getString(R.string.progress_no_su)
                state.seg2Failed = true
            }
            RootState.State.NOT_HOOKED -> {
                val lastSuccess = prefs().getBoolean(PREF_LAST_RUN_SUCCESS, false)
                if (lastSuccess) {
                    state.seg1 = 1f
                    state.seg1Label = getString(R.string.progress_percent, 100)
                    state.seg2 = 1f
                    state.seg2Label = getString(R.string.progress_verified)
                }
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
                state.suManagerPkg = match.packageName
                state.suManagerLabel = match.label
                state.suManagerIcon = match.icon
            } else {
                prefs().edit().remove(PREF_SU_MANAGER).apply()
            }
        }
    }

    private fun selectSuManager(entry: SuManagerEntry) {
        prefs().edit().putString(PREF_SU_MANAGER, entry.packageName).apply()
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
        private const val PREF_ADVANCED_LOG = "advanced_log"
        private const val PREF_EXPERT_MODE = "expert_mode"
        private const val PREF_AUTO_SOFT_REBOOT = "auto_soft_reboot"
        private const val PREF_AUTORUN_EXPERT_HINT = "autorun_expert_hint"
        private const val PREF_LAST_RUN_SUCCESS = "last_run_success"
        private const val PREF_LOG_BOOT_COUNT = "log_boot_count"
        private const val LOG_HEADER = "SYSTEM"
        private val DownloadManager_ACTION_VIEW_DOWNLOADS =
            "android.app.DownloadManager.ACTION_VIEW_DOWNLOADS"
    }
}
