package com.bmobile.safealert.alert;

import android.app.BmobileAlerterAction;
import android.app.BmobileAlerterRequest;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import android.util.Log;

import com.bmobile.safealert.R;
import com.bmobile.safealert.SafeAlertAlerterActionReceiver;

import org.lineageos.internal.ui.BmobileAlerter;
import org.lineageos.internal.ui.BmobileToast;

/**
 * Builds SafeAlert-specific system banners with action buttons.
 */
public final class SafeAlertAlerterHelper {

    private static final String TAG = "SafeAlertAlerterHelper";

    public static final String ACTION_STOP_ALERT =
            "com.bmobile.safealert.action.STOP_ALERT_FROM_BANNER";
    public static final String TOKEN_SIREN_ACTIVE = "safealert:siren-active";
    public static final String TOKEN_SOS_TRIGGERED = "safealert:sos-triggered";
    public static final String TOKEN_LOCATION_UNAVAILABLE = "safealert:location-unavailable";
    public static final String TOKEN_BG_LOCATION_DENIED = "safealert:bg-location-denied";

    private static final String EMERGENCY_EDIT_ACTIVITY =
            "com.android.emergency.edit.EditInfoActivity";
    private static final int PI_ADD_CONTACTS = 1;
    private static final int PI_STOP_ALERT = 2;
    private static final int PI_OPEN_LOCATION = 3;

    private SafeAlertAlerterHelper() {
    }

    public static void showSetupIncomplete(Context context) {
        Context app = context.getApplicationContext();
        if (!BmobileAlerter.canShow(app)) {
            Log.e(TAG, "cannot show setup banner — missing SHOW_SYSTEM_ALERT for "
                    + app.getPackageName());
            BmobileToast.showWarning(app, R.string.safealert_setup_incomplete);
            return;
        }
        try {
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
            Intent addContacts = new Intent();
            addContacts.setComponent(new ComponentName(app.getPackageName(), EMERGENCY_EDIT_ACTIVITY));
            addContacts.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent addContactsPi = PendingIntent.getActivity(app, PI_ADD_CONTACTS,
                    addContacts, flags);
            BmobileAlerterAction[] actions = new BmobileAlerterAction[]{
                    new BmobileAlerterAction(
                            app.getString(R.string.safealert_alerter_add_contacts),
                            addContactsPi),
            };
            BmobileAlerter.showWithActions(app,
                    app.getString(R.string.safealert_title),
                    app.getString(R.string.safealert_setup_incomplete),
                    BmobileAlerterRequest.STYLE_WARNING,
                    BmobileAlerterRequest.MAX_DURATION_MS,
                    false,
                    actions);
        } catch (RuntimeException e) {
            Log.e(TAG, "setup banner failed", e);
        }
    }

    public static void showSirenActive(Context context) {
        Context app = context.getApplicationContext();
        if (!BmobileAlerter.canShow(app)) {
            Log.e(TAG, "cannot show siren banner — missing SHOW_SYSTEM_ALERT");
            return;
        }
        try {
            BmobileAlerterAction[] actions = buildStopAlertAction(app);
            BmobileAlerter.showWithActions(app, TOKEN_SIREN_ACTIVE,
                    app.getString(R.string.safealert_title),
                    app.getString(R.string.safealert_alerter_siren_active),
                    BmobileAlerterRequest.STYLE_ERROR,
                    BmobileAlerterRequest.MAX_DURATION_MS,
                    true,
                    actions);
        } catch (RuntimeException e) {
            Log.e(TAG, "siren banner failed", e);
        }
    }

    public static void hideSirenActive(Context context) {
        BmobileAlerter.hide(context.getApplicationContext(), TOKEN_SIREN_ACTIVE);
    }

    public static void showSosTriggered(Context context) {
        Context app = context.getApplicationContext();
        if (!BmobileAlerter.canShow(app)) {
            return;
        }
        try {
            BmobileAlerterAction[] actions = buildStopAlertAction(app);
            BmobileAlerter.showWithActions(app, TOKEN_SOS_TRIGGERED,
                    app.getString(R.string.safealert_title),
                    app.getString(R.string.safealert_alerter_sos_triggered),
                    BmobileAlerterRequest.STYLE_ERROR,
                    BmobileAlerterRequest.MAX_DURATION_MS,
                    true,
                    actions);
        } catch (RuntimeException e) {
            Log.e(TAG, "SOS banner failed", e);
        }
    }

    public static void hideSosTriggered(Context context) {
        BmobileAlerter.hide(context.getApplicationContext(), TOKEN_SOS_TRIGGERED);
    }

    public static void showLocationUnavailable(Context context) {
        Context app = context.getApplicationContext();
        if (!BmobileAlerter.canShow(app)) {
            return;
        }
        try {
            BmobileAlerterAction[] actions = buildOpenLocationAction(app);
            BmobileAlerter.showWithActions(app, TOKEN_LOCATION_UNAVAILABLE,
                    app.getString(R.string.safealert_title),
                    app.getString(R.string.safealert_alerter_location_unavailable),
                    BmobileAlerterRequest.STYLE_WARNING,
                    12_000L,
                    false,
                    actions);
        } catch (RuntimeException e) {
            Log.e(TAG, "Location unavailable banner failed", e);
        }
    }

    public static void hideLocationUnavailable(Context context) {
        BmobileAlerter.hide(context.getApplicationContext(), TOKEN_LOCATION_UNAVAILABLE);
    }

    public static void showBackgroundLocationDenied(Context context) {
        Context app = context.getApplicationContext();
        if (!BmobileAlerter.canShow(app)) {
            return;
        }
        try {
            BmobileAlerterAction[] actions = buildOpenLocationAction(app);
            BmobileAlerter.showWithActions(app, TOKEN_BG_LOCATION_DENIED,
                    app.getString(R.string.safealert_title),
                    app.getString(R.string.safealert_alerter_bg_location_denied),
                    BmobileAlerterRequest.STYLE_WARNING,
                    12_000L,
                    false,
                    actions);
        } catch (RuntimeException e) {
            Log.e(TAG, "Background location banner failed", e);
        }
    }

    public static void hideBackgroundLocationDenied(Context context) {
        BmobileAlerter.hide(context.getApplicationContext(), TOKEN_BG_LOCATION_DENIED);
    }

    private static BmobileAlerterAction[] buildStopAlertAction(Context app) {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent stop = new Intent(ACTION_STOP_ALERT);
        stop.setComponent(new ComponentName(app.getPackageName(),
                SafeAlertAlerterActionReceiver.class.getName()));
        PendingIntent stopPi = PendingIntent.getBroadcast(app, PI_STOP_ALERT, stop, flags);
        return new BmobileAlerterAction[]{
                new BmobileAlerterAction(app.getString(R.string.safealert_alerter_stop), stopPi),
        };
    }

    private static BmobileAlerterAction[] buildOpenLocationAction(Context app) {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent locationSettings = new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        locationSettings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent locationPi = PendingIntent.getActivity(app, PI_OPEN_LOCATION,
                locationSettings, flags);
        return new BmobileAlerterAction[]{
                new BmobileAlerterAction(
                        app.getString(R.string.safealert_alerter_open_location), locationPi),
        };
    }
}
