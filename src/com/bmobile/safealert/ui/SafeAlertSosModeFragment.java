package com.bmobile.safealert.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.bmobile.safealert.R;
import com.bmobile.safealert.prefs.SafeAlertModeContentObserver;
import com.bmobile.safealert.prefs.SafeAlertModeController;
import com.bmobile.safealert.prefs.SafeAlertModeUiListener;
import com.bmobile.safealert.prefs.SafeAlertPreferences;

/** Preset SOS modes: Off, SMS, Full — synced with QS tile via LineageSettings.Secure. */
public class SafeAlertSosModeFragment extends PreferenceFragmentCompat
        implements SafeAlertModeUiListener {
    private static final String KEY_MODE_OFF = "safealert_mode_off";
    private static final String KEY_MODE_SMS = "safealert_mode_sms";
    private static final String KEY_MODE_FULL = "safealert_mode_full";

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.safealert_sos_modes, rootKey);
        bindModePreference(KEY_MODE_OFF, SafeAlertModeController.QS_MODE_OFF);
        bindModePreference(KEY_MODE_SMS, SafeAlertModeController.QS_MODE_SMS);
        bindModePreference(KEY_MODE_FULL, SafeAlertModeController.QS_MODE_FULL);
        updateModeSummaries();
        SafeAlertAdaptiveCardHelper.apply(getPreferenceScreen());
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SafeAlertAdaptiveCardHelper.tunePreferenceList(this);
    }

    @Override
    public void onResume() {
        super.onResume();
        SafeAlertModeController.syncFromSecureSetting(requireContext());
        SafeAlertModeContentObserver.addUiListener(this);
        updateModeSummaries();
    }

    @Override
    public void onPause() {
        SafeAlertModeContentObserver.removeUiListener(this);
        super.onPause();
    }

    @Override
    public void onSafeAlertModeChanged() {
        if (getActivity() == null) {
            return;
        }
        requireActivity().runOnUiThread(this::updateModeSummaries);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
            int[] grantResults) {
        if (requestCode != SafeAlertSettingsActivity.REQUEST_CORE_PERMISSIONS) {
            return;
        }
        updateModeSummaries();
    }

    private void bindModePreference(String key, int qsMode) {
        Preference preference = findPreference(key);
        if (preference == null) {
            return;
        }
        preference.setOnPreferenceClickListener(p -> {
            if (qsMode != SafeAlertModeController.QS_MODE_OFF && !hasCorePermissions()) {
                if (getActivity() instanceof SafeAlertSettingsActivity) {
                    ((SafeAlertSettingsActivity) getActivity()).requestPermissionsForMode(qsMode);
                } else {
                    requestPermissionsFallback();
                }
                return true;
            }
            applyMode(qsMode);
            return true;
        });
    }

    private void applyMode(int qsMode) {
        SafeAlertModeController.setMode(requireContext(), qsMode);
        updateModeSummaries();
        Toast.makeText(requireContext(), R.string.safealert_mode_applied, Toast.LENGTH_SHORT)
                .show();
    }

    private void updateModeSummaries() {
        int active = SafeAlertModeController.getMode(requireContext());
        String selectedSuffix = getString(R.string.safealert_mode_selected_suffix);
        setModeSummary(KEY_MODE_OFF, R.string.safealert_mode_off_summary,
                active == SafeAlertModeController.QS_MODE_OFF, selectedSuffix);
        setModeSummary(KEY_MODE_SMS, R.string.safealert_mode_sms_summary,
                active == SafeAlertModeController.QS_MODE_SMS, selectedSuffix);
        setModeSummary(KEY_MODE_FULL, R.string.safealert_mode_full_summary,
                active == SafeAlertModeController.QS_MODE_FULL, selectedSuffix);
        SafeAlertAdaptiveCardHelper.apply(getPreferenceScreen());
    }

    private void setModeSummary(String key, int summaryRes, boolean selected, String suffix) {
        Preference preference = findPreference(key);
        if (preference == null) {
            return;
        }
        String summary = getString(summaryRes);
        if (selected) {
            summary += suffix;
        }
        preference.setSummary(summary);
    }

    private boolean hasCorePermissions() {
        if (getActivity() instanceof SafeAlertSettingsActivity) {
            return ((SafeAlertSettingsActivity) getActivity()).hasCorePermissions();
        }
        return false;
    }

    private void requestPermissionsFallback() {
        ActivityCompat.requestPermissions(requireActivity(),
                SafeAlertSettingsActivity.requiredPermissions(),
                SafeAlertSettingsActivity.REQUEST_CORE_PERMISSIONS);
    }
}
