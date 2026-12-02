package cc.star0.weardirtyfrag;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.PowerManager;
import android.util.Log;

/**
 * Auto-root on boot. Safety rules learned in the field:
 *  - A failed run disables the receiver; the user re-enables it in the app.
 *  - Soft reboot at boot only ever happens when the user explicitly opted in
 *    on the Autorun card (same as pre-3.2 behaviour).
 *
 * Since upstream 3.2 the exploit binary no longer takes a soft-reboot flag:
 * the LKM execs "bootstrap", which reads soft_reboot / su_manager /
 * disable_modules directly out of the device-encrypted prefs at
 * /data/user_de/0/cc.star0.weardirtyfrag/shared_prefs/dfroot.xml. BootReceiver therefore
 * mirrors the user's choice into that key before starting the run.
 */
public class BootReceiver extends BroadcastReceiver implements IReporter {
    private static final String TAG = "dfroot";

    @Override
    public void report(String msg) {
        Log.i(TAG, msg.trim());
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        // Nothing can take the shellcode's /dev/df mutex a second time (see RootState), so a run
        // started here would only hold a wakelock while it polls nodes that cannot move. Saying
        // "already hooked, skipping" hides the one case a user needs in logcat: a boot that was
        // hooked and never got a root.
        if (RootState.hooked()) {
            Log.i(TAG, "boot: /dev/df present, "
                    + (RootState.suPresent() ? "su present - already rooted this boot"
                                             : "no su appeared - hooked this boot without root")
                    + "; skipping, the hook cannot run twice in one boot");
            return;
        }
        Log.i(TAG, "boot: " + intent.getAction());
        final Context deCtx = context.createDeviceProtectedStorageContext();
        // expert_mode / auto_soft_reboot are stored by the UI in the
        // credential-protected prefs file (MainActivity.prefs()); only the
        // soft_reboot mirror below must live in the device-protected file,
        // because that is what ExploitRunner and the native bootstrap read.
        boolean expert = context.getSharedPreferences("dfroot", Context.MODE_PRIVATE)
                .getBoolean("expert_mode", false);
        if (!expert) {
            Log.i(TAG, "boot: expert mode off - autorun skipped");
            return;
        }
        boolean autoSoftReboot = context.getSharedPreferences("dfroot", Context.MODE_PRIVATE)
                .getBoolean("auto_soft_reboot", false);
        // auto_soft_reboot=true: on success, ksud triggers its OWN soft reboot
        // after late-load completes - so Zygisk/LSPosed modules (which need a
        // fresh Zygote with the module loaded) become active in the same power
        // session. With it off, the exploit still roots the device but nothing
        // reboots. bootstrap reads this from the pref, not from argv.
        // The bootstrap reads su_manager (string) from the device-protected
        // prefs XML; the UI stores the choice in the credential-protected file,
        // so mirror it before handing the DE context to ExploitRunner.
        deCtx.getSharedPreferences("dfroot", Context.MODE_PRIVATE)
                .edit()
                .putString("su_manager", context.getSharedPreferences("dfroot", Context.MODE_PRIVATE)
                        .getString("su_manager", ""))
                .apply();
        deCtx.getSharedPreferences("dfroot", Context.MODE_PRIVATE)
                .edit().putBoolean("soft_reboot", autoSoftReboot).apply();

        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dfroot:boot");
        wl.acquire();
        new Thread(() -> {
            boolean ok = false;
            try {
                int rc = ExploitRunner.run(deCtx, this);
                Log.i(TAG, "boot: exploit rc=" + rc);
                ok = rc == 0;
            } catch (Exception e) {
                Log.e(TAG, "boot: exploit exception", e);
            } finally {
                wl.release();
            }
            if (!ok) {
                Log.i(TAG, "boot: failed - disabling autorun interlock");
                context.getPackageManager().setComponentEnabledSetting(
                        new ComponentName(context, BootReceiver.class),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP);
            }
        }, "dfroot-boot").start();
    }
}