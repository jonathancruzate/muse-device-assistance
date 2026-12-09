package com.jonathancruzate.metamusedeviceassistance;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restart the bridge after reboot if it was left enabled. Force-stop
 *  still kills everything until a manual relaunch — true for MacroDroid
 *  too, by platform design (report §4.6).
 *
 *  v1.51.0: MY_PACKAGE_REPLACED rides the same path. A self-update
 *  install kills the process (and with it BridgeService); through
 *  v1.50.1 nothing restarted the service afterwards — on 2026-12-08
 *  the v1.50.1 install at 23:49 UTC left the phone silent until a
 *  manual UI start the next hour, because the K_SERVICE_ON flag
 *  stays true across the install and every start path keyed on the
 *  flag being newly set. The package-replaced broadcast is the
 *  platform's own post-install signal: restart the FGS from it,
 *  under the same per-profile rules as boot. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        boolean boot = Intent.ACTION_BOOT_COMPLETED.equals(action);
        boolean replaced = Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
        if (!boot && !replaced) return;
        String why = boot ? "boot" : "package replaced (self-update)";
        if (DeviceProfile.isTv(ctx)) {
            BridgeLog.log(ctx, "BOOT", "tv profile: auto-starting bridge service after " + why);
            try { BridgeService.start(ctx); } catch (Exception e) {
                BridgeLog.log(ctx, "BOOT", "tv auto-start failed: " + e.getMessage());
            }
            return;
        }
        if (DeviceProfile.isDuo(ctx)) {
            // v1.26: the Duo is a station — it comes up armed after
            // reboot like the Shield (the ritual watcher lives in
            // the bridge service).
            BridgeLog.log(ctx, "BOOT", "duo profile: auto-starting bridge service after " + why);
            try { BridgeService.start(ctx); } catch (Exception e) {
                BridgeLog.log(ctx, "BOOT", "duo auto-start failed: " + e.getMessage());
            }
            return;
        }
        if (Store.getBool(ctx, Store.K_SERVICE_ON, false)) {
            BridgeLog.log(ctx, "BOOT", "restarting bridge service after " + why);
            try {
                BridgeService.start(ctx);
            } catch (Exception e) {
                BridgeLog.log(ctx, "BOOT", "restart failed: " + e.getMessage());
            }
        }
    }
}
