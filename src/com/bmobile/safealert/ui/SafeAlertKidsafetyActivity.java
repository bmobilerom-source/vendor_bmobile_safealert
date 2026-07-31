package com.bmobile.safealert.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.bmobile.safealert.R;
import com.bmobile.safealert.kidsafety.KidsafetyConstants;
import com.bmobile.safealert.kidsafety.KidsafetyPack;
import com.bmobile.safealert.kidsafety.KidsafetyPackAdapter;
import com.bmobile.safealert.kidsafety.KidsafetyPackDownloader;
import com.bmobile.safealert.kidsafety.KidsafetyPackStore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * KidSafety — reverse-engineered Everaid-style offline emergency guides.
 * Home grid → chat guide. No cloud AI. Steps never rewritten.
 */
public class SafeAlertKidsafetyActivity extends AppCompatActivity {
    public static final String ACTION_OPEN = KidsafetyConstants.ACTION_OPEN;
    public static final String EXTRA_TAB = "com.bmobile.safealert.kidsafety.TAB";
    public static final String TAB_GUIDES = "guides";
    public static final String TAB_HELPLINES = "helplines";
    public static final String TAB_KIDS = "kids";
    public static final String TAB_MORE = "more";

    private static final String FILTER_ALL = "ALL";
    private static final String[] CATEGORIES = {
            FILTER_ALL, "HEALTH", "SURVIVE", "FIX", "SPEAK"
    };

    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final List<KidsafetyPack> mAllPacks = new ArrayList<>();
    private final List<KidsafetyPack> mVisiblePacks = new ArrayList<>();

    private FrameLayout mContent;
    private TextView mTabGuides;
    private TextView mTabHelplines;
    private TextView mTabKids;
    private TextView mTabMore;

    private View mPaneGuides;
    private View mPaneHelplines;
    private View mPaneKids;
    private View mPaneMore;

    private KidsafetyPackAdapter mAdapter;
    private TextView mEmpty;
    private GridView mPackGrid;
    private LinearLayout mChips;
    private EditText mSearch;
    private String mCategory = FILTER_ALL;
    private String mQuery = "";

    private TextView mMoreStatus;
    private Button mDownload;
    private ProgressBar mProgress;

    private String mActiveTab = TAB_GUIDES;

    public static Intent createIntent(Context context) {
        Intent intent = new Intent(ACTION_OPEN);
        intent.setClass(context, SafeAlertKidsafetyActivity.class);
        return intent;
    }

    public static Intent createIntent(Context context, String tab) {
        Intent intent = createIntent(context);
        if (tab != null) {
            intent.putExtra(EXTRA_TAB, tab);
        }
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SafeAlertTheme.applyActivityTheme(this);
        setContentView(R.layout.kidsafety_activity);

        KidsafetyPackStore.ensureSeedInstalled(this);

        Toolbar toolbar = findViewById(R.id.kidsafety_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.kidsafety_title);
        }

        mContent = findViewById(R.id.kidsafety_content);
        mTabGuides = findViewById(R.id.kidsafety_tab_guides);
        mTabHelplines = findViewById(R.id.kidsafety_tab_helplines);
        mTabKids = findViewById(R.id.kidsafety_tab_kids);
        mTabMore = findViewById(R.id.kidsafety_tab_more);

        LayoutInflater inflater = LayoutInflater.from(this);
        mPaneGuides = inflater.inflate(R.layout.kidsafety_pane_guides, mContent, false);
        mPaneHelplines = inflater.inflate(R.layout.kidsafety_pane_helplines, mContent, false);
        mPaneKids = inflater.inflate(R.layout.kidsafety_pane_kids, mContent, false);
        mPaneMore = inflater.inflate(R.layout.kidsafety_pane_more, mContent, false);

        setupGuidesPane();
        setupHelplinesPane();
        setupKidsPane();
        setupMorePane();

        mTabGuides.setOnClickListener(v -> showTab(TAB_GUIDES));
        mTabHelplines.setOnClickListener(v -> showTab(TAB_HELPLINES));
        mTabKids.setOnClickListener(v -> showTab(TAB_KIDS));
        mTabMore.setOnClickListener(v -> showTab(TAB_MORE));

        String tab = getIntent() != null ? getIntent().getStringExtra(EXTRA_TAB) : null;
        if (tab == null && savedInstanceState != null) {
            tab = savedInstanceState.getString(EXTRA_TAB, TAB_GUIDES);
        }
        showTab(tab != null ? tab : TAB_GUIDES);
        reloadPacks();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(EXTRA_TAB, mActiveTab);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void setupGuidesPane() {
        mEmpty = mPaneGuides.findViewById(R.id.kidsafety_empty);
        mPackGrid = mPaneGuides.findViewById(R.id.kidsafety_pack_grid);
        mChips = mPaneGuides.findViewById(R.id.kidsafety_chips);
        mSearch = mPaneGuides.findViewById(R.id.kidsafety_search);

        mAdapter = new KidsafetyPackAdapter(this);
        mPackGrid.setAdapter(mAdapter);
        mPackGrid.setOnItemClickListener((parent, view, position, id) -> {
            KidsafetyPack pack = mAdapter.getItem(position);
            if (pack == null) {
                return;
            }
            if (pack.isPdfGuide()) {
                startActivity(SafeAlertKidsafetyPdfActivity.createIntent(this, pack.id));
            } else {
                startActivity(SafeAlertKidsafetyPackActivity.createIntent(this, pack.id));
            }
        });

        mSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                mQuery = s != null ? s.toString().trim() : "";
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        rebuildChips();
    }

    private void setupHelplinesPane() {
        LinearLayout list = mPaneHelplines.findViewById(R.id.kidsafety_helpline_list);
        list.removeAllViews();
        addHelpline(list, R.string.safealert_helpline_112_name,
                R.string.safealert_helpline_112_desc, "112");
        addHelpline(list, R.string.safealert_helpline_116111_name,
                R.string.safealert_helpline_116111_desc, "116111");
        addHelpline(list, R.string.safealert_helpline_116006_name,
                R.string.safealert_helpline_116006_desc, "116006");
        addHelpline(list, R.string.safealert_helpline_uk_refuge_name,
                R.string.safealert_helpline_uk_refuge_desc, "08082000247");
    }

    private void addHelpline(LinearLayout parent, int nameRes, int descRes, String number) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackgroundResource(R.drawable.kidsafety_card_bg);
        row.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        row.setLayoutParams(lp);
        row.setClickable(true);
        row.setFocusable(true);

        TextView name = new TextView(this);
        name.setText(nameRes);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(ContextCompat.getColor(this, R.color.kidsafety_text));
        row.addView(name);

        TextView desc = new TextView(this);
        desc.setText(descRes);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        desc.setTextColor(ContextCompat.getColor(this, R.color.kidsafety_text_secondary));
        desc.setPadding(0, dp(4), 0, 0);
        row.addView(desc);

        TextView tel = new TextView(this);
        tel.setText(getString(R.string.kidsafety_tap_to_dial, number));
        tel.setTextColor(ContextCompat.getColor(this, R.color.safealert_primary));
        tel.setPadding(0, dp(6), 0, 0);
        row.addView(tel);

        row.setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number))));
        parent.addView(row);
    }

    private void setupKidsPane() {
        LinearLayout points = mPaneKids.findViewById(R.id.kidsafety_kids_points);
        points.removeAllViews();
        int[] texts = {
                R.string.safealert_child_intro,
                R.string.safealert_child_shake,
                R.string.safealert_child_sms,
                R.string.safealert_child_siren,
                R.string.safealert_child_112,
                R.string.safealert_child_rules_ok,
                R.string.safealert_child_rules_not,
        };
        for (int res : texts) {
            TextView tv = new TextView(this);
            tv.setText(res);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tv.setTextColor(ContextCompat.getColor(this, R.color.kidsafety_text));
            tv.setBackgroundResource(R.drawable.kidsafety_card_bg);
            tv.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            tv.setLayoutParams(lp);
            points.addView(tv);
        }

        Button call = mPaneKids.findViewById(R.id.kidsafety_kids_call_helpline);
        call.setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:116111"))));
    }

    private void setupMorePane() {
        mMoreStatus = mPaneMore.findViewById(R.id.kidsafety_more_status);
        mDownload = mPaneMore.findViewById(R.id.kidsafety_download);
        mProgress = mPaneMore.findViewById(R.id.kidsafety_progress);
        mDownload.setText(R.string.kidsafety_optional_update);
        mDownload.setOnClickListener(v -> startOptionalUpdate());
        refreshMoreStatus();
    }

    private void showTab(String tab) {
        mActiveTab = tab != null ? tab : TAB_GUIDES;
        mContent.removeAllViews();
        View pane;
        int titleRes;
        switch (mActiveTab) {
            case TAB_HELPLINES:
                pane = mPaneHelplines;
                titleRes = R.string.kidsafety_nav_helplines;
                break;
            case TAB_KIDS:
                pane = mPaneKids;
                titleRes = R.string.kidsafety_nav_kids;
                break;
            case TAB_MORE:
                pane = mPaneMore;
                titleRes = R.string.kidsafety_nav_more;
                refreshMoreStatus();
                break;
            case TAB_GUIDES:
            default:
                pane = mPaneGuides;
                titleRes = R.string.kidsafety_title;
                applyFilter();
                break;
        }
        mContent.addView(pane);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(titleRes);
        }
        styleTab(mTabGuides, TAB_GUIDES.equals(mActiveTab));
        styleTab(mTabHelplines, TAB_HELPLINES.equals(mActiveTab));
        styleTab(mTabKids, TAB_KIDS.equals(mActiveTab));
        styleTab(mTabMore, TAB_MORE.equals(mActiveTab));
    }

    private void styleTab(TextView tab, boolean selected) {
        tab.setTextColor(ContextCompat.getColor(this,
                selected ? R.color.kidsafety_nav_selected : R.color.kidsafety_nav_unselected));
        tab.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private void rebuildChips() {
        mChips.removeAllViews();
        for (String category : CATEGORIES) {
            TextView chip = new TextView(this);
            chip.setText(categoryLabel(category));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setGravity(Gravity.CENTER);
            chip.setClickable(true);
            chip.setFocusable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                mCategory = category;
                rebuildChips();
                applyFilter();
            });
            boolean selected = mCategory.equals(category);
            chip.setBackgroundResource(selected
                    ? R.drawable.kidsafety_chip_bg_selected
                    : R.drawable.kidsafety_chip_bg);
            chip.setTextColor(ContextCompat.getColor(this,
                    selected ? R.color.kidsafety_chip_text_selected
                            : R.color.kidsafety_chip_text_unselected));
            mChips.addView(chip);
        }
    }

    private String categoryLabel(String category) {
        switch (category) {
            case "HEALTH":
                return getString(R.string.kidsafety_cat_health);
            case "SURVIVE":
                return getString(R.string.kidsafety_cat_survive);
            case "FIX":
                return getString(R.string.kidsafety_cat_fix);
            case "SPEAK":
                return getString(R.string.kidsafety_cat_speak);
            case FILTER_ALL:
            default:
                return getString(R.string.kidsafety_cat_all);
        }
    }

    private void reloadPacks() {
        mAllPacks.clear();
        mAllPacks.addAll(KidsafetyPackStore.loadPacks(this));
        applyFilter();
        refreshMoreStatus();
    }

    private void applyFilter() {
        mVisiblePacks.clear();
        String q = mQuery.toLowerCase(Locale.US);
        for (KidsafetyPack pack : mAllPacks) {
            if (!FILTER_ALL.equals(mCategory)
                    && !mCategory.equalsIgnoreCase(pack.umbrella)) {
                continue;
            }
            if (!q.isEmpty()) {
                String hay = (pack.title + " " + pack.oneLiner + " " + pack.umbrella
                        + " " + pack.cta).toLowerCase(Locale.US);
                if (!hay.contains(q)) {
                    continue;
                }
            }
            mVisiblePacks.add(pack);
        }
        mAdapter.setPacks(mVisiblePacks);

        boolean empty = mVisiblePacks.isEmpty();
        mEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        mPackGrid.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (mAllPacks.isEmpty()) {
            mEmpty.setText(R.string.kidsafety_empty_guides);
        } else if (empty) {
            mEmpty.setText(R.string.kidsafety_filter_empty);
        }
    }

    private void refreshMoreStatus() {
        if (mMoreStatus == null) {
            return;
        }
        long at = KidsafetyPackStore.installedAtMs(this);
        CharSequence when = at > 0
                ? DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS)
                : getString(R.string.kidsafety_status_unknown_time);
        mMoreStatus.setText(getString(R.string.kidsafety_status_ready,
                mAllPacks.size(), when));
    }

    private void startOptionalUpdate() {
        setUpdating(true);
        KidsafetyPackDownloader.downloadAsync(this, new KidsafetyPackDownloader.Callback() {
            @Override
            public void onSuccess(int packCount) {
                mMain.post(() -> {
                    setUpdating(false);
                    Toast.makeText(SafeAlertKidsafetyActivity.this,
                            getString(R.string.kidsafety_download_ok, packCount),
                            Toast.LENGTH_SHORT).show();
                    reloadPacks();
                    showTab(TAB_GUIDES);
                });
            }

            @Override
            public void onError(String message) {
                mMain.post(() -> {
                    setUpdating(false);
                    Toast.makeText(SafeAlertKidsafetyActivity.this,
                            getString(R.string.kidsafety_download_fail, message),
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void setUpdating(boolean updating) {
        if (mProgress != null) {
            mProgress.setVisibility(updating ? View.VISIBLE : View.GONE);
        }
        if (mDownload != null) {
            mDownload.setEnabled(!updating);
            mDownload.setText(updating
                    ? R.string.kidsafety_downloading
                    : R.string.kidsafety_optional_update);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
