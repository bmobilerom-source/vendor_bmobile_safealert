package com.bmobile.safealert;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.bmobile.safealert.prefs.SafeAlertModeController;

/**
 * Wakes the EmergencyInfo process when SystemUI changes the SafeAlert QS tile so
 * local prefs and {@link com.bmobile.safealert.service.ShakeSosService} stay in sync.
 */
public class SafeAlertModeApplyReceiver extends BroadcastReceiver {

    public static final String ACTION_APPLY_FROM_QS =
            "com.bmobile.safealert.action.APPLY_FROM_QS";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_APPLY_FROM_QS.equals(intent.getAction())) {
            return;
        }
        SafeAlertModeController.ensureMonitoringFromQs(context);
    }
}
