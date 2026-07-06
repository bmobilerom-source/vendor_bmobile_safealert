package com.bmobile.safealert.prefs;

import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.CopyOnWriteArrayList;

import lineageos.providers.LineageSettings;

/** Watches {@link LineageSettings.Secure#SAFEALERT_SOS_MODE} for QS / cross-process updates. */
public final class SafeAlertModeContentObserver extends ContentObserver {

    private static SafeAlertModeContentObserver sInstance;
    private static final CopyOnWriteArrayList<SafeAlertModeUiListener> sUiListeners =
            new CopyOnWriteArrayList<>();

    private final Context mAppContext;

    private SafeAlertModeContentObserver(Context context) {
        super(new Handler(Looper.getMainLooper()));
        mAppContext = context.getApplicationContext();
    }

    /** Register once per process so QS changes apply even when shake monitoring is off. */
    public static synchronized void ensureObserving(Context context) {
        Context app = context.getApplicationContext();
        if (sInstance != null) {
            SafeAlertModeController.mirrorInferredPresetToSecure(app);
            return;
        }
        SafeAlertModeController.initSyncState(app);
        SafeAlertModeController.mirrorInferredPresetToSecure(app);
        sInstance = new SafeAlertModeContentObserver(app);
        Uri uri = LineageSettings.Secure.getUriFor(LineageSettings.Secure.SAFEALERT_SOS_MODE);
        app.getContentResolver().registerContentObserver(uri, false, sInstance);
        SafeAlertModeController.syncFromSecureSetting(app);
    }

    public static void addUiListener(SafeAlertModeUiListener listener) {
        if (listener != null) {
            sUiListeners.add(listener);
        }
    }

    public static void removeUiListener(SafeAlertModeUiListener listener) {
        sUiListeners.remove(listener);
    }

    /** Refresh open settings screens after in-process preset changes (setMode). */
    public static void notifyModeChanged() {
        for (SafeAlertModeUiListener listener : sUiListeners) {
            listener.onSafeAlertModeChanged();
        }
    }

    @Override
    public void onChange(boolean selfChange) {
        SafeAlertModeController.syncFromSecureSetting(mAppContext);
    }
}
