package com.bmobile.safealert.ui;

import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SeekBarPreference;

import org.lineageos.internal.ui.BmobileToast;
import androidx.preference.SwitchPreferenceCompat;

import com.bmobile.safealert.R;
import com.bmobile.safealert.alert.SafeAlertAlerterHelper;
import com.bmobile.safealert.alert.SafeAlertHelper;
import com.bmobile.safealert.host.EmergencyInfoHostBridge;
import com.bmobile.safealert.location.LocationLinkHelper;
import com.bmobile.safealert.location.SafeAlertLocationFetcher;
import com.bmobile.safealert.prefs.SafeAlertModeContentObserver;
import com.bmobile.safealert.prefs.SafeAlertModeController;
import com.bmobile.safealert.prefs.SafeAlertModeUiListener;
import com.bmobile.safealert.prefs.SafeAlertPreferences;
import com.bmobile.safealert.service.ShakeSosService;

public class SafeAlertPreferenceFragment extends PreferenceFragmentCompat
        implements SafeAlertModeUiListener {
    private static final String PREF_STOP_ALERT = "safealert_stop_alert";
    private static final long SHAKE_SYNC_DEBOUNCE_MS = 400;

    private long mLastShakeSyncElapsed;
    private boolean mPendingShakeEnable;
    private boolean mHasPendingShakeEnable;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.safealert_preferences, rootKey);
        bindStopAlertPreference();
        updateSetupBanner();
        updateStopAlertVisibility();
        bindShakeToggle();
        bindShakeSensitivity();
        bindSmsToggle();
        bindCallToggle();
        bindSirenToggle();
        bindMapsToggle();
        bindKidsafetyPreference();
        bindTestPreference();
        bindCallSummary();
        updateMapsSummary();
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
        refreshAllFromPrefs();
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
        requireActivity().runOnUiThread(this::refreshAllFromPrefs);
    }

    private void refreshAllFromPrefs() {
        updateSetupBanner();
        refreshTriggerTogglesFromPrefs();
        updateStopAlertVisibility();
        updateShakeSensitivityVisibility();
        updateMapsSummary();
        syncShakeService();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
            int[] grantResults) {
        if (requestCode != SafeAlertSettingsActivity.REQUEST_CORE_PERMISSIONS) {
            return;
        }
        if (mHasPendingShakeEnable && hasCorePermissions()) {
            SafeAlertPreferences.setShakeEnabled(requireContext(), mPendingShakeEnable);
            SafeAlertPreferences.syncSosModeFromToggles(requireContext());
            mHasPendingShakeEnable = false;
            refreshTriggerTogglesFromPrefs();
        }
        updateSetupBanner();
        syncShakeService();
        if (!hasCorePermissions()) {
            BmobileToast.showWarning(requireContext(), R.string.safealert_permission_needed);
        }
    }

    private void bindStopAlertPreference() {
        Preference stop = findPreference(PREF_STOP_ALERT);
        if (stop == null) {
            return;
        }
        try {
            stop.setVisible(false);
        } catch (NoSuchMethodError ignored) {
        }
        stop.setOnPreferenceClickListener(p -> {
            SafeAlertHelper.stopAlert(requireContext());
            updateStopAlertVisibility();
            BmobileToast.showSuccess(requireContext(), R.string.safealert_alert_stopped);
            return true;
        });
    }

    private void updateStopAlertVisibility() {
        Preference stop = findPreference(PREF_STOP_ALERT);
        if (stop == null) {
            return;
        }
        boolean playing = SafeAlertHelper.isSirenPlaying();
        try {
            stop.setVisible(playing);
        } catch (NoSuchMethodError ignored) {
            // Older preference backport — hide via preference screen when possible.
        }
        stop.setEnabled(playing);
        SafeAlertAdaptiveCardHelper.apply(getPreferenceScreen());
    }

    private void bindShakeToggle() {
        SwitchPreferenceCompat shake = findPreference(SafeAlertPreferences.PREF_SHAKE);
        if (shake == null) {
            return;
        }
        shake.setOnPreferenceChangeListener((preference, newValue) -> {
            boolean enable = (Boolean) newValue;
            if (enable && !hasCorePermissions()) {
                mPendingShakeEnable = true;
                mHasPendingShakeEnable = true;
                if (!ensurePermissions()) {
                    mHasPendingShakeEnable = false;
                }
                return false;
            }
            if (!enable) {
                SafeAlertHelper.stopAlert(requireContext());
            }
            SafeAlertPreferences.setShakeEnabled(requireContext(), enable);
            SafeAlertPreferences.syncSosModeFromToggles(requireContext());
            SafeAlertModeController.applyModeEffects(requireContext());
            updateSetupBanner();
            updateStopAlertVisibility();
            updateShakeSensitivityVisibility();
            return true;
        });
    }

    private void bindShakeSensitivity() {
        SeekBarPreference sensitivity = findPreference(SafeAlertPreferences.PREF_SHAKE_SENSITIVITY);
        if (sensitivity == null) {
            return;
        }
        updateShakeSensitivitySummary(sensitivity);
        sensitivity.setOnPreferenceChangeListener((preference, newValue) -> {
            if (newValue instanceof Integer) {
                SafeAlertPreferences.setShakeSensitivity(requireContext(), (Integer) newValue);
            }
            updateShakeSensitivitySummary(sensitivity);
            if (SafeAlertPreferences.isShakeEnabled(requireContext())) {
                ShakeSosService.reloadSettings(requireContext());
            }
            return true;
        });
        updateShakeSensitivityVisibility();
    }

    private void updateShakeSensitivitySummary(SeekBarPreference sensitivity) {
        sensitivity.setSummary(getString(
                R.string.safealert_shake_sensitivity_summary,
                SafeAlertPreferences.getShakeSensitivityLabel(requireContext())));
    }

    private void updateShakeSensitivityVisibility() {
        SeekBarPreference sensitivity = findPreference(SafeAlertPreferences.PREF_SHAKE_SENSITIVITY);
        if (sensitivity == null) {
            return;
        }
        boolean shakeEnabled = SafeAlertPreferences.isShakeEnabled(requireContext());
        sensitivity.setVisible(shakeEnabled);
        SafeAlertAdaptiveCardHelper.apply(getPreferenceScreen());
    }

    private void bindSmsToggle() {
        SwitchPreferenceCompat sms = findPreference(SafeAlertPreferences.PREF_SMS);
        if (sms == null) {
            return;
        }
        sms.setOnPreferenceChangeListener((preference, newValue) -> {
            boolean enable = (Boolean) newValue;
            if (enable && !ensurePermissions()) {
                return false;
            }
            SafeAlertPreferences.setSmsEnabled(requireContext(), enable);
            SafeAlertPreferences.syncSosModeFromToggles(requireContext());
            SafeAlertModeController.applyModeEffects(requireContext());
            updateSetupBanner();
            return true;
        });
    }

    private void bindCallToggle() {
        SwitchPreferenceCompat call = findPreference(SafeAlertPreferences.PREF_CALL);
        if (call == null) {
            return;
        }
        call.setOnPreferenceChangeListener((preference, newValue) -> {
            if ((Boolean) newValue && !ensurePermissions()) {
                return false;
            }
            bindCallSummary();
            return true;
        });
    }

    private void bindSirenToggle() {
        SwitchPreferenceCompat siren = findPreference(SafeAlertPreferences.PREF_SIREN);
        if (siren == null) {
            return;
        }
        siren.setOnPreferenceChangeListener((preference, newValue) -> {
            boolean enable = (Boolean) newValue;
            if (!enable) {
                SafeAlertHelper.stopAlert(requireContext());
                updateStopAlertVisibility();
            }
            SafeAlertPreferences.setSirenEnabled(requireContext(), enable);
            SafeAlertPreferences.syncSosModeFromToggles(requireContext());
            SafeAlertModeController.applyModeEffects(requireContext());
            return true;
        });
    }

    private void bindCallSummary() {
        SwitchPreferenceCompat call = findPreference(SafeAlertPreferences.PREF_CALL);
        if (call != null) {
            call.setSummary(getString(R.string.safealert_call_summary,
                    SafeAlertPreferences.getEmergencyNumber(requireContext())));
        }
    }

    private void bindMapsToggle() {
        SwitchPreferenceCompat maps = findPreference(SafeAlertPreferences.PREF_GOOGLE_MAPS);
        if (maps == null) {
            return;
        }
        maps.setOnPreferenceChangeListener((preference, newValue) -> {
            if ((Boolean) newValue && !LocationLinkHelper.isGoogleMapsInstalled(requireContext())) {
                BmobileToast.showError(requireContext(), R.string.safealert_maps_not_installed);
            }
            View root = getView();
            if (root != null) {
                root.post(this::updateMapsSummary);
            } else {
                updateMapsSummary();
            }
            return true;
        });
    }

    private void bindKidsafetyPreference() {
        Preference kidsafety = findPreference("safealert_kidsafety");
        if (kidsafety == null) {
            return;
        }
        kidsafety.setIntent(SafeAlertKidsafetyActivity.createIntent(requireContext()));
    }

    private void updateMapsSummary() {
        SwitchPreferenceCompat maps = findPreference(SafeAlertPreferences.PREF_GOOGLE_MAPS);
        if (maps == null) {
            return;
        }
        maps.setSummary(LocationLinkHelper.getLinkTypeSummary(requireContext()) + "\n"
                + LocationLinkHelper.getExampleLinkSummary(requireContext()));
    }

    private void bindTestPreference() {
        Preference test = findPreference("safealert_test");
        if (test == null) {
            return;
        }
        test.setOnPreferenceClickListener(preference -> {
            if (SafeAlertHelper.isSirenPlaying()) {
                SafeAlertHelper.stopAlert(requireContext());
                updateStopAlertVisibility();
                BmobileToast.showSuccess(requireContext(), R.string.safealert_alert_stopped);
                return true;
            }
            if (!EmergencyInfoHostBridge.hasEmergencyContacts(requireContext())) {
                SafeAlertAlerterHelper.showSetupIncomplete(requireContext());
                return true;
            }
            if (!ensurePermissions()) {
                return true;
            }
            showTestDialog();
            return true;
        });
    }

    private void showTestDialog() {
        String preview = SafeAlertHelper.buildPreviewMessage(requireContext(), 51.5074, -0.1278);
        String emergencyNumber = SafeAlertPreferences.getEmergencyNumber(requireContext());
        AlertDialog dialog = new AlertDialog.Builder(requireContext(), R.style.Theme_SafeAlert_Dialog)
                .setTitle(R.string.safealert_test_dialog_title)
                .setMessage(getString(R.string.safealert_test_dialog_message, preview))
                .setPositiveButton(R.string.safealert_test_send_sms, (d, w) -> {
                    SafeAlertHelper.triggerTestSms(requireContext());
                    BmobileToast.showSuccess(requireContext(), R.string.safealert_test_sms_sent);
                })
                .setNeutralButton(R.string.safealert_test_siren, null)
                .setNegativeButton(getString(R.string.safealert_test_call, emergencyNumber),
                        (d, w) -> confirmTestCall(emergencyNumber))
                .create();
        dialog.setOnShowListener(d -> {
            SafeAlertTheme.applyDialogTextColors(dialog, requireContext());
            if (dialog.getButton(AlertDialog.BUTTON_NEUTRAL) != null) {
                updateSirenTestButton(dialog.getButton(AlertDialog.BUTTON_NEUTRAL));
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                    if (SafeAlertHelper.isSirenPlaying()) {
                        SafeAlertHelper.stopAlert(requireContext());
                        updateStopAlertVisibility();
                        BmobileToast.showSuccess(requireContext(), R.string.safealert_alert_stopped);
                        updateSirenTestButton(dialog.getButton(AlertDialog.BUTTON_NEUTRAL));
                    } else {
                        SafeAlertHelper.triggerTestSiren(requireContext());
                        updateStopAlertVisibility();
                        updateSirenTestButton(dialog.getButton(AlertDialog.BUTTON_NEUTRAL));
                    }
                });
            }
        });
        dialog.show();
    }

    private void updateSirenTestButton(android.widget.Button button) {
        button.setText(SafeAlertHelper.isSirenPlaying()
                ? R.string.safealert_test_stop_siren
                : R.string.safealert_test_siren);
    }

    private void confirmTestCall(String emergencyNumber) {
        AlertDialog dialog = new AlertDialog.Builder(requireContext(), R.style.Theme_SafeAlert_Dialog)
                .setTitle(R.string.safealert_test_title)
                .setMessage(getString(R.string.safealert_test_call_confirm, emergencyNumber))
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    if (ensurePermissions()) {
                        SafeAlertHelper.triggerTestCall(requireContext());
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.setOnShowListener(d -> SafeAlertTheme.applyDialogTextColors(dialog, requireContext()));
        dialog.show();
    }

    private void updateSetupBanner() {
        Preference banner = findPreference("safealert_setup_banner");
        if (banner == null) {
            return;
        }
        boolean ready = EmergencyInfoHostBridge.isSetupComplete(requireContext())
                && hasCorePermissions();
        boolean locationWarn = ready
                && SafeAlertPreferences.isSmsEnabled(requireContext())
                && !SafeAlertLocationFetcher.hasCachedOrRecentFix(requireContext());
        int titleColor = ContextCompat.getColor(requireContext(),
                ready && !locationWarn
                        ? R.color.safealert_banner_ready
                        : R.color.safealert_banner_incomplete);
        SpannableString title = new SpannableString(getString(R.string.safealert_setup_title));
        title.setSpan(new ForegroundColorSpan(titleColor), 0, title.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        banner.setTitle(title);
        if (!ready) {
            banner.setSummary(getString(R.string.safealert_setup_incomplete));
        } else if (locationWarn) {
            banner.setSummary(getString(R.string.safealert_setup_location_warning));
        } else {
            banner.setSummary(getString(R.string.safealert_setup_ready));
        }
        // Keep custom chip layout after adaptive re-apply.
        banner.setLayoutResource(R.layout.safealert_setup_banner);
        Preference tagline = findPreference("safealert_tagline");
        if (tagline != null) {
            tagline.setLayoutResource(R.layout.safealert_tagline);
        }
        Preference kidsafety = findPreference("safealert_kidsafety");
        if (kidsafety != null) {
            kidsafety.setLayoutResource(R.layout.safealert_preference_cta);
        }
        Preference test = findPreference("safealert_test");
        if (test != null) {
            test.setLayoutResource(R.layout.safealert_preference_action);
        }
        Preference more = findPreference("safealert_more");
        if (more != null) {
            more.setLayoutResource(R.layout.safealert_preference_action);
        }
        SafeAlertAdaptiveCardHelper.apply(getPreferenceScreen());
    }


    private void refreshTriggerTogglesFromPrefs() {
        setSwitchChecked(SafeAlertPreferences.PREF_SHAKE,
                SafeAlertPreferences.isShakeEnabled(requireContext()));
        setSwitchChecked(SafeAlertPreferences.PREF_SMS,
                SafeAlertPreferences.isSmsEnabled(requireContext()));
        setSwitchChecked(SafeAlertPreferences.PREF_SIREN,
                SafeAlertPreferences.isSirenEnabled(requireContext()));
        setSwitchChecked(SafeAlertPreferences.PREF_CALL,
                SafeAlertPreferences.isCallEnabled(requireContext()));
        updateShakeSensitivityVisibility();
    }

    private void setSwitchChecked(String key, boolean checked) {
        SwitchPreferenceCompat toggle = findPreference(key);
        if (toggle != null) {
            toggle.setChecked(checked);
        }
    }

    private void syncShakeService() {
        final long now = SystemClock.elapsedRealtime();
        if (now - mLastShakeSyncElapsed < SHAKE_SYNC_DEBOUNCE_MS) {
            return;
        }
        mLastShakeSyncElapsed = now;
        if (SafeAlertPreferences.isShakeEnabled(requireContext())) {
            ShakeSosService.reloadSettings(requireContext());
        } else {
            ShakeSosService.stopMonitoring(requireContext());
            SafeAlertHelper.stopAlert(requireContext());
        }
    }

    private boolean hasCorePermissions() {
        if (getActivity() instanceof SafeAlertSettingsActivity) {
            return ((SafeAlertSettingsActivity) getActivity()).hasCorePermissions();
        }
        return false;
    }

    private boolean ensurePermissions() {
        if (hasCorePermissions()) {
            return true;
        }
        if (getActivity() instanceof SafeAlertSettingsActivity) {
            SafeAlertSettingsActivity activity = (SafeAlertSettingsActivity) getActivity();
            activity.showPermissionRationale();
            activity.requestNeededPermissionsIfMissing();
        } else {
            ActivityCompat.requestPermissions(requireActivity(),
                    SafeAlertSettingsActivity.requiredPermissions(),
                    SafeAlertSettingsActivity.REQUEST_CORE_PERMISSIONS);
        }
        return false;
    }
}
