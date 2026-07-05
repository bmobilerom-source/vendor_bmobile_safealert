package com.bmobile.safealert.prefs;

/** Notified when {@link LineageSettings.Secure#SAFEALERT_SOS_MODE} changes (e.g. QS tile). */
public interface SafeAlertModeUiListener {
    void onSafeAlertModeChanged();
}
