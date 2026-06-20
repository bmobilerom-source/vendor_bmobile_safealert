package com.bmobile.safealert.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;

import com.bmobile.safealert.R;
import com.bmobile.safealert.alert.SafeAlertHelper;
import com.bmobile.safealert.prefs.SafeAlertPreferences;
import com.bmobile.safealert.ui.SafeAlertSettingsActivity;

/** Foreground shake monitor — detection logic adapted from SheGuard (MIT). */
public class ShakeSosService extends Service implements SensorEventListener {
    private static final String TAG = "ShakeSosService";
    private static final String CHANNEL_ID = "safealert_monitoring";
    private static final String ACTION_START = "com.bmobile.safealert.action.START_MONITORING";
    private static final String ACTION_STOP = "com.bmobile.safealert.action.STOP_MONITORING";
    private static final String ACTION_RELOAD = "com.bmobile.safealert.action.RELOAD_SETTINGS";

    /** SheGuard: 1000 ms between shake evaluations. */
    private static final long MIN_TIME_BETWEEN_SHAKES_MS = 1000;
    /** Minimum gap between full SOS activations (prevents SMS/call spam). */
    private static final long SOS_ACTIVATION_COOLDOWN_MS = 10000;

    private SensorManager mSensorManager;
    private long mLastShakeMs;
    private long mLastSosActivationMs;
    private float mThreshold;
    private int mEventLogCounter;
    private boolean mAccelerometerRegistered;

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
            return START_STICKY;
        }
        if (mAccelerometerRegistered) {
            ensureForeground();
            Log.d(TAG, "Shake monitor already active (threshold=" + mThreshold + ")");
            return START_STICKY;
        }

        ensureForeground();
        registerAccelerometer();
        Log.i(TAG, "Shake monitor active (threshold=" + mThreshold + ")");
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        unregisterAccelerometer();
        SafeAlertHelper.stopSiren(this);
        SafeAlertHelper.resetSosSession();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) {
            return;
        }

        long now = SystemClock.elapsedRealtime();
        if (now - mLastShakeMs <= MIN_TIME_BETWEEN_SHAKES_MS) {
            return;
        }

        float x = event.values[0];
        float y = event.values[1];
        float z = event.values[2];
        double acceleration = Math.sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH;

        if (++mEventLogCounter % 200 == 0) {
            Log.d(TAG, "Accel sample=" + String.format("%.2f", acceleration)
                    + " threshold=" + mThreshold);
        }

        if (acceleration <= mThreshold) {
            return;
        }

        mLastShakeMs = now;
        if (now - mLastSosActivationMs < SOS_ACTIVATION_COOLDOWN_MS) {
            Log.i(TAG, "Shake detected (accel=" + String.format("%.2f", acceleration)
                    + ") but SOS cooldown active");
            return;
        }
        mLastSosActivationMs = now;
        Log.i(TAG, "Shake detected (accel=" + String.format("%.2f", acceleration)
                + ") — activating SOS");
        SafeAlertHelper.triggerSos(this);
        // Call/SMS/siren can background the process — re-assert foreground monitoring.
        ensureForeground();
        registerAccelerometer();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private void reloadThreshold() {
        mThreshold = SafeAlertPreferences.getShakeThreshold(this);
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

    private void ensureForeground() {
        startForeground(1, buildNotification());
    }

    private void shutdown() {
        unregisterAccelerometer();
        stopForeground(STOP_FOREGROUND_REMOVE);
        SafeAlertHelper.stopSiren(this);
        SafeAlertHelper.resetSosSession();
        stopSelf();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.safealert_notification_channel),
                NotificationManager.IMPORTANCE_LOW);
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, SafeAlertSettingsActivity.class);
        open.setAction(SafeAlertSettingsActivity.ACTION_OPEN_SETTINGS);
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, open, PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.safealert_notification_title))
                .setContentText(getString(R.string.safealert_notification_text))
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }
}
