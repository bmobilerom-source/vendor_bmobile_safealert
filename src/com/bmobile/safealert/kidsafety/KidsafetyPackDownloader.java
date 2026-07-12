package com.bmobile.safealert.kidsafety;

import android.content.Context;
import android.text.TextUtils;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One-click HTTPS download of pinned Everaid packs.json into local KidSafety store. */
public final class KidsafetyPackDownloader {
    private static final String TAG = "KidsafetyDownloader";
    private static final int CONNECT_TIMEOUT_MS = 20_000;
    private static final int READ_TIMEOUT_MS = 45_000;
    private static final int MAX_BYTES = 512 * 1024;

    public interface Callback {
        void onSuccess(int packCount);

        void onError(String message);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private KidsafetyPackDownloader() {}

    public static void downloadAsync(Context appContext, Callback callback) {
        final Context context = appContext.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                String json = null;
                String usedUrl = null;
                Exception last = null;
                String[] urls = TextUtils.isEmpty(KidsafetyConstants.PACKS_MIRROR_URL)
                        ? new String[]{KidsafetyConstants.PACKS_RAW_URL}
                        : new String[]{
                                KidsafetyConstants.PACKS_RAW_URL,
                                KidsafetyConstants.PACKS_MIRROR_URL
                        };
                for (String url : urls) {
                    try {
                        json = fetchUtf8(url);
                        usedUrl = url;
                        break;
                    } catch (Exception e) {
                        last = e;
                        Log.w(TAG, "Download failed for " + url, e);
                    }
                }
                if (json == null) {
                    throw last != null ? last : new IllegalStateException("download failed");
                }
                KidsafetyPackStore.savePacksJson(context, json, usedUrl);
                int count = KidsafetyPackStore.parsePacks(json).size();
                if (callback != null) {
                    callback.onSuccess(count);
                }
            } catch (Exception e) {
                Log.e(TAG, "KidSafety pack download failed", e);
                if (callback != null) {
                    String msg = e.getMessage();
                    callback.onError(TextUtils.isEmpty(msg) ? "Download failed" : msg);
                }
            }
        });
    }

    private static String fetchUtf8(String urlString) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "bmobile-kidsafety/1.0");
            int code = conn.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? conn.getInputStream()
                    : conn.getErrorStream();
            if (stream == null) {
                throw new IllegalStateException("HTTP " + code);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                char[] buf = new char[4096];
                int n;
                int total = 0;
                while ((n = br.read(buf)) >= 0) {
                    total += n;
                    if (total > MAX_BYTES) {
                        throw new IllegalStateException("packs.json too large");
                    }
                    sb.append(buf, 0, n);
                }
            }
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("HTTP " + code + ": " + sb);
            }
            return sb.toString();
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
