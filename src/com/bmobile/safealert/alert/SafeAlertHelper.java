package com.bmobile.safealert.alert;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.telecom.TelecomManager;
import android.telephony.SmsManager;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.bmobile.safealert.R;
import com.bmobile.safealert.host.EmergencyInfoHostBridge;
import com.bmobile.safealert.host.EmergencyInfoHostBridge.EmergencyContact;
import com.bmobile.safealert.location.LocationLinkHelper;
import com.bmobile.safealert.location.SafeAlertLocationFetcher;
import com.bmobile.safealert.prefs.SafeAlertPreferences;
import com.bmobile.safealert.service.ShakeSosService;

import java.util.List;

/**
 * Local SOS — flow aligned with SheGuard (MIT): call → location/SMS → siren.
 * No Firebase / cloud notifications.
 */
public final class SafeAlertHelper {
    private static final String TAG = "SafeAlertHelper";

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
        try {
            SafeAlertAlerterHelper.showSosTriggered(app);
        } catch (RuntimeException bannerError) {
            Log.w(TAG, "SOS banner failed", bannerError);
        }

        if (SafeAlertPreferences.isCallEnabled(app)) {
            dialEmergency(app);
        }

        if (SafeAlertPreferences.isSmsEnabled(app)) {
            if (hasPermission(app, Manifest.permission.SEND_SMS)) {
                maybeWarnLocationPermission(app);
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
            ShakeSosService.reloadSettings(app);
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
        SafeAlertAlerterHelper.hideSosTriggered(context);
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
        Context app = context.getApplicationContext();
        SafeAlertLocationFetcher.fetchAsync(app, (location, source) -> {
            if (location != null) {
                Log.i(TAG, "SMS location acquired via " + source);
                SafeAlertAlerterHelper.hideLocationUnavailable(app);
            } else {
                Log.w(TAG, "SMS sending without location — no fix from providers");
                try {
                    SafeAlertAlerterHelper.showLocationUnavailable(app);
                } catch (RuntimeException bannerError) {
                    Log.w(TAG, "Location banner failed", bannerError);
                }
            }
            sendSmsToContacts(app, contacts, location);
        });
    }

    private static void maybeWarnLocationPermission(Context context) {
        if (SafeAlertLocationFetcher.hasLocationPermission(context)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    && hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                    && !hasPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
                try {
                    SafeAlertAlerterHelper.showBackgroundLocationDenied(context);
                } catch (RuntimeException bannerError) {
                    Log.w(TAG, "Background location banner failed", bannerError);
                }
            }
            return;
        }
        try {
            SafeAlertAlerterHelper.showBackgroundLocationDenied(context);
        } catch (RuntimeException bannerError) {
            Log.w(TAG, "Location permission banner failed", bannerError);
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
            try {
                SafeAlertAlerterHelper.showSirenActive(context);
            } catch (RuntimeException bannerError) {
                Log.w(TAG, "Siren banner failed", bannerError);
            }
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
        if (context != null) {
            SafeAlertAlerterHelper.hideSirenActive(context);
        }
    }

    private static boolean hasPermission(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission)
                == PackageManager.PERMISSION_GRANTED;
    }
}
