package com.bmobile.safealert.kidsafety;

import android.content.Context;
import android.text.TextUtils;
import android.util.Log;

import com.bmobile.safealert.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Offline-first pack store. Seed packs ship in {@link R.raw#kidsafety_seed_packs}
 * (adapted from Everaid Apache-2.0). Optional remote update overwrites the local copy.
 */
public final class KidsafetyPackStore {
    private static final String TAG = "KidsafetyPackStore";

    private KidsafetyPackStore() {}

    public static File packsFile(Context context) {
        File dir = new File(context.getFilesDir(), KidsafetyConstants.STORE_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            Log.w(TAG, "Could not create kidsafety dir");
        }
        return new File(dir, KidsafetyConstants.PACKS_FILE);
    }

    public static File metaFile(Context context) {
        File dir = new File(context.getFilesDir(), KidsafetyConstants.STORE_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            Log.w(TAG, "Could not create kidsafety dir");
        }
        return new File(dir, KidsafetyConstants.META_FILE);
    }

    /** Ensure seed packs are available offline (copies raw → files once). */
    public static void ensureSeedInstalled(Context context) {
        if (hasPacks(context)) {
            return;
        }
        try {
            String json = readBundledSeed(context);
            savePacksJson(context, json, "asset:kidsafety_seed_packs");
        } catch (Exception e) {
            Log.e(TAG, "Failed to install seed packs", e);
        }
    }

    public static boolean hasPacks(Context context) {
        File f = packsFile(context);
        return f.isFile() && f.length() > 0;
    }

    public static void savePacksJson(Context context, String json, String sourceUrl)
            throws Exception {
        if (TextUtils.isEmpty(json)) {
            throw new IllegalArgumentException("empty packs json");
        }
        parsePacks(json);

        File out = packsFile(context);
        File tmp = new File(out.getAbsolutePath() + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(json.getBytes(StandardCharsets.UTF_8));
            fos.flush();
        }
        if (!tmp.renameTo(out)) {
            try (FileInputStream in = new FileInputStream(tmp);
                    FileOutputStream fos = new FileOutputStream(out)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) >= 0) {
                    fos.write(buf, 0, n);
                }
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }

        JSONObject meta = new JSONObject();
        meta.put("installedAtMs", System.currentTimeMillis());
        meta.put("downloadedAtMs", System.currentTimeMillis());
        meta.put("sourceUrl", sourceUrl != null ? sourceUrl : "");
        meta.put("commitSha", KidsafetyConstants.PACKS_COMMIT_SHA);
        try (FileOutputStream fos = new FileOutputStream(metaFile(context))) {
            fos.write(meta.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    public static String readBundledSeed(Context context) throws Exception {
        try (InputStream in = context.getResources().openRawResource(R.raw.kidsafety_seed_packs);
                BufferedReader br = new BufferedReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        }
    }

    public static String readStoredJson(Context context) throws Exception {
        File f = packsFile(context);
        if (!f.isFile()) {
            return null;
        }
        StringBuilder sb = new StringBuilder((int) Math.min(f.length(), Integer.MAX_VALUE));
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    public static List<KidsafetyPack> loadPacks(Context context) {
        ensureSeedInstalled(context);
        List<KidsafetyPack> out = new ArrayList<>();
        // Help Kit PDFs first (child-facing emergency onepagers), then Everaid step packs.
        out.addAll(KidsafetyHelpKitCatalog.all());
        try {
            String json = readStoredJson(context);
            if (TextUtils.isEmpty(json)) {
                json = readBundledSeed(context);
            }
            if (!TextUtils.isEmpty(json)) {
                out.addAll(parsePacks(json));
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to load Everaid packs", e);
        }
        return out;
    }

    public static KidsafetyPack findById(Context context, String packId) {
        if (TextUtils.isEmpty(packId)) {
            return null;
        }
        for (KidsafetyPack pack : KidsafetyHelpKitCatalog.all()) {
            if (packId.equals(pack.id)) {
                return pack;
            }
        }
        for (KidsafetyPack pack : loadEveraidOnly(context)) {
            if (packId.equals(pack.id)) {
                return pack;
            }
        }
        return null;
    }

    private static List<KidsafetyPack> loadEveraidOnly(Context context) {
        ensureSeedInstalled(context);
        try {
            String json = readStoredJson(context);
            if (TextUtils.isEmpty(json)) {
                json = readBundledSeed(context);
            }
            if (TextUtils.isEmpty(json)) {
                return Collections.emptyList();
            }
            return parsePacks(json);
        } catch (Exception e) {
            Log.e(TAG, "Failed to load Everaid packs", e);
            return Collections.emptyList();
        }
    }

    public static long installedAtMs(Context context) {
        try {
            File f = metaFile(context);
            if (!f.isFile()) {
                return 0L;
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
            JSONObject meta = new JSONObject(sb.toString());
            long at = meta.optLong("installedAtMs", 0L);
            if (at == 0L) {
                at = meta.optLong("downloadedAtMs", 0L);
            }
            return at;
        } catch (Exception e) {
            return 0L;
        }
    }

    /** @deprecated use {@link #installedAtMs(Context)} */
    @Deprecated
    public static long downloadedAtMs(Context context) {
        return installedAtMs(context);
    }

    /** Parse Everaid packs.json. Preserves title/body strings exactly as in JSON. */
    public static List<KidsafetyPack> parsePacks(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONArray packs = root.getJSONArray("packs");
        List<KidsafetyPack> out = new ArrayList<>(packs.length());
        for (int i = 0; i < packs.length(); i++) {
            JSONObject p = packs.getJSONObject(i);
            JSONArray stepsArr = p.optJSONArray("steps");
            List<KidsafetyStep> steps = new ArrayList<>();
            if (stepsArr != null) {
                for (int s = 0; s < stepsArr.length(); s++) {
                    JSONObject st = stepsArr.getJSONObject(s);
                    steps.add(new KidsafetyStep(
                            st.optString("id", ""),
                            st.optString("title", ""),
                            st.optString("body", ""),
                            st.optInt("timerSec", 0)));
                }
            }
            out.add(new KidsafetyPack(
                    p.optString("id", ""),
                    p.optString("umbrella", ""),
                    p.optString("title", ""),
                    p.optString("oneLiner", ""),
                    p.optString("cta", ""),
                    p.optString("urgency", ""),
                    p.optInt("etaMin", 0),
                    steps));
        }
        return out;
    }
}
