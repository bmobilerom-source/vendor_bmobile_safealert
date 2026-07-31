package com.bmobile.safealert.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.bmobile.safealert.R;
import com.bmobile.safealert.kidsafety.KidsafetyPack;
import com.bmobile.safealert.kidsafety.KidsafetyPackStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Shows a Help Kit onepager PDF verbatim. Sized ~8% larger than the screen width
 * for readability (scroll to see edges if needed).
 */
public class SafeAlertKidsafetyPdfActivity extends AppCompatActivity {
    private static final String TAG = "KidsafetyPdf";
    public static final String EXTRA_PACK_ID = "com.bmobile.safealert.kidsafety.PACK_ID";

    /** Make page larger than content width for easier reading (8% + another 6%). */
    private static final float DISPLAY_BOOST = 1.08f * 1.06f;
    /** Extra render scale for sharp text on high-DPI panels. */
    private static final float RENDER_SHARPNESS = 2.5f;

    private PdfRenderer mRenderer;
    private ParcelFileDescriptor mFd;

    public static Intent createIntent(Context context, String packId) {
        Intent intent = new Intent(context, SafeAlertKidsafetyPdfActivity.class);
        intent.putExtra(EXTRA_PACK_ID, packId);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SafeAlertTheme.applyActivityTheme(this);
        setContentView(R.layout.kidsafety_pdf_activity);

        String packId = getIntent() != null ? getIntent().getStringExtra(EXTRA_PACK_ID) : null;
        KidsafetyPack pack = KidsafetyPackStore.findById(this, packId);
        if (pack == null || !pack.isPdfGuide()) {
            Toast.makeText(this, R.string.kidsafety_pack_missing, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        Toolbar toolbar = findViewById(R.id.kidsafety_pdf_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(pack.title);
        }

        Button call = findViewById(R.id.kidsafety_pdf_call);
        call.setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))));

        LinearLayout pages = findViewById(R.id.kidsafety_pdf_pages);
        android.view.View scroll = findViewById(R.id.kidsafety_pdf_scroll);
        try {
            File pdf = copyAssetToCache(pack.pdfAsset);
            mFd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY);
            mRenderer = new PdfRenderer(mFd);
        } catch (Exception e) {
            Log.e(TAG, "Failed to open PDF " + pack.pdfAsset, e);
            Toast.makeText(this, R.string.kidsafety_pdf_error, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        scroll.post(() -> {
            try {
                DisplayMetrics metrics = getResources().getDisplayMetrics();
                int contentWidth = scroll.getWidth();
                if (contentWidth <= 0) {
                    contentWidth = Math.max(1, metrics.widthPixels - dp(8));
                }
                int displayWidth = Math.round(contentWidth * DISPLAY_BOOST);
                pages.removeAllViews();
                for (int i = 0; i < mRenderer.getPageCount(); i++) {
                    pages.addView(renderPage(i, displayWidth, metrics.densityDpi));
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to render PDF", e);
                Toast.makeText(this, R.string.kidsafety_pdf_error, Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    private ImageView renderPage(int index, int displayWidthPx, int densityDpi)
            throws Exception {
        PdfRenderer.Page page = mRenderer.openPage(index);
        float fitScale = (float) displayWidthPx / (float) Math.max(1, page.getWidth());
        float renderScale = fitScale * RENDER_SHARPNESS;

        int bitmapW = Math.max(1, Math.round(page.getWidth() * renderScale));
        int bitmapH = Math.max(1, Math.round(page.getHeight() * renderScale));
        final int maxPixels = 8_000_000;
        if ((long) bitmapW * bitmapH > maxPixels) {
            float shrink = (float) Math.sqrt(maxPixels / ((double) bitmapW * bitmapH));
            bitmapW = Math.max(1, Math.round(bitmapW * shrink));
            bitmapH = Math.max(1, Math.round(bitmapH * shrink));
            renderScale = (float) bitmapW / (float) page.getWidth();
        }

        Bitmap bitmap = Bitmap.createBitmap(bitmapW, bitmapH, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.WHITE);
        Matrix matrix = new Matrix();
        matrix.setScale(renderScale, renderScale);
        page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
        page.close();

        // Density so ImageView draws at displayWidthPx (sharp on high-DPI).
        bitmap.setDensity(Math.round(densityDpi * RENDER_SHARPNESS));

        ImageView image = new ImageView(this);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_START);
        image.setImageBitmap(bitmap);
        // Explicit pixel width = 108% of screen content so text is larger; pan horizontally.
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                displayWidthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        image.setLayoutParams(lp);
        image.setMinimumWidth(displayWidthPx);
        image.setContentDescription(getString(R.string.kidsafety_pdf_page, index + 1));
        return image;
    }

    private File copyAssetToCache(String assetPath) throws Exception {
        File dir = new File(getCacheDir(), "helpkit");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("cache dir");
        }
        String name = assetPath.contains("/")
                ? assetPath.substring(assetPath.lastIndexOf('/') + 1)
                : assetPath;
        File out = new File(dir, name);
        try (InputStream in = getAssets().open(assetPath);
                FileOutputStream fos = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) >= 0) {
                fos.write(buf, 0, n);
            }
        }
        return out;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        try {
            if (mRenderer != null) {
                mRenderer.close();
            }
        } catch (Exception ignored) {
        }
        try {
            if (mFd != null) {
                mFd.close();
            }
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
