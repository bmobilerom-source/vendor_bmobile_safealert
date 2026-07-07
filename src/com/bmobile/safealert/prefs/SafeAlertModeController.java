package com.bmobile.safealert.prefs;

import android.content.Context;
import android.util.Log;

import lineageos.providers.LineageSettings;

/** Cross-process SOS mode: LineageSettings.Secure ↔ local toggles ↔ shake service. */
public final class SafeAlertModeController {

    private static final String TAG = "SafeAlertModeController";

    public static final int QS_MODE_OFF = 0;
    public static final int QS_MODE_SMS = 1;
    public static final int QS_MODE_FULL = 2;

    /** Secure key unset — infer from legacy SharedPreferences toggles. */
    private static final int QS_MODE_UNSET = -1;

    private static volatile boolean sApplying;
    private static volatile int sLastSyncedSecure = QS_MODE_UNSET;

    private SafeAlertModeController() {}

    public static int getMode(Context context) {
        final int fromPrefs = qsModeFromString(SafeAlertPreferences.inferSosMode(context));
        if (sLastSyncedSecure != QS_MODE_UNSET && prefsMatchQsMode(context, sLastSyncedSecure)) {
            return sLastSyncedSecure;
        }
        final int stored = LineageSettings.Secure.getInt(
                context.getContentResolver(),
                LineageSettings.Secure.SAFEALERT_SOS_MODE,
                QS_MODE_UNSET);
        if (stored == QS_MODE_UNSET) {
            return fromPrefs;
        }
        final int clamped = clampQsMode(stored);
        if (prefsMatchQsMode(context, clamped)) {
            return clamped;
        }
        // Secure stale or write failed — local toggles from SOS page / dev settings win.
        return fromPrefs;
    }

    /** Prime sync state when EmergencyInfo starts observing (avoids stale Secure re-applying). */
    public static void initSyncState(Context context) {
        sLastSyncedSecure = LineageSettings.Secure.getInt(
                context.getContentResolver(),
                LineageSettings.Secure.SAFEALERT_SOS_MODE,
                QS_MODE_UNSET);
    }

    /** Explicit preset from SOS page — writes Secure, applies toggles, syncs QS. */
    public static void setMode(Context context, int qsMode) {
        int clamped = clampQsMode(qsMode);
        sApplying = true;
        try {
            applyPrefsFromQsMode(context, clamped);
            sLastSyncedSecure = clamped;
            putSecureMode(context, clamped);
            applyModeEffects(context);
        } finally {
            sApplying = false;
        }
        SafeAlertModeContentObserver.notifyModeChanged();
    }

    /**
     * Mirror inferred Off / SMS / Full preset to Secure so the QS tile stays in sync when
     * developer toggles change. Custom and legacy siren-only combos are not mirrored.
     */
    public static void mirrorInferredPresetToSecure(Context context) {
        String mode = SafeAlertPreferences.inferSosMode(context);
        if (SafeAlertPreferences.SOS_MODE_CUSTOM.equals(mode)
                || SafeAlertPreferences.SOS_MODE_SIREN.equals(mode)) {
            return;
        }
        int qsMode = qsModeFromString(mode);
        if (LineageSettings.Secure.getInt(
                context.getContentResolver(),
                LineageSettings.Secure.SAFEALERT_SOS_MODE,
                QS_MODE_UNSET) == qsMode) {
            return;
        }
        sApplying = true;
        try {
            sLastSyncedSecure = qsMode;
            if (putSecureMode(context, qsMode)) {
                Log.d(TAG, "Mirrored SOS mode to Secure: " + qsMode);
            }
            applyModeEffects(context);
        } finally {
            sApplying = false;
        }
        SafeAlertModeContentObserver.notifyModeChanged();
    }

    /** Called when Secure changes from another process (e.g. QS tile). */
    public static void syncFromSecureSetting(Context context) {
        if (sApplying) {
            return;
        }
        int qsMode = LineageSettings.Secure.getInt(
                context.getContentResolver(),
                LineageSettings.Secure.SAFEALERT_SOS_MODE,
                QS_MODE_UNSET);
        if (qsMode == QS_MODE_UNSET) {
            sLastSyncedSecure = qsModeFromString(SafeAlertPreferences.inferSosMode(context));
            applyModeEffects(context);
            SafeAlertModeContentObserver.notifyModeChanged();
            return;
        }
        qsMode = clampQsMode(qsMode);
        if (qsMode == sLastSyncedSecure && prefsMatchQsMode(context, qsMode)) {
            applyModeEffects(context);
            SafeAlertModeContentObserver.notifyModeChanged();
            return;
        }
        sApplying = true;
        try {
            if (!prefsMatchQsMode(context, qsMode)) {
                applyPrefsFromQsMode(context, qsMode);
            }
            sLastSyncedSecure = qsMode;
            applyModeEffects(context);
        } finally {
            sApplying = false;
        }
        SafeAlertModeContentObserver.notifyModeChanged();
    }

    public static void applyModeEffects(Context context) {
        SafeAlertModeContentObserver.ensureObserving(context);
        if (SafeAlertPreferences.isShakeEnabled(context)) {
            com.bmobile.safealert.service.ShakeSosService.reloadSettings(context);
        } else {
            com.bmobile.safealert.service.ShakeSosService.stopMonitoring(context);
        }
    }

    /**
     * Entry point when SystemUI updates {@link LineageSettings.Secure#SAFEALERT_SOS_MODE}
     * from the QS tile — applies prefs and (re)starts shake monitoring.
     */
    public static void ensureMonitoringFromQs(Context context) {
        SafeAlertModeContentObserver.ensureObserving(context);
        syncFromSecureSetting(context);
    }

    public static String stringModeFromQs(int qsMode) {
        switch (clampQsMode(qsMode)) {
            case QS_MODE_SMS:
                return SafeAlertPreferences.SOS_MODE_SMS;
            case QS_MODE_FULL:
                return SafeAlertPreferences.SOS_MODE_FULL;
            case QS_MODE_OFF:
            default:
                return SafeAlertPreferences.SOS_MODE_OFF;
        }
    }

    public static int qsModeFromString(String mode) {
        if (SafeAlertPreferences.SOS_MODE_FULL.equals(mode)) {
            return QS_MODE_FULL;
        }
        if (SafeAlertPreferences.SOS_MODE_SMS.equals(mode)) {
            return QS_MODE_SMS;
        }
        if (SafeAlertPreferences.SOS_MODE_OFF.equals(mode)) {
            return QS_MODE_OFF;
        }
        if (SafeAlertPreferences.SOS_MODE_SIREN.equals(mode)) {
            return QS_MODE_FULL;
        }
        return QS_MODE_OFF;
    }

    private static boolean prefsMatchQsMode(Context context, int qsMode) {
        boolean shake = SafeAlertPreferences.isShakeEnabled(context);
        boolean sms = SafeAlertPreferences.isSmsEnabled(context);
        boolean siren = SafeAlertPreferences.isSirenEnabled(context);
        switch (qsMode) {
            case QS_MODE_FULL:
                return shake && sms && siren;
            case QS_MODE_SMS:
                return shake && sms && !siren;
            case QS_MODE_OFF:
                return !shake && !sms && !siren;
            default:
                return false;
        }
    }

    private static void applyPrefsFromQsMode(Context context, int qsMode) {
        switch (qsMode) {
            case QS_MODE_FULL:
                SafeAlertPreferences.applySosModeLocal(context, SafeAlertPreferences.SOS_MODE_FULL);
                break;
            case QS_MODE_SMS:
                SafeAlertPreferences.applySosModeLocal(context, SafeAlertPreferences.SOS_MODE_SMS);
                break;
            case QS_MODE_OFF:
            default:
                SafeAlertPreferences.applyOffMode(context);
                break;
        }
    }

    private static int clampQsMode(int qsMode) {
        if (qsMode < QS_MODE_OFF || qsMode > QS_MODE_FULL) {
            return QS_MODE_OFF;
        }
        return qsMode;
    }

    /** Writes Secure when privileged; local prefs still apply if this returns false. */
    private static boolean putSecureMode(Context context, int qsMode) {
        try {
            return LineageSettings.Secure.putInt(
                    context.getContentResolver(),
                    LineageSettings.Secure.SAFEALERT_SOS_MODE,
                    qsMode);
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot write SAFEALERT_SOS_MODE — needs "
                    + "lineageos.permission.WRITE_SECURE_SETTINGS", e);
            return false;
        } catch (RuntimeException e) {
            if (e.getCause() instanceof SecurityException) {
                Log.w(TAG, "Cannot write SAFEALERT_SOS_MODE — needs "
                        + "lineageos.permission.WRITE_SECURE_SETTINGS", e);
                return false;
            }
            throw e;
        }
    }
}
