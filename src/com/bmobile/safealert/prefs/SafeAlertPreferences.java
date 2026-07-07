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
    public static final String PREF_SOS_MODE = "safealert_sos_mode";

    public static final String SOS_MODE_FULL = "full";
    public static final String SOS_MODE_SIREN = "siren";
    public static final String SOS_MODE_SMS = "sms";
    public static final String SOS_MODE_OFF = "off";
    public static final String SOS_MODE_CUSTOM = "custom";

    /**
     * Linear-acceleration peak threshold (m/s²). Lower = easier to trigger.
     * Mapped from the sensitivity seek bar; tuned for the gravity-filtered detector.
     */
    private static final float THRESHOLD_MIN = 2.2f;
    private static final float THRESHOLD_MAX = 9.5f;
    /** Default: sensitive enough for SOS, still resistant to pocket bumps (2 peaks). */
    private static final int SENSITIVITY_DEFAULT = 78;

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

    public static void setSmsEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(PREF_SMS, enabled).commit();
    }

    public static void setSirenEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(PREF_SIREN, enabled).commit();
    }

    public static void setCallEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(PREF_CALL, enabled).commit();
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

    /** Applies a preset locally (SharedPreferences only). */
    public static void applySosModeLocal(Context context, String mode) {
        SharedPreferences.Editor editor = prefs(context).edit();
        editor.putString(PREF_SOS_MODE, mode);
        editor.putBoolean(PREF_SHAKE, true);
        if (SOS_MODE_FULL.equals(mode)) {
            editor.putBoolean(PREF_SMS, true);
            editor.putBoolean(PREF_SIREN, true);
        } else if (SOS_MODE_SIREN.equals(mode)) {
            editor.putBoolean(PREF_SMS, false);
            editor.putBoolean(PREF_SIREN, true);
        } else if (SOS_MODE_SMS.equals(mode)) {
            editor.putBoolean(PREF_SMS, true);
            editor.putBoolean(PREF_SIREN, false);
        }
        editor.commit();
    }

    /** Applies a preset and syncs LineageSettings.Secure for QS / cross-process consumers. */
    public static void applySosMode(Context context, String mode) {
        SafeAlertModeController.setMode(context, SafeAlertModeController.qsModeFromString(mode));
    }

    public static void applyOffMode(Context context) {
        prefs(context).edit()
                .putString(PREF_SOS_MODE, SOS_MODE_OFF)
                .putBoolean(PREF_SHAKE, false)
                .putBoolean(PREF_SMS, false)
                .putBoolean(PREF_SIREN, false)
                .commit();
    }

    public static String inferSosMode(Context context) {
        if (!isShakeEnabled(context)) {
            return SOS_MODE_OFF;
        }
        boolean sms = isSmsEnabled(context);
        boolean siren = isSirenEnabled(context);
        if (sms && siren) {
            return SOS_MODE_FULL;
        }
        if (!sms && siren) {
            return SOS_MODE_SIREN;
        }
        if (sms) {
            return SOS_MODE_SMS;
        }
        return SOS_MODE_CUSTOM;
    }

    public static void syncSosModeFromToggles(Context context) {
        String mode = inferSosMode(context);
        prefs(context).edit().putString(PREF_SOS_MODE, mode).apply();
        // Keep QS icon in sync without overwriting toggles (setMode is for SOS page / QS only).
        SafeAlertModeController.mirrorInferredPresetToSecure(context);
    }

    public static String getSosModeLabel(Context context) {
        String mode = inferSosMode(context);
        if (SOS_MODE_OFF.equals(mode) || !isShakeEnabled(context)) {
            return context.getString(R.string.safealert_mode_off_title);
        }
        if (SOS_MODE_FULL.equals(mode)) {
            return context.getString(R.string.safealert_mode_full_title);
        }
        if (SOS_MODE_SMS.equals(mode)) {
            return context.getString(R.string.safealert_mode_sms_title);
        }
        return context.getString(R.string.safealert_mode_custom_title);
    }

    public static float getShakeThreshold(Context context) {
        return peakThresholdForSensitivity(getShakeSensitivity(context));
    }

    /**
     * Peaks required within the shake window. More sensitive presets use 2 firm shakes;
     * lower sensitivity uses 3 to reduce accidental triggers.
     */
    public static int getShakePeakCount(Context context) {
        return getShakeSensitivity(context) >= 45 ? 2 : 3;
    }

    public static long getShakePatternWindowMs(Context context) {
        return getShakeSensitivity(context) >= 70 ? 900L : 750L;
    }

    private static float peakThresholdForSensitivity(int sensitivity) {
        final int clamped = Math.max(0, Math.min(100, sensitivity));
        return THRESHOLD_MAX - (clamped / 100f) * (THRESHOLD_MAX - THRESHOLD_MIN);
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
