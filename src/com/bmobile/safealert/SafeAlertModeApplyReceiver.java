package com.bmobile.safealert;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.bmobile.safealert.prefs.SafeAlertModeController;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Wakes EmergencyInfo when SystemUI (or adb shell testing) changes the SafeAlert QS tile so
 * local prefs and {@link com.bmobile.safealert.service.ShakeSosService} stay in sync.
 */
public class SafeAlertModeApplyReceiver extends BroadcastReceiver {

    private static final String TAG = "SafeAlertModeApply";

    public static final String ACTION_APPLY_FROM_QS =
            "com.bmobile.safealert.action.APPLY_FROM_QS";

    private static final Set<String> ALLOWED_SENDERS = new HashSet<>(Arrays.asList(
            "com.android.systemui",
            "com.android.emergency",
            "com.android.settings",
            "com.android.shell",
            null // implicit / adb without package
    ));

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_APPLY_FROM_QS.equals(intent.getAction())) {
            return;
        }
        String sender = getSendingPackage();
        if (sender != null && !ALLOWED_SENDERS.contains(sender)) {
            Log.w(TAG, "Ignoring APPLY_FROM_QS from " + sender);
            return;
        }
        SafeAlertModeController.ensureMonitoringFromQs(context);
    }
}
