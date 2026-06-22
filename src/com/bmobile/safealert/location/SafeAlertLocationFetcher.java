package com.bmobile.safealert.location;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.location.LocationRequest;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Acquires a location fix for SOS SMS — optimized for emergency use.
 * Uses the newest platform APIs available, accepts the first valid fix,
 * and falls back to stale cache before giving up.
 */
public final class SafeAlertLocationFetcher {
    private static final String TAG = "SafeAlertLocation";
    private static final long TIMEOUT_MS = 30_000L;
    /** Use cached fixes up to 24 h old when providers cannot get a fresh fix. */
    private static final long MAX_STALE_AGE_MS = 24 * 60 * 60 * 1000L;

    private static volatile Location sWarmCache;

    private SafeAlertLocationFetcher() {}

    public interface Callback {
        void onResult(@Nullable Location location, @Nullable String source);
    }

    /** Passive listener cache updated while shake monitoring is active. */
    public static void updateWarmCache(@Nullable Location location) {
        if (isValidLocation(location)) {
            sWarmCache = location;
        }
    }

    @Nullable
    public static Location getWarmCache() {
        Location cached = sWarmCache;
        if (isValidLocation(cached) && isAcceptableAge(cached, MAX_STALE_AGE_MS)) {
            return cached;
        }
        return null;
    }

    public static void fetchAsync(Context context, Callback callback) {
        Context app = context.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        Executor executor = runnable -> new Thread(runnable, "SafeAlertLocation").start();

        if (!hasLocationPermission(app)) {
            Log.w(TAG, "Location permission not granted");
            main.post(() -> callback.onResult(null, null));
            return;
        }

        LocationManager lm = app.getSystemService(LocationManager.class);
        if (lm == null) {
            Log.w(TAG, "LocationManager unavailable");
            main.post(() -> callback.onResult(null, null));
            return;
        }

        Location warm = getWarmCache();
        if (warm != null) {
            Log.i(TAG, "Using warm cache (age="
                    + (System.currentTimeMillis() - warm.getTime()) + "ms)");
            main.post(() -> callback.onResult(warm, "warm_cache"));
            return;
        }

        Location recent = getBestLastKnown(lm, MAX_STALE_AGE_MS);
        if (recent != null && isRecent(recent, 60_000L)) {
            Log.i(TAG, "Using recent lastKnown from " + recent.getProvider());
            main.post(() -> callback.onResult(recent, "last_known_recent"));
            return;
        }

        final AtomicBoolean delivered = new AtomicBoolean(false);
        final CancellationSignal cancel = new CancellationSignal();
        final Runnable timeout = () -> {
            if (!delivered.compareAndSet(false, true)) {
                return;
            }
            cancel.cancel();
            Location fallback = getBestLastKnown(lm, MAX_STALE_AGE_MS);
            if (fallback == null) {
                fallback = getWarmCache();
            }
            if (isValidLocation(fallback)) {
                Log.i(TAG, "Timeout — using stale " + fallback.getProvider()
                        + " age=" + (System.currentTimeMillis() - fallback.getTime()) + "ms");
                main.post(() -> callback.onResult(fallback, "stale_fallback"));
            } else {
                Log.w(TAG, "Timeout — no location from any provider");
                main.post(() -> callback.onResult(null, null));
            }
        };
        main.postDelayed(timeout, TIMEOUT_MS);

        final LocationDelivery deliver = (Location loc, String source) -> {
            if (!isValidLocation(loc)) {
                return;
            }
            if (!delivered.compareAndSet(false, true)) {
                return;
            }
            main.removeCallbacks(timeout);
            cancel.cancel();
            updateWarmCache(loc);
            Log.i(TAG, "Fix from " + source + " acc=" + loc.getAccuracy() + "m provider="
                    + loc.getProvider());
            main.post(() -> callback.onResult(loc, source));
        };

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                LocationRequest request = new LocationRequest.Builder(
                        LocationRequest.QUALITY_HIGH_ACCURACY, 500L)
                        .setMaxUpdates(1)
                        .setDurationMillis(TIMEOUT_MS)
                        .setWaitForAccurateLocation(false)
                        .setMinUpdateIntervalMillis(0)
                        .build();
                lm.requestLocationUpdates(request, executor, new LocationListener() {
                    @Override
                    public void onLocationChanged(Location location) {
                        deliver.run(location, "location_request");
                        try {
                            lm.removeUpdates(this);
                        } catch (SecurityException ignored) {
                        }
                    }

                    @Override
                    public void onProviderDisabled(String provider) {
                        Log.d(TAG, "Provider disabled: " + provider);
                    }

                    @Override
                    public void onProviderEnabled(String provider) {
                    }
                });
                Log.d(TAG, "Started LocationRequest (API 31+)");
            } catch (SecurityException e) {
                Log.w(TAG, "LocationRequest failed", e);
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            for (String provider : getProviderOrder(lm)) {
                try {
                    lm.getCurrentLocation(provider, cancel, executor, location ->
                            deliver.run(location, "getCurrentLocation:" + provider));
                } catch (SecurityException e) {
                    Log.w(TAG, "getCurrentLocation failed for " + provider, e);
                }
            }
        }

        LocationListener legacyListener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                deliver.run(location, "legacy:" + (location != null
                        ? location.getProvider() : "?"));
                try {
                    lm.removeUpdates(this);
                } catch (SecurityException ignored) {
                }
            }

            @Override
            public void onProviderDisabled(String provider) {
            }

            @Override
            public void onProviderEnabled(String provider) {
            }
        };
        for (String provider : getProviderOrder(lm)) {
            try {
                if (lm.isProviderEnabled(provider)) {
                    lm.requestLocationUpdates(provider, 0, 0, legacyListener,
                            Looper.getMainLooper());
                }
            } catch (SecurityException e) {
                Log.w(TAG, "Legacy request failed for " + provider, e);
            }
        }
    }

    public static boolean hasAnyProviderEnabled(Context context) {
        if (!hasLocationPermission(context)) {
            return false;
        }
        LocationManager lm = context.getSystemService(LocationManager.class);
        if (lm == null) {
            return false;
        }
        for (String provider : getProviderOrder(lm)) {
            try {
                if (lm.isProviderEnabled(provider)) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    public static boolean hasCachedOrRecentFix(Context context) {
        if (getWarmCache() != null) {
            return true;
        }
        if (!hasLocationPermission(context)) {
            return false;
        }
        LocationManager lm = context.getSystemService(LocationManager.class);
        return lm != null && getBestLastKnown(lm, MAX_STALE_AGE_MS) != null;
    }

    private static String[] getProviderOrder(LocationManager lm) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (lm.getProvider(LocationManager.FUSED_PROVIDER) != null) {
                    return new String[]{
                            LocationManager.FUSED_PROVIDER,
                            LocationManager.GPS_PROVIDER,
                            LocationManager.NETWORK_PROVIDER,
                    };
                }
            } catch (Exception ignored) {
            }
        }
        return new String[]{
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
        };
    }

    @Nullable
    private static Location getBestLastKnown(LocationManager lm, long maxAgeMs) {
        Location best = null;
        for (String provider : getProviderOrder(lm)) {
            try {
                Location location = lm.getLastKnownLocation(provider);
                if (!isValidLocation(location)) {
                    continue;
                }
                if (!isAcceptableAge(location, maxAgeMs)) {
                    continue;
                }
                if (best == null || location.getTime() > best.getTime()) {
                    best = location;
                }
            } catch (SecurityException ignored) {
            }
        }
        return best;
    }

    private static boolean isValidLocation(@Nullable Location location) {
        if (location == null) {
            return false;
        }
        double lat = location.getLatitude();
        double lon = location.getLongitude();
        if (lat == 0.0 && lon == 0.0) {
            return false;
        }
        return Math.abs(lat) <= 90.0 && Math.abs(lon) <= 180.0;
    }

    private static boolean isAcceptableAge(Location location, long maxAgeMs) {
        return System.currentTimeMillis() - location.getTime() <= maxAgeMs;
    }

    private static boolean isRecent(Location location, long maxAgeMs) {
        return isAcceptableAge(location, maxAgeMs);
    }

    private static boolean hasLocationPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context,
                        Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private interface LocationDelivery {
        void run(Location location, String source);
    }
}
