package com.bmobile.safealert.ui;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.app.ActivityCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import org.lineageos.internal.ui.BmobileToast;

import com.bmobile.safealert.R;
import com.bmobile.safealert.prefs.SafeAlertModeContentObserver;
import com.bmobile.safealert.prefs.SafeAlertModeController;
import com.bmobile.safealert.prefs.SafeAlertModeUiListener;

/** Preset SOS modes: Off, Quiet help, Loud help — synced with QS tile. */
public class SafeAlertSosModeFragment extends PreferenceFragmentCompat
        implements SafeAlertModeUiListener {
    private static final String KEY_MODE_OFF = "safealert_mode_off";
    private static final String KEY_MODE_SMS = "safealert_mode_sms";
    private static final String KEY_MODE_FULL = "safealert_mode_full";
    private static final String KEY_KIDS = "safealert_sos_mode_kids";

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.safealert_sos_modes, rootKey);
        Preference kids = findPreference(KEY_KIDS);
        if (kids != null) {
            kids.setIntent(SafeAlertKidsafetyActivity.createIntent(
                    requireContext(), SafeAlertKidsafetyActivity.TAB_KIDS));
        }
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
        BmobileToast.showSuccess(requireContext(), R.string.safealert_mode_applied);
    }

    private void updateModeSummaries() {
        int active = SafeAlertModeController.getMode(requireContext());
        String selectedSuffix = getString(R.string.safealert_mode_selected_suffix);
        setModeRow(KEY_MODE_OFF, R.string.safealert_mode_off_title,
                R.string.safealert_mode_off_summary, R.drawable.safealert_ic_sos_off,
                active == SafeAlertModeController.QS_MODE_OFF, selectedSuffix);
        setModeRow(KEY_MODE_SMS, R.string.safealert_mode_sms_title,
                R.string.safealert_mode_sms_summary, R.drawable.safealert_ic_sos_sms,
                active == SafeAlertModeController.QS_MODE_SMS, selectedSuffix);
        setModeRow(KEY_MODE_FULL, R.string.safealert_mode_full_title,
                R.string.safealert_mode_full_summary, R.drawable.safealert_ic_sos_full,
                active == SafeAlertModeController.QS_MODE_FULL, selectedSuffix);
        SafeAlertAdaptiveCardHelper.apply(getPreferenceScreen());
        // Re-apply custom choice layouts after adaptive pass.
        refreshModeLayouts(active);
    }

    private void refreshModeLayouts(int active) {
        Preference off = findPreference(KEY_MODE_OFF);
        Preference sms = findPreference(KEY_MODE_SMS);
        Preference full = findPreference(KEY_MODE_FULL);
        Preference tip = findPreference("safealert_sos_mode_tip");
        Preference kids = findPreference(KEY_KIDS);
        Preference intro = findPreference("safealert_sos_mode_intro");
        if (off != null) {
            off.setLayoutResource(active == SafeAlertModeController.QS_MODE_OFF
                    ? R.layout.safealert_sos_mode_choice_selected
                    : R.layout.safealert_sos_mode_choice);
        }
        if (sms != null) {
            sms.setLayoutResource(active == SafeAlertModeController.QS_MODE_SMS
                    ? R.layout.safealert_sos_mode_choice_selected
                    : R.layout.safealert_sos_mode_choice);
        }
        if (full != null) {
            full.setLayoutResource(active == SafeAlertModeController.QS_MODE_FULL
                    ? R.layout.safealert_sos_mode_choice_selected
                    : R.layout.safealert_sos_mode_choice);
        }
        if (tip != null) {
            tip.setLayoutResource(R.layout.safealert_sos_mode_tip);
        }
        if (kids != null) {
            kids.setLayoutResource(R.layout.safealert_preference_cta);
        }
        if (intro != null) {
            intro.setLayoutResource(R.layout.safealert_sos_intro);
        }
    }

    private void setModeRow(String key, @StringRes int titleRes, @StringRes int summaryRes,
            @DrawableRes int iconRes, boolean selected, String suffix) {
        Preference preference = findPreference(key);
        if (preference == null) {
            return;
        }
        String title = getString(titleRes);
        String summary = getString(summaryRes);
        if (selected) {
            title = getString(R.string.safealert_mode_selected_title, title);
            summary += suffix;
        }
        preference.setTitle(title);
        preference.setSummary(summary);
        preference.setIcon(iconRes);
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
