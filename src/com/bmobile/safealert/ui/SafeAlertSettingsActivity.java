package com.bmobile.safealert.ui;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.bmobile.safealert.R;
import com.bmobile.safealert.prefs.SafeAlertModeContentObserver;
import com.bmobile.safealert.prefs.SafeAlertModeController;

public class SafeAlertSettingsActivity extends AppCompatActivity
        implements PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {
    public static final String ACTION_OPEN_SETTINGS = "com.bmobile.safealert.OPEN_SETTINGS";
    /** Settings dashboard tile action (Safety &amp; emergency → SOS mode). */
    public static final String ACTION_IA_SETTINGS = "com.android.settings.action.IA_SETTINGS";
    /** Opens {@link SafeAlertSosModeFragment} instead of the main toggle screen. */
    public static final String EXTRA_INITIAL_SCREEN = "com.bmobile.safealert.extra.INITIAL_SCREEN";
    public static final String SCREEN_SOS_MODE = "sos_mode";
    private static final String DASHBOARD_ENTRY_SUFFIX = "SafeAlertSettingsEntry";

    /** Shared request code for activity + all SafeAlert preference fragments. */
    public static final int REQUEST_CORE_PERMISSIONS = 2001;
    private static final int REQUEST_BACKGROUND_LOCATION = 2002;

    private static final int PENDING_QS_MODE_UNSET = -1;

    private int mPendingQsMode = PENDING_QS_MODE_UNSET;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SafeAlertTheme.applyActivityTheme(this);
        setContentView(R.layout.safealert_settings_activity);
        Toolbar toolbar = findViewById(R.id.safealert_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.safealert_title);
        }
        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            Fragment current = getSupportFragmentManager().findFragmentById(
                    R.id.safealert_settings_container);
            updateTitleForFragment(current);
        });
        if (savedInstanceState == null) {
            Fragment initial = createInitialFragment();
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.safealert_settings_container, initial)
                    .commit();
            updateTitleForFragment(initial);
        }
        SafeAlertModeContentObserver.ensureObserving(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        SafeAlertModeController.syncFromSecureSetting(this);
    }

    /** SOS page: apply this preset after the user grants core permissions. */
    public void requestPermissionsForMode(int qsMode) {
        mPendingQsMode = qsMode;
        showPermissionRationale();
        requestNeededPermissionsIfMissing();
    }

    @Override
    public boolean onPreferenceStartFragment(PreferenceFragmentCompat caller, Preference pref) {
        final String fragmentName = pref.getFragment();
        if (TextUtils.isEmpty(fragmentName)) {
            return false;
        }
        Fragment fragment = getSupportFragmentManager().getFragmentFactory()
                .instantiate(getClassLoader(), fragmentName);
        fragment.setArguments(pref.getExtras());
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.safealert_settings_container, fragment)
                .addToBackStack(fragmentName)
                .commit();
        if (getSupportActionBar() != null && pref.getTitle() != null) {
            getSupportActionBar().setTitle(pref.getTitle());
        }
        return true;
    }

    @Override
    public boolean onSupportNavigateUp() {
        if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            getSupportFragmentManager().popBackStack();
            Fragment current = getSupportFragmentManager().findFragmentById(
                    R.id.safealert_settings_container);
            updateTitleForFragment(current);
            if (getSupportFragmentManager().getBackStackEntryCount() == 0
                    && getSupportActionBar() != null && current == null) {
                getSupportActionBar().setTitle(R.string.safealert_title);
            }
            return true;
        }
        finish();
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
            int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        Fragment fragment = getSupportFragmentManager().findFragmentById(
                R.id.safealert_settings_container);
        if (fragment != null) {
            fragment.onRequestPermissionsResult(requestCode, permissions, grantResults);
        }
        if (requestCode == REQUEST_CORE_PERMISSIONS && hasCorePermissions()) {
            requestBackgroundLocationIfNeeded();
            if (mPendingQsMode != PENDING_QS_MODE_UNSET) {
                SafeAlertModeController.setMode(this, mPendingQsMode);
                mPendingQsMode = PENDING_QS_MODE_UNSET;
            }
        }
    }

    void requestNeededPermissionsIfMissing() {
        if (hasCorePermissions()) {
            requestBackgroundLocationIfNeeded();
            return;
        }
        ActivityCompat.requestPermissions(this, requiredCorePermissions(), REQUEST_CORE_PERMISSIONS);
    }

    private void requestBackgroundLocationIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return;
        }
        if (ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},
                REQUEST_BACKGROUND_LOCATION);
    }

    boolean hasCorePermissions() {
        for (String permission : requiredCorePermissions()) {
            if (ContextCompat.checkSelfPermission(this, permission)
                    != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    static String[] requiredCorePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return new String[]{
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.CALL_PHONE,
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.POST_NOTIFICATIONS,
            };
        }
        return new String[]{
                Manifest.permission.SEND_SMS,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.ACCESS_FINE_LOCATION,
        };
    }

    static String[] requiredPermissions() {
        return requiredCorePermissions();
    }

    void showPermissionRationale() {
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.Theme_SafeAlert_Dialog)
                .setTitle(R.string.safealert_title)
                .setMessage(R.string.safealert_permission_needed)
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        requestNeededPermissionsIfMissing())
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.setOnShowListener(d -> SafeAlertTheme.applyDialogTextColors(dialog, this));
        dialog.show();
    }

    private Fragment createInitialFragment() {
        Intent intent = getIntent();
        String screen = intent != null ? intent.getStringExtra(EXTRA_INITIAL_SCREEN) : null;
        if (SCREEN_SOS_MODE.equals(screen) || shouldOpenSosModeFromDashboard(intent)) {
            return new SafeAlertSosModeFragment();
        }
        return new SafeAlertPreferenceFragment();
    }

    /**
     * Safety &amp; emergency injects {@code SafeAlertSettingsEntry} via IA_SETTINGS.
     * Open the SOS mode presets page for that entry; other launches keep full settings.
     */
    private static boolean shouldOpenSosModeFromDashboard(Intent intent) {
        if (intent == null) {
            return false;
        }
        if (ACTION_IA_SETTINGS.equals(intent.getAction())) {
            return true;
        }
        ComponentName component = intent.getComponent();
        return component != null
                && component.getClassName() != null
                && component.getClassName().endsWith(DASHBOARD_ENTRY_SUFFIX);
    }

    private void updateTitleForFragment(Fragment fragment) {
        if (getSupportActionBar() == null || fragment == null) {
            return;
        }
        if (fragment instanceof SafeAlertSosModeFragment) {
            getSupportActionBar().setTitle(R.string.safealert_sos_mode_page_title);
        } else if (fragment instanceof SafeAlertResourcesFragment) {
            getSupportActionBar().setTitle(R.string.safealert_resources_page_title);
        } else if (fragment instanceof SafeAlertPreferenceFragment) {
            getSupportActionBar().setTitle(R.string.safealert_title);
        }
    }
}
