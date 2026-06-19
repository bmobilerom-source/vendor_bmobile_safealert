package com.bmobile.safealert.location;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;

import com.bmobile.safealert.R;
import com.bmobile.safealert.prefs.SafeAlertPreferences;

public final class LocationLinkHelper {

    private LocationLinkHelper() {}

    public static boolean isGoogleMapsInstalled(Context context) {
        String pkg = context.getString(R.string.safealert_google_maps_package);
        PackageManager pm = context.getPackageManager();
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            Intent mapsIntent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://maps.google.com/maps?q=0,0"));
            mapsIntent.setPackage(pkg);
            return mapsIntent.resolveActivity(pm) != null;
        }
    }

    public static String buildLocationUrl(Context context, double lat, double lon) {
        if (SafeAlertPreferences.isGoogleMapsLinksEnabled(context)
                && isGoogleMapsInstalled(context)) {
            return "https://maps.google.com/maps?q=loc:" + lat + "," + lon;
        }
        return "https://www.openstreetmap.org/?mlat=" + lat + "&mlon=" + lon
                + "#map=16/" + lat + "/" + lon;
    }

    public static String getLinkTypeSummary(Context context) {
        if (!SafeAlertPreferences.isGoogleMapsLinksEnabled(context)) {
            return context.getString(R.string.safealert_maps_summary_osm_default);
        }
        if (isGoogleMapsInstalled(context)) {
            return context.getString(R.string.safealert_maps_summary_google);
        }
        return context.getString(R.string.safealert_maps_summary_osm_fallback);
    }

    /** Example link shown under the maps toggle so the user sees the effect immediately. */
    public static String getExampleLinkSummary(Context context) {
        String example = buildLocationUrl(context, 51.5074, -0.1278);
        return context.getString(R.string.safealert_maps_example, example);
    }
}
