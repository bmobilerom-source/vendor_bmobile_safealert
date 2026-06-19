package com.bmobile.safealert.host;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.text.TextUtils;
import android.util.Log;

import androidx.preference.PreferenceManager;

import com.bmobile.safealert.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/** Reads emergency contacts from the host EmergencyInfo shared preferences. */
public final class EmergencyInfoHostBridge {

    private static final String TAG = "EmergencyInfoHostBridge";
    private static final Pattern CONTACT_SEPARATOR = Pattern.compile("\\|");

    private EmergencyInfoHostBridge() {}

    public static final class EmergencyContact {
        public final String name;
        public final String phoneNumber;

        public EmergencyContact(String name, String phoneNumber) {
            this.name = TextUtils.isEmpty(name) ? "" : name;
            this.phoneNumber = phoneNumber;
        }
    }

    public static boolean hasEmergencyContacts(Context context) {
        return !getEmergencyContacts(context).isEmpty();
    }

    public static List<EmergencyContact> getEmergencyContacts(Context context) {
        List<EmergencyContact> contacts = new ArrayList<>();
        String prefKey = context.getString(R.string.safealert_emergency_contacts_pref_key);
        String raw = readEmergencyContactsRaw(context, prefKey);
        if (TextUtils.isEmpty(raw)) {
            return contacts;
        }
        for (String part : CONTACT_SEPARATOR.split(raw)) {
            if (TextUtils.isEmpty(part)) {
                continue;
            }
            EmergencyContact contact = lookupContact(context, Uri.parse(part));
            if (contact != null) {
                contacts.add(contact);
            }
        }
        return contacts;
    }

    public static List<String> getEmergencyPhoneNumbers(Context context) {
        List<String> numbers = new ArrayList<>();
        for (EmergencyContact contact : getEmergencyContacts(context)) {
            numbers.add(contact.phoneNumber);
        }
        return numbers;
    }

    private static String readEmergencyContactsRaw(Context context, String prefKey) {
        try {
            return PreferenceManager.getDefaultSharedPreferences(context)
                    .getString(prefKey, "");
        } catch (ClassCastException e) {
            Log.w(TAG, "emergency_contacts pref wrong type, ignoring", e);
            try {
                PreferenceManager.getDefaultSharedPreferences(context)
                        .getStringSet(prefKey, Collections.emptySet());
            } catch (ClassCastException ignored) {
            }
            return "";
        }
    }

    private static EmergencyContact lookupContact(Context context, Uri phoneUri) {
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    phoneUri,
                    new String[]{
                            ContactsContract.CommonDataKinds.Phone.NUMBER,
                            ContactsContract.Contacts.DISPLAY_NAME,
                    },
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                String number = cursor.getString(0);
                String name = cursor.getString(1);
                if (!TextUtils.isEmpty(number)) {
                    return new EmergencyContact(name, number);
                }
            }
        } catch (SecurityException e) {
            Log.w(TAG, "Contacts permission missing for " + phoneUri, e);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return null;
    }

    public static boolean isSetupComplete(Context context) {
        return hasEmergencyContacts(context);
    }
}
