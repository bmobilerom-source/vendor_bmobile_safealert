package com.bmobile.safealert;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.bmobile.safealert.prefs.SafeAlertModeController;
import com.bmobile.safealert.prefs.SafeAlertModeContentObserver;
import com.bmobile.safealert.prefs.SafeAlertPreferences;
import com.bmobile.safealert.service.ShakeSosService;

/** Restarts shake monitoring after reboot when shake was enabled. */
public class SafeAlertBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)) {
            SafeAlertModeContentObserver.ensureObserving(context);
            SafeAlertModeController.syncFromSecureSetting(context);
            if (SafeAlertPreferences.isShakeEnabled(context)) {
                ShakeSosService.startMonitoring(context);
            }
        }
    }
}
