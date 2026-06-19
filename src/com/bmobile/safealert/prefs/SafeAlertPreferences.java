package com.bmobile.safealert.prefs;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.bmobile.safealert.R;

public final class SafeAlertPreferences {
    public static final String PREF_SHAKE = "safealert_shake_enabled";
    public static final String PREF_SHAKE_SENSITIVITY = "safealert_shake_sensitivity";
    public static final String PREF_SMS = "safealert_sms_enabled";
    public static final String PREF_SIREN = "safealert_siren_enabled";
    public static final String PREF_CALL = "safealert_call_enabled";
    public static final String PREF_GOOGLE_MAPS = "safealert_use_google_maps_links";

    /** Acceleration threshold bounds (m/s² above gravity). Lower = easier to trigger. */
    private static final float THRESHOLD_MIN = 4.0f;
    private static final float THRESHOLD_MAX = 15.0f;
    /** Default matches legacy config_safealert.xml value of 10.2. */
    private static final int SENSITIVITY_DEFAULT = 70;

    private SafeAlertPreferences() {}

    public static SharedPreferences prefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    public static boolean isShakeEnabled(Context context) {
        return prefs(context).getBoolean(PREF_SHAKE, false);
    }

    public static boolean isSmsEnabled(Context context) {
        return prefs(context).getBoolean(PREF_SMS, false);
    }

    public static boolean isSirenEnabled(Context context) {
        return prefs(context).getBoolean(PREF_SIREN, false);
    }

    public static boolean isCallEnabled(Context context) {
        return prefs(context).getBoolean(PREF_CALL, false);
    }

    public static boolean isGoogleMapsLinksEnabled(Context context) {
        boolean defaultValue = context.getResources().getBoolean(
                R.bool.safealert_use_google_maps_links_default);
        return prefs(context).getBoolean(PREF_GOOGLE_MAPS, defaultValue);
    }

    public static void setShakeEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(PREF_SHAKE, enabled).commit();
    }

    public static String getEmergencyNumber(Context context) {
        return context.getResources().getString(R.string.safealert_emergency_number);
    }

    public static int getShakeSensitivity(Context context) {
        return prefs(context).getInt(PREF_SHAKE_SENSITIVITY, SENSITIVITY_DEFAULT);
    }

    public static void setShakeSensitivity(Context context, int sensitivity) {
        int clamped = Math.max(0, Math.min(100, sensitivity));
        prefs(context).edit().putInt(PREF_SHAKE_SENSITIVITY, clamped).commit();
    }

    public static float getShakeThreshold(Context context) {
        final SharedPreferences prefs = prefs(context);
        if (!prefs.contains(PREF_SHAKE_SENSITIVITY)) {
            return Float.parseFloat(
                    context.getResources().getString(R.string.safealert_shake_threshold));
        }
        final int sensitivity = getShakeSensitivity(context);
        return THRESHOLD_MAX - (sensitivity / 100f) * (THRESHOLD_MAX - THRESHOLD_MIN);
    }

    public static String getShakeSensitivityLabel(Context context) {
        final int sensitivity = getShakeSensitivity(context);
        if (sensitivity >= 76) {
            return context.getString(R.string.safealert_shake_sensitivity_very);
        }
        if (sensitivity >= 51) {
            return context.getString(R.string.safealert_shake_sensitivity_sensitive);
        }
        if (sensitivity >= 26) {
            return context.getString(R.string.safealert_shake_sensitivity_medium);
        }
        return context.getString(R.string.safealert_shake_sensitivity_less);
    }
}
