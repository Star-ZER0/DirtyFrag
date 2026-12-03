/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.wear.dirtyfrag

import android.content.Context

/**
 * Log line localization — direct port of MainActivity.localizeLogLine() +
 * localizeFailureReason() from the View UI. English lines from
 * ExploitRunner/JNI are translated for the log window only; RunLog keeps
 * the raw English (sharing and saved files stay English for bug reports).
 */
object LocalizedLogLines {

    fun localize(ctx: Context, line: String): String {
        when (line) {
            "SYSTEM" -> return ctx.getString(R.string.log_system)
            "SETUP" -> return ctx.getString(R.string.log_setup)
            "PATCHING" -> return ctx.getString(R.string.log_patching)
            "INIT" -> return ctx.getString(R.string.log_init)
            "CLEANUP" -> return ctx.getString(R.string.log_cleanup)
            "EXPLOIT SUCCESS" -> return ctx.getString(R.string.log_success)
            "already hooked, skipping" -> return ctx.getString(R.string.log_already_hooked)
            "ERROR: Developer Options → 'Log buffer size' is set to Off." ->
                return ctx.getString(R.string.log_buffer_off)
            "Change it to any other value and retry." ->
                return ctx.getString(R.string.log_buffer_retry)
            "no SU manager selected" -> return ctx.getString(R.string.log_no_manager)
            "patch: DEVICE NOT VULNERABLE" -> return ctx.getString(R.string.log_not_vulnerable)
        }
        if (line.endsWith(" is no longer installed")) {
            val pkg = line.removeSuffix(" is no longer installed")
            return ctx.getString(R.string.log_manager_removed, pkg)
        }
        if (line.startsWith("libksud.so not found in ")) {
            val pkg = line.removePrefix("libksud.so not found in ")
            return ctx.getString(R.string.log_ksud_not_found, pkg)
        }
        val idx = line.indexOf(": ")
        if (idx > 0) {
            val key = line.substring(0, idx)
            val value = line.substring(idx + 2)
            return when (key) {
                "app version" -> ctx.getString(R.string.log_app_version, value)
                "date and time" -> ctx.getString(R.string.log_date_time, value)
                "manufacturer" -> ctx.getString(R.string.log_manufacturer, value)
                "model" -> ctx.getString(R.string.log_model, value)
                "android version" -> ctx.getString(R.string.log_android_version, value)
                "security patch" -> ctx.getString(R.string.log_security_patch, value)
                "kernel version" -> ctx.getString(R.string.log_kernel_version, value)
                "exception" -> ctx.getString(R.string.log_exception, value)
                "EXPLOIT FAILED" ->
                    ctx.getString(R.string.log_failure, localizeFailureReason(ctx, value))
                else -> line
            }
        }
        return line
    }

    private fun localizeFailureReason(ctx: Context, value: String): String = when {
        value.startsWith("READING PREFS FAILED") -> ctx.getString(R.string.log_reason_prefs)
        value.startsWith("DISABLE MODULES FAILED") -> ctx.getString(R.string.log_reason_modules)
        value.startsWith("KSUD NONZERO EXIT") -> ctx.getString(R.string.log_reason_ksud)
        value.startsWith("CHECK LOGCAT & DMESG") -> ctx.getString(R.string.log_reason_check_logs)
        value.startsWith("FAILED TO PATCH FILES") -> ctx.getString(R.string.log_reason_patch)
        else -> value
    }
}
