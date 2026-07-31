package com.bmobile.safealert;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.bmobile.safealert.alert.SafeAlertAlerterHelper;
import com.bmobile.safealert.alert.SafeAlertHelper;

/** Handles Stop alert from the system-wide SafeAlert banner. */
public final class SafeAlertAlerterActionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        if (!SafeAlertAlerterHelper.ACTION_STOP_ALERT.equals(intent.getAction())) {
            return;
        }
        SafeAlertHelper.stopAlert(context);
        SafeAlertAlerterHelper.hideSirenActive(context);
    }
}
