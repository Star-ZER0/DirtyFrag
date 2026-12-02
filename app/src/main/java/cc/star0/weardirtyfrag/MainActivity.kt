/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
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
import androidx.lifecycle.lifecycleScope
import androidx.core.net.toUri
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
class MainActivity : ComponentActivity(), IReporter {

    private val mainExecutor by lazy { Executors.newSingleThreadExecutor() }

    private var deCtx: Context? = null

    private var state = UiState()

    private val logBuffer = StringBuilder()

    private var lastLogFile: File? = null

    private var lastFailReason: String? = null

    private var suManagers by mutableStateOf(listOf<SuManagerEntry>())
    private var recoveryRows by mutableStateOf(listOf<RecoveryRow>())

    private var showSuManagerDialog by mutableStateOf(false)
    private var showMenuDialog by mutableStateOf(false)
    private var showRecoveryDialog by mutableStateOf(false)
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

        lifecycleScope.launch {
            checkForAppUpdate()
            refreshRecovery()
        }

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
                onShare = { shareLog() },
                onBack = { showLogScreen = false },
            )
            showRunScreen -> RunScreen(state)
            else -> RootScreen(
                state = state,
                onRun = { onRunClicked() },
                onPickSuManager = { showSuManagerDialog = true },
                onOpenMenu = { showMenuDialog = true },
                onShowRecovery = { showRecoveryDialog = true },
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
            onOpenGitHub = { openUrl("https://github.com/mitschud/DirtyFrag") },
            onResetLayout = { },
            onDismiss = { showMenuDialog = false },
        )
        RecoveryDialog(
            visible = showRecoveryDialog,
            rows = recoveryRows,
            writerChecked = state.recoveryArmed,
            writerEnabled = state.expertMode,
            writerLabel = state.recoveryWriterLabel,
            autoChecked = state.recoveryAuto,
            autoEnabled = state.expertMode,
            autoLabel = state.recoveryAutoLabel,
            onWriterChange = { want -> writeDmcFlag(want) },
            onAutoChange = { want ->
                state.recoveryAuto = want
                prefs().edit().putBoolean(PREF_D2_AUTO, want).apply()
            },
            onDismiss = { showRecoveryDialog = false },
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
        state.seg1 = 0f
        state.seg2 = 0f
        state.seg1Label = ""
        state.seg2Label = ""
        state.logLines = listOf(LogLine(LOG_HEADER, true))
        logBuffer.setLength(0)
        lastLogFile?.delete()
        prefs().edit().putBoolean(PREF_LAST_RUN_SUCCESS, false).apply()
        showRunScreen = true
        mainExecutor.execute { runExploit() }
    }

    // ---------------------------------------------------------------- exploit

    private fun runExploit() {
        val sp = prefs()
        sp.edit().putBoolean(PREF_SOFT_REBOOT, state.autoReboot).apply()
        lastFailReason = null
        var rc = 2
        try {
            rc = ExploitRunner.run(deCtx!!, this)
            if (rc != 0) {
                val why = lastFailReason
                    ?: when (rc) {
                        1 -> "ksud nonzero exit"
                        2 -> "check logcat & dmesg"
                        else -> "failed to patch files"
                    }
                report("\n=== exploit failed: $why ===\n")
            }
            sp.edit().putBoolean(PREF_LAST_RUN_SUCCESS, rc == 0).apply()
        } catch (e: Exception) {
            Log.e(TAG, "exploit exception", e)
            report("\nexception: $e\n")
        } finally {
            val runRc = rc
            runOnUiThread {
                state.running = false
                val rooted = runRc == 0 || RootState.state() == RootState.State.ROOTED
                state.rooted = rooted
                state.hookedNoRoot = !rooted && RootState.hooked()
                state.failed = !rooted && !RootState.hooked()
                state.seg2Label = getString(R.string.progress_verified)
                showRunScreen = false
                if (rooted) {
                    mainExecutor.execute { refreshRecovery() }
                }
            }
        }
    }

    // ------------------------------------------------------------------ log

    override fun report(msg: String) {
        Log.i(TAG, msg.trim())
        runOnUiThread {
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
    }

    private fun driveProgress(t: String) {
        if (t.isEmpty()) return
        val err = t.indexOf("ERROR - ")
        if (err >= 0) lastFailReason = t.substring(err + 8).trim()
        when (t) {
            "=== setup ===" -> {
                state.exploitPhase = "setup"; setSeg1(0.05f)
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
            "setup" -> if (t.startsWith("found ko_target:")) setSeg1(0.10f)
            "exploit" -> when {
                t.startsWith("patch: crash_dump64") || t.startsWith("patch: crash_dump32") -> setSeg1(0.30f)
                t.contains("<- dfroot.ko") -> setSeg1(0.50f)
                t.startsWith("Finding symbol offsets") -> setSeg1(0.60f)
                t.contains("<- shellcode") -> setSeg1(0.75f)
                t.contains("<- trampoline") -> setSeg1(0.90f)
                t.startsWith("Triggering hook") -> setSeg1(0.95f)
            }
        }
        if (t.startsWith("libc++: loading custom module")) setSeg1(1f)
        when {
            t.startsWith("kernel module: launching bootstrap") -> setSeg2(0.14f)
            t.startsWith("bootstrap: loading app preferences file") -> setSeg2(0.28f)
            t.startsWith("bootstrap: cloning zygote env") ||
                t.startsWith("bootstrap: WARNING - clone zygote env failed") -> setSeg2(0.42f)
            t.startsWith("bootstrap: setting partitions ro") ||
                t.startsWith("bootstrap: WARNING - set partitions ro failed") -> setSeg2(0.57f)
            t.startsWith("bootstrap: disabling ksu modules") -> setSeg2(0.71f)
            t.startsWith("bootstrap: starting SU daemon") -> setSeg2(0.85f)
            t == "ksud start: SUCCESS" -> {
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

    private fun shareLog() {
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
        state.updateAvailable = false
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
        if (saved != null) {
            val match = suManagers.firstOrNull { it.packageName == saved }
            if (match != null) {
                state.suManagerPkg = match.packageName
                state.suManagerLabel = match.label
            } else {
                prefs().edit().remove(PREF_SU_MANAGER).apply()
            }
        }
    }

    private fun selectSuManager(entry: SuManagerEntry) {
        prefs().edit().putString(PREF_SU_MANAGER, entry.packageName).apply()
        state.suManagerPkg = entry.packageName
        state.suManagerLabel = entry.label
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
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && !hasPackageVisibility()) {
            Toast.makeText(this, R.string.query_all_packages_denied, Toast.LENGTH_LONG).show()
        }
    }

    // --------------------------------------------------------------- recovery

    private fun refreshRecovery() {
        val ctx = deCtx ?: return
        val result = D2Status.read(ctx)
        val sp = prefs()
        val armed = sp.getBoolean(PREF_D2_ARMED, false)
        val canAsk = D2Writer.suPresent() && result.supported
        val vault = if (canAsk) D2Writer.status(ctx) else null
        runOnUiThread {
            state.recoverySupported = result.supported
            state.recoveryDetail = result.detail
            state.recoveryArmed = armed
            state.recoveryVaultOk = vault?.ok == true
            state.recoveryGated = vault?.gated() == true
            recoveryRows = listOf(
                RecoveryRow(R.string.recovery_download, dlRecoveryLabel(result, vault)),
                RecoveryRow(R.string.recovery_lockscreen, yesNo(result.lockscreen)),
                RecoveryRow(R.string.recovery_maintenance, onOff(result.maintenance)),
                RecoveryRow(
                    R.string.recovery_device,
                    getString(
                        if (result.supported) R.string.recovery_supported
                        else R.string.recovery_unsupported
                    ),
                ),
            )
            Log.i(
                TAG,
                "recovery: ${result.detail} | vault: ${vault?.state ?: "none"}"
            )
        }
    }

    private fun writeDmcFlag(toOn: Boolean) {
        val ctx = deCtx ?: return
        prefs().edit().putBoolean(PREF_D2_ARMED, toOn).apply()
        state.recoveryArmed = toOn
        mainExecutor.execute {
            val v = if (toOn) D2Writer.authorize(ctx) else D2Writer.clear(ctx)
            runOnUiThread {
                state.recoveryVaultOk = v.ok
                state.recoveryGated = v.gated()
                Log.i(TAG, "recovery: ${verdictLine(toOn, v)}")
            }
        }
    }

    private fun verdictLine(armed: Boolean, v: D2Writer.Vault): String =
        if (!v.ok) {
            (if (armed) "could not switch on: " else "could not clear: ") + v.state
        } else if (armed) {
            if (v.atCommand == 1) "recovery mode on - download mode authorised"
            else "not authorised (${v.state})"
        } else {
            if (v.atCommand == 0) "recovery mode off - authorisation cleared"
            else "still authorised (${v.state})"
        }

    private fun dlRecoveryLabel(est: D2Status.Result, v: D2Writer.Vault?): String =
        when {
            !est.supported -> getString(R.string.recovery_not_gated)
            v != null && v.ok ->
                getString(if (v.gated()) R.string.recovery_blocked else R.string.recovery_allowed)
            else -> getString(R.string.recovery_unknown)
        }

    private fun yesNo(v: Boolean) = getString(if (v) R.string.recovery_yes else R.string.recovery_no)
    private fun onOff(v: Boolean) = getString(if (v) R.string.recovery_on else R.string.recovery_off)

    // ---------------------------------------------------------------- updates

    private suspend fun checkForAppUpdate() {
        try {
            val url = "https://api.github.com/repos/mitschud/DirtyFrag/releases/latest"
                .toUri()
                .buildUpon()
                .build()
                .toString()
            val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "DirtyFrag")
            if (conn.responseCode != 200) return
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val tag = org.json.JSONObject(body).optString("tag_name")
            if (tag.isEmpty()) return
            val latest = tag.replaceFirst("^[vV]".toRegex(), "").trim()
            val mine = packageManager
                .getPackageInfo(packageName, 0)
                .versionName
            if (!latest.equals(mine, ignoreCase = true)) {
                runOnUiThread { state.updateAvailable = true }
            }
        } catch (e: Exception) {
            Log.i(TAG, "update check failed", e)
        }
    }

    // ------------------------------------------------------------------ misc

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Log.i(TAG, "no browser for $url")
        }
    }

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
        private const val PREF_D2_ARMED = "d2_at_command"
        private const val PREF_D2_AUTO = "d2_auto"
        private const val LOG_HEADER = "SYSTEM"
        private val DownloadManager_ACTION_VIEW_DOWNLOADS =
            "android.app.DownloadManager.ACTION_VIEW_DOWNLOADS"
    }
}
