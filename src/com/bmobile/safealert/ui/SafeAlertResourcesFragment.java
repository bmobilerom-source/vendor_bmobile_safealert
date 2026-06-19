package com.bmobile.safealert.ui;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceFragmentCompat;

import com.bmobile.safealert.R;

/** Combined helplines, safety tips, survivor/child guides, and attribution. */
public class SafeAlertResourcesFragment extends PreferenceFragmentCompat {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.safealert_resources, rootKey);
        SafeAlertAdaptiveCardHelper.apply(getPreferenceScreen());
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SafeAlertAdaptiveCardHelper.tunePreferenceList(this);
    }
}
