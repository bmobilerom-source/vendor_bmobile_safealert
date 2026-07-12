package com.bmobile.safealert.ui;

import androidx.preference.PreferenceScreen;

/**
 * Formerly injected SafeAlert / KidSafety into Emergency information edit.
 * Entries were removed from that page by request — open via Settings → Safety &amp; emergency
 * or SafeAlert settings instead.
 */
public final class SafeAlertEmergencyUi {

    public static final String PREF_KEY = "safealert_settings";
    public static final String PREF_KEY_KIDSAFETY = "safealert_kidsafety";

    private SafeAlertEmergencyUi() {}

    /** No-op: Emergency information page no longer lists SafeAlert / KidSafety. */
    public static void injectEditScreenEntry(PreferenceScreen screen) {
        // Intentionally empty.
    }
}
