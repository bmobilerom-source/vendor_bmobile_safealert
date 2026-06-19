package com.bmobile.safealert.alert;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.telecom.TelecomManager;
import android.telephony.SmsManager;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.bmobile.safealert.R;
import com.bmobile.safealert.host.EmergencyInfoHostBridge;
import com.bmobile.safealert.host.EmergencyInfoHostBridge.EmergencyContact;
import com.bmobile.safealert.location.LocationLinkHelper;
import com.bmobile.safealert.prefs.SafeAlertPreferences;
import com.bmobile.safealert.service.ShakeSosService;

import java.util.List;

/**
 * Local SOS — flow aligned with SheGuard (MIT): call → location/SMS → siren.
 * No Firebase / cloud notifications.
 */
public final class SafeAlertHelper {
    private static final String TAG = "SafeAlertHelper";
    private static final long LOCATION_TIMEOUT_MS = 15000;
    /** SheGuard waits for 3 location updates before sending SMS. */
    private static final int MIN_LOCATION_FIXES = 3;

    private static MediaPlayer sSirenPlayer;

    private SafeAlertHelper() {}

    public static void resetSosSession() {
        // Reserved for future session state; each shake activation is independent.
    }

    /**
     * Real SOS — only runs actions whose toggles are enabled.
     * Order matches SheGuard activateSosMode: call, SMS/location, siren.
     */
    public static void triggerSos(Context context) {
        Context app = context.getApplicationContext();

        if (SafeAlertPreferences.isCallEnabled(app)) {
            dialEmergency(app);
        }

        if (SafeAlertPreferences.isSmsEnabled(app)) {
            if (hasPermission(app, Manifest.permission.SEND_SMS)) {
                sendSmsWithLocation(app);
            } else {
                Log.w(TAG, "SEND_SMS not granted");
            }
        }

        if (SafeAlertPreferences.isSirenEnabled(app)) {
            startSiren(app);
        } else {
            stopSiren();
        }

        if (SafeAlertPreferences.isShakeEnabled(app)) {
            ShakeSosService.startMonitoring(app);
        }
    }

    public static void triggerTestSms(Context context) {
        if (!hasPermission(context, Manifest.permission.SEND_SMS)) {
            Log.w(TAG, "SEND_SMS not granted for test");
            return;
        }
        sendSmsWithLocation(context);
    }

    public static void triggerTestSiren(Context context) {
        startSiren(context);
    }

    public static void triggerTestCall(Context context) {
        dialEmergency(context);
    }

    public static boolean isSirenPlaying() {
        try {
            return sSirenPlayer != null && sSirenPlayer.isPlaying();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public static void stopAlert(Context context) {
        stopSiren(context);
        resetSosSession();
    }

    public static void triggerSos(Context context, boolean testMode) {
        if (testMode) {
            triggerTestSms(context);
        } else {
            triggerSos(context);
        }
    }

    public static String buildPreviewMessage(Context context, double lat, double lon) {
        return buildMessageForContact(context, context.getString(R.string.safealert_sms_contact_you),
                lat, lon);
    }

    private static String buildMessageForContact(Context context, String contactName,
            double lat, double lon) {
        if (lat == 0.0 && lon == 0.0) {
            return context.getString(R.string.safealert_sms_template_named_no_location,
                    contactName);
        }
        String link = LocationLinkHelper.buildLocationUrl(context, lat, lon);
        return context.getString(R.string.safealert_sms_template_named, contactName, link);
    }

    public static void sendSmsWithLocation(Context context) {
        List<EmergencyContact> contacts = EmergencyInfoHostBridge.getEmergencyContacts(context);
        if (contacts.isEmpty()) {
            Log.w(TAG, "No emergency contacts configured");
            return;
        }
        if (!hasLocationPermission(context)) {
            sendSmsToContacts(context, contacts, null);
            return;
        }

        LocationManager lm = context.getSystemService(LocationManager.class);
        if (lm == null) {
            sendSmsToContacts(context, contacts, null);
            return;
        }

        Location cached = getBestLastKnownLocation(lm);
        if (cached != null && isRecent(cached)) {
            sendSmsToContacts(context, contacts, cached);
            return;
        }

        Handler handler = new Handler(Looper.getMainLooper());
        final int[] fixCount = {0};
        final boolean[] sent = {false};
        LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (location == null || sent[0]) {
                    return;
                }
                fixCount[0]++;
                if (fixCount[0] < MIN_LOCATION_FIXES) {
                    return;
                }
                sent[0] = true;
                lm.removeUpdates(this);
                handler.removeCallbacksAndMessages(null);
                sendSmsToContacts(context, contacts, location);
            }
        };

        Runnable timeout = () -> {
            if (sent[0]) {
                return;
            }
            sent[0] = true;
            lm.removeUpdates(listener);
            Location fallback = getBestLastKnownLocation(lm);
            sendSmsToContacts(context, contacts, fallback);
        };

        try {
            requestProviderUpdates(lm, LocationManager.NETWORK_PROVIDER, listener);
            requestProviderUpdates(lm, LocationManager.GPS_PROVIDER, listener);
            handler.postDelayed(timeout, LOCATION_TIMEOUT_MS);
        } catch (SecurityException e) {
            Log.w(TAG, "Location permission missing", e);
            sendSmsToContacts(context, contacts, null);
        }
    }

    private static void sendSmsToContacts(Context context, List<EmergencyContact> contacts,
            Location location) {
        double lat = location != null ? location.getLatitude() : 0.0;
        double lon = location != null ? location.getLongitude() : 0.0;
        SmsManager sms = SmsManager.getDefault();
        for (EmergencyContact contact : contacts) {
            String body = buildMessageForContact(context, contact.name, lat, lon);
            try {
                sms.sendTextMessage(contact.phoneNumber, null, body, null, null);
                Log.i(TAG, "SMS sent to " + contact.phoneNumber);
            } catch (SecurityException e) {
                Log.w(TAG, "SMS permission missing", e);
            } catch (RuntimeException e) {
                Log.w(TAG, "SMS failed for " + contact.phoneNumber, e);
            }
        }
    }

    private static void requestProviderUpdates(LocationManager lm, String provider,
            LocationListener listener) {
        if (lm.isProviderEnabled(provider)) {
            lm.requestLocationUpdates(provider, 0, 0, listener, Looper.getMainLooper());
        }
    }

    private static Location getBestLastKnownLocation(LocationManager lm) {
        Location best = null;
        for (String provider : new String[]{
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER}) {
            try {
                Location location = lm.getLastKnownLocation(provider);
                if (location != null && (best == null || location.getTime() > best.getTime())) {
                    best = location;
                }
            } catch (SecurityException ignored) {
            }
        }
        return best;
    }

    private static boolean isRecent(Location location) {
        return System.currentTimeMillis() - location.getTime() < 5 * 60 * 1000;
    }

    private static boolean dialEmergency(Context context) {
        String number = SafeAlertPreferences.getEmergencyNumber(context);
        Uri uri = Uri.fromParts("tel", number, null);
        TelecomManager tm = context.getSystemService(TelecomManager.class);
        if (tm != null) {
            try {
                tm.placeCall(uri, null);
                Log.i(TAG, "Dialing " + number + " via TelecomManager");
                return true;
            } catch (SecurityException e) {
                Log.w(TAG, "TelecomManager.placeCall failed", e);
            }
        }
        if (!hasPermission(context, Manifest.permission.CALL_PHONE)) {
            Log.w(TAG, "CALL_PHONE not granted");
            return false;
        }
        Intent intent = new Intent(Intent.ACTION_CALL, uri);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
            Log.i(TAG, "Dialing " + number + " via ACTION_CALL");
            return true;
        } catch (SecurityException e) {
            Log.w(TAG, "ACTION_CALL failed", e);
            return false;
        }
    }

    public static void startSiren(Context context) {
        stopSiren();
        try {
            Uri alarm = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarm == null) {
                alarm = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            }
            AudioManager audioManager = context.getSystemService(AudioManager.class);
            if (audioManager != null) {
                audioManager.setStreamVolume(
                        AudioManager.STREAM_ALARM,
                        audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                        0);
            }
            sSirenPlayer = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                sSirenPlayer.setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
            } else {
                sSirenPlayer.setAudioStreamType(AudioManager.STREAM_ALARM);
            }
            sSirenPlayer.setDataSource(context, alarm);
            sSirenPlayer.setLooping(true);
            sSirenPlayer.prepare();
            sSirenPlayer.start();
        } catch (Exception e) {
            Log.w(TAG, "Siren failed", e);
            sSirenPlayer = null;
        }
    }

    public static void stopSiren() {
        stopSiren(null);
    }

    public static void stopSiren(Context context) {
        if (sSirenPlayer != null) {
            try {
                if (sSirenPlayer.isPlaying()) {
                    sSirenPlayer.stop();
                }
                sSirenPlayer.reset();
                sSirenPlayer.release();
            } catch (Exception ignored) {
            }
            sSirenPlayer = null;
        }
    }

    private static boolean hasPermission(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static boolean hasLocationPermission(Context context) {
        return hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                || hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION);
    }
}
