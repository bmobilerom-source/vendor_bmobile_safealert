package com.bmobile.safealert.ui;

import android.content.Context;
import android.content.Intent;

import androidx.appcompat.content.res.AppCompatResources;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.bmobile.safealert.R;

/** Injects SafeAlert into the Emergency information edit screen without an RRO. */
public final class SafeAlertEmergencyUi {

    public static final String PREF_KEY = "safealert_settings";

    private SafeAlertEmergencyUi() {}

    public static void injectEditScreenEntry(PreferenceScreen screen) {
        if (screen == null || screen.findPreference(PREF_KEY) != null) {
            return;
        }
        Context context = screen.getContext();
        Preference pref = new Preference(context);
        pref.setKey(PREF_KEY);
        pref.setTitle(R.string.safealert_title);
        pref.setSummary(R.string.safealert_summary);
        pref.setIcon(AppCompatResources.getDrawable(context, R.drawable.safealert_ic_settings));
        Intent intent = new Intent(SafeAlertSettingsActivity.ACTION_OPEN_SETTINGS);
        intent.setClassName(context.getPackageName(), SafeAlertSettingsActivity.class.getName());
        pref.setIntent(intent);

        Preference footer = screen.findPreference("footer_preference");
        if (footer != null) {
            pref.setOrder(footer.getOrder());
            footer.setOrder(footer.getOrder() + 1);
        }
        screen.addPreference(pref);
    }
}
