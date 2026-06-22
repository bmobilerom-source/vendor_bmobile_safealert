package com.bmobile.safealert.ui;

import android.Manifest;
import android.app.AlertDialog;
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

public class SafeAlertSettingsActivity extends AppCompatActivity
        implements PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {
    public static final String ACTION_OPEN_SETTINGS = "com.bmobile.safealert.OPEN_SETTINGS";
    private static final int REQUEST_PERMISSIONS = 2001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.safealert_settings_activity);
        Toolbar toolbar = findViewById(R.id.safealert_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.safealert_title);
        }
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.safealert_settings_container, new SafeAlertPreferenceFragment())
                    .commit();
        }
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
            if (getSupportFragmentManager().getBackStackEntryCount() == 0
                    && getSupportActionBar() != null) {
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
        if (hasCorePermissions()) {
            requestBackgroundLocationIfNeeded();
        }
    }

    void requestNeededPermissionsIfMissing() {
        if (hasCorePermissions()) {
            requestBackgroundLocationIfNeeded();
            return;
        }
        ActivityCompat.requestPermissions(this, requiredCorePermissions(), REQUEST_PERMISSIONS);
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
                REQUEST_PERMISSIONS);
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
        new AlertDialog.Builder(this, R.style.Theme_SafeAlert_Dialog)
                .setTitle(R.string.safealert_title)
                .setMessage(R.string.safealert_permission_needed)
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        requestNeededPermissionsIfMissing())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
