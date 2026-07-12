package com.bmobile.safealert.ui;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.bmobile.safealert.R;

/** Secondary SafeAlert page: how it works and guides/helplines. */
public class SafeAlertMoreFragment extends PreferenceFragmentCompat {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.safealert_more, rootKey);
        SafeAlertAdaptiveCardHelper.apply(getPreferenceScreen());
        Preference intro = findPreference("safealert_intro");
        if (intro != null) {
            intro.setLayoutResource(R.layout.safealert_tagline);
        }
        Preference resources = findPreference("safealert_resources");
        if (resources != null) {
            resources.setLayoutResource(R.layout.safealert_preference_action);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SafeAlertAdaptiveCardHelper.tunePreferenceList(this);
    }
}
