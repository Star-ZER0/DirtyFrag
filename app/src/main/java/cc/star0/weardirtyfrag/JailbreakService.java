/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.PowerManager;
import android.util.Log;

/**
 * The exploit runs here, in the manifest-declared ":jailbreak" process, not in
 * the UI process: ExploitRunner.run blocks for the whole run (p.waitFor), the
 * 32 KB shellcode staging and the crash_dump spawn storm churn memory, and a
 * run must never be able to freeze or drag down the UI process.
 *
 * Everything reaches the UI through the reply Messenger the caller hands over
 * in the start intent: MSG_LOG per report line (drives progress + the log
 * window), MSG_DONE with the exit rc once the run is over. The service holds a
 * wake lock for the run so the watch cannot doze mid-escalation.
 */
public class JailbreakService extends Service implements IReporter {
    private static final String TAG = "dfroot";
    private static final String PREFS = "dfroot";
    private static final String PREF_SOFT_REBOOT = "soft_reboot";
    private static final String PREF_LAST_RUN_SUCCESS = "last_run_success";

    public static final String EXTRA_REPLY = "reply";
    public static final String EXTRA_AUTO_REBOOT = "auto_reboot";
    public static final int MSG_LOG = 1;
    public static final int MSG_DONE = 2;

    private Messenger reply;
    private PowerManager.WakeLock wakeLock;
    private String lastFailReason = null;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        reply = intent.getParcelableExtra(EXTRA_REPLY, Messenger.class);
        boolean autoReboot = intent.getBooleanExtra(EXTRA_AUTO_REBOOT, false);
        // soft_reboot must land in the DEVICE-PROTECTED prefs file: both
        // ExploitRunner (the ctx it is handed) and the native bootstrap
        // (KSUD_STAGE prefs path) read it from /data/user_de. getSharedPreferences
        // on this service resolves to the credential-protected file, which the
        // run never sees - so mirror it explicitly.
        createDeviceProtectedStorageContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(PREF_SOFT_REBOOT, autoReboot)
                .apply();
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(PREF_LAST_RUN_SUCCESS, false)
                .apply();

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dfroot:jailbreak");
        wakeLock.acquire(5 * 60 * 1000L);
        Log.i(TAG, "jailbreak: run starting");

        new Thread(this::run).start();
        return START_NOT_STICKY;
    }

    private void run() {
        int rc = 2;
        try {
            Context deCtx = createDeviceProtectedStorageContext();
            rc = ExploitRunner.run(deCtx, this);
            Log.i(TAG, "jailbreak: exploit rc=" + rc);
            if (rc != 0) {
                String why = lastFailReason != null ? lastFailReason
                        : rc == 1 ? "ksud nonzero exit"
                        : rc == 2 ? "check logcat & dmesg"
                        : "failed to patch files";
                report("\n=== exploit failed: " + why + " ===\n");
            }
            getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(PREF_LAST_RUN_SUCCESS, rc == 0)
                    .apply();
        } catch (Exception e) {
            Log.e(TAG, "exploit exception", e);
            report("\nexception: " + e + "\n");
        } finally {
            Log.i(TAG, "jailbreak: run done rc=" + rc);
            send(Message.obtain(null, MSG_DONE, rc, 0));
            if (wakeLock != null) wakeLock.release();
            stopSelf();
        }
    }

    @Override
    public void report(String msg) {
        Log.i(TAG, msg.trim());
        int err = msg.indexOf("ERROR - ");
        if (err >= 0) {
            lastFailReason = msg.substring(err + 8).trim();
        }
        send(Message.obtain(null, MSG_LOG, 0, 0, msg));
    }

    private void send(Message m) {
        if (reply == null) return;
        try {
            reply.send(m);
        } catch (Exception e) {
            Log.e(TAG, "reply to UI failed", e);
        }
    }
}
