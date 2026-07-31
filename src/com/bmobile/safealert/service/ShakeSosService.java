package com.bmobile.safealert.service;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;

import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.bmobile.safealert.R;
import com.bmobile.safealert.alert.SafeAlertHelper;
import com.bmobile.safealert.location.SafeAlertLocationFetcher;
import com.bmobile.safealert.prefs.SafeAlertModeContentObserver;
import com.bmobile.safealert.prefs.SafeAlertPreferences;
import com.bmobile.safealert.ui.SafeAlertSettingsActivity;

/** Foreground shake monitor — detection logic adapted from SheGuard (MIT). */
public class ShakeSosService extends Service implements SensorEventListener, LocationListener {
    private static final String TAG = "ShakeSosService";
    private static final String CHANNEL_ID = "safealert_monitoring";
    private static final String ACTION_START = "com.bmobile.safealert.action.START_MONITORING";
    private static final String ACTION_STOP = "com.bmobile.safealert.action.STOP_MONITORING";
    private static final String ACTION_RELOAD = "com.bmobile.safealert.action.RELOAD_SETTINGS";

    /** Minimum gap between SOS activations (prevents SMS/call spam). */
    private static final long SOS_ACTIVATION_COOLDOWN_MS = 8000;
    /** Debounce duplicate peaks from one physical jolt. */
    private static final long MIN_PEAK_GAP_MS = 70;

    private SensorManager mSensorManager;
    private ShakeDetector mShakeDetector;
    private long mLastSosActivationMs;
    private int mEventLogCounter;
    private boolean mAccelerometerRegistered;
    private boolean mLocationWarmRegistered;
    private LocationManager mLocationManager;

    public static void startMonitoring(Context context) {
        if (!SafeAlertPreferences.isShakeEnabled(context)) {
            return;
        }
        Intent intent = buildIntent(context, ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stopMonitoring(Context context) {
        Intent intent = buildIntent(context, ACTION_STOP);
        context.startService(intent);
    }

    /** Re-apply threshold without redundant foreground/sensor setup when already monitoring. */
    public static void reloadSettings(Context context) {
        if (!SafeAlertPreferences.isShakeEnabled(context)) {
            stopMonitoring(context);
            return;
        }
        Intent intent = buildIntent(context, ACTION_RELOAD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    private static Intent buildIntent(Context context, String action) {
        Intent intent = new Intent(action);
        intent.setComponent(new ComponentName(
                context.getPackageName(),
                ShakeSosService.class.getName()));
        return intent;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        mSensorManager = getSystemService(SensorManager.class);
        reloadThreshold();
        createNotificationChannel();
        SafeAlertModeContentObserver.ensureObserving(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        final String action = intent != null ? intent.getAction() : ACTION_START;

        if (ACTION_STOP.equals(action)) {
            shutdown();
            return START_NOT_STICKY;
        }

        if (!SafeAlertPreferences.isShakeEnabled(this)) {
            Log.i(TAG, "Shake SOS disabled — stopping monitor");
            shutdown();
            return START_NOT_STICKY;
        }

        reloadThreshold();
        if (ACTION_RELOAD.equals(action) && mAccelerometerRegistered) {
            registerLocationWarmup();
            Log.d(TAG, "Shake settings reloaded (threshold="
                    + mShakeDetector.getPeakThreshold() + ")");
            return START_STICKY;
        }
        if (mAccelerometerRegistered) {
            if (!ensureForeground()) {
                return START_NOT_STICKY;
            }
            Log.d(TAG, "Shake monitor already active (threshold="
                    + mShakeDetector.getPeakThreshold() + ")");
            return START_STICKY;
        }

        if (!ensureForeground()) {
            return START_NOT_STICKY;
        }
        registerAccelerometer();
        registerLocationWarmup();
        Log.i(TAG, "Shake monitor active (threshold="
                + mShakeDetector.getPeakThreshold() + ", peaks="
                + SafeAlertPreferences.getShakePeakCount(this) + ")");
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        unregisterAccelerometer();
        unregisterLocationWarmup();
        SafeAlertHelper.stopSiren(this);
        SafeAlertHelper.resetSosSession();
        super.onDestroy();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (SafeAlertPreferences.isShakeEnabled(this)) {
            Log.i(TAG, "Task removed — re-asserting shake monitor");
            startMonitoring(this);
        }
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER || mShakeDetector == null) {
            return;
        }

        long now = SystemClock.elapsedRealtime();
        if (!mShakeDetector.onSensorSample(
                event.values[0], event.values[1], event.values[2], now)) {
            if (++mEventLogCounter % 300 == 0) {
                Log.d(TAG, "Accel linear=" + String.format("%.2f",
                        mShakeDetector.getLastLinearAccel())
                        + " threshold=" + mShakeDetector.getPeakThreshold());
            }
            return;
        }

        if (now - mLastSosActivationMs < SOS_ACTIVATION_COOLDOWN_MS) {
            Log.i(TAG, "Shake pattern matched (linear="
                    + String.format("%.2f", mShakeDetector.getLastLinearAccel())
                    + ") but SOS cooldown active");
            mShakeDetector.resetPattern();
            return;
        }

        mLastSosActivationMs = now;
        Log.i(TAG, "Shake pattern matched (linear="
                + String.format("%.2f", mShakeDetector.getLastLinearAccel())
                + ") — activating SOS");
        SafeAlertHelper.triggerSos(this);
        // Call/SMS/siren can background the process — re-assert foreground monitoring.
        if (ensureForeground()) {
            registerAccelerometer();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private void reloadThreshold() {
        mShakeDetector = new ShakeDetector(
                SafeAlertPreferences.getShakeThreshold(this),
                SafeAlertPreferences.getShakePeakCount(this),
                SafeAlertPreferences.getShakePatternWindowMs(this),
                MIN_PEAK_GAP_MS);
    }

    private void registerAccelerometer() {
        if (mSensorManager == null) {
            mSensorManager = getSystemService(SensorManager.class);
        }
        unregisterAccelerometer();
        Sensor accelerometer = mSensorManager != null
                ? mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) : null;
        if (accelerometer != null) {
            mSensorManager.registerListener(
                    this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
            mAccelerometerRegistered = true;
            Log.d(TAG, "Accelerometer listener registered");
        } else {
            mAccelerometerRegistered = false;
            Log.w(TAG, "No accelerometer — shake SOS unavailable");
        }
    }

    private void unregisterAccelerometer() {
        if (mSensorManager != null) {
            mSensorManager.unregisterListener(this);
        }
        mAccelerometerRegistered = false;
    }

    /**
     * Uses {@code specialUse} only until location runtime permission is granted.
     * Declaring {@code location} in the manifest without granted ACCESS_FINE/COARSE
     * crashes the whole EmergencyInfo process on startForeground().
     */
    private boolean ensureForeground() {
        try {
            Notification notification = buildNotification();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                        this, 1, notification, resolveForegroundServiceType());
            } else {
                startForeground(1, notification);
            }
            return true;
        } catch (SecurityException e) {
            Log.e(TAG, "Cannot start shake monitor foreground service — check permissions",
                    e);
            shutdown();
            return false;
        }
    }

    private int resolveForegroundServiceType() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return 0;
        }
        int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE;
        if (SafeAlertPreferences.isSmsEnabled(this) && hasLocationPermission()) {
            type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;
        }
        return type;
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == android.content.pm.PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this,
                        Manifest.permission.ACCESS_COARSE_LOCATION)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onLocationChanged(Location location) {
        SafeAlertLocationFetcher.updateWarmCache(location);
    }

    @Override
    public void onProviderDisabled(String provider) {
        Log.d(TAG, "Location provider disabled: " + provider);
    }

    @Override
    public void onProviderEnabled(String provider) {
    }

    private void registerLocationWarmup() {
        if (!SafeAlertPreferences.isSmsEnabled(this) || mLocationWarmRegistered
                || !hasLocationPermission()) {
            return;
        }
        mLocationManager = getSystemService(LocationManager.class);
        if (mLocationManager == null) {
            return;
        }
        try {
            if (mLocationManager.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
                mLocationManager.requestLocationUpdates(
                        LocationManager.PASSIVE_PROVIDER, 0, 0, this);
                mLocationWarmRegistered = true;
                Log.d(TAG, "Passive location warm-up registered");
            }
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot register passive location warm-up", e);
        }
    }

    private void unregisterLocationWarmup() {
        if (mLocationManager != null && mLocationWarmRegistered) {
            try {
                mLocationManager.removeUpdates(this);
            } catch (SecurityException ignored) {
            }
        }
        mLocationWarmRegistered = false;
    }

    private void shutdown() {
        unregisterAccelerometer();
        unregisterLocationWarmup();
        stopForeground(STOP_FOREGROUND_REMOVE);
        SafeAlertHelper.stopSiren(this);
        SafeAlertHelper.resetSosSession();
        stopSelf();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) {
            return;
        }
        // Recreate if an older louder channel exists from prior builds.
        NotificationChannel existing = nm.getNotificationChannel(CHANNEL_ID);
        if (existing != null
                && existing.getImportance() > NotificationManager.IMPORTANCE_MIN) {
            nm.deleteNotificationChannel(CHANNEL_ID);
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.safealert_notification_channel),
                NotificationManager.IMPORTANCE_MIN);
        channel.setShowBadge(false);
        channel.enableLights(false);
        channel.enableVibration(false);
        channel.setSound(null, null);
        channel.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            channel.setAllowBubbles(false);
        }
        nm.createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, SafeAlertSettingsActivity.class);
        open.setAction(SafeAlertSettingsActivity.ACTION_OPEN_SETTINGS);
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, open, PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.safealert_notification_title))
                .setContentText(getString(R.string.safealert_notification_text))
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentIntent(pi)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setLocalOnly(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .setPriority(Notification.PRIORITY_MIN);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_DEFERRED);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return builder.build();
    }
}
