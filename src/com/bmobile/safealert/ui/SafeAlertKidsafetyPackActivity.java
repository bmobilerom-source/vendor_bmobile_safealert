package com.bmobile.safealert.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.bmobile.safealert.R;
import com.bmobile.safealert.kidsafety.KidsafetyPack;
import com.bmobile.safealert.kidsafety.KidsafetyPackStore;
import com.bmobile.safealert.kidsafety.KidsafetyStep;

/**
 * Everaid-style Chat/Guide: steps revealed as bubbles, optional timers.
 * Step title/body are always verbatim from the seed pack.
 */
public class SafeAlertKidsafetyPackActivity extends AppCompatActivity {
    public static final String EXTRA_PACK_ID = "com.bmobile.safealert.kidsafety.PACK_ID";

    private KidsafetyPack mPack;
    private LinearLayout mMessages;
    private ScrollView mScroll;
    private Button mNext;
    private TextView mTimerView;
    private int mStepIndex = -1;
    private CountDownTimer mTimer;
    private final Handler mMain = new Handler(Looper.getMainLooper());

    public static Intent createIntent(Context context, String packId) {
        Intent intent = new Intent(context, SafeAlertKidsafetyPackActivity.class);
        intent.putExtra(EXTRA_PACK_ID, packId);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SafeAlertTheme.applyActivityTheme(this);
        setContentView(R.layout.kidsafety_chat_activity);

        String packId = getIntent() != null ? getIntent().getStringExtra(EXTRA_PACK_ID) : null;
        mPack = KidsafetyPackStore.findById(this, packId);
        if (mPack == null) {
            Toast.makeText(this, R.string.kidsafety_pack_missing, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        Toolbar toolbar = findViewById(R.id.kidsafety_chat_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.kidsafety_nav_guides);
        }

        TextView title = findViewById(R.id.kidsafety_chat_title);
        TextView meta = findViewById(R.id.kidsafety_chat_meta);
        title.setText(mPack.title);
        meta.setText(getString(R.string.kidsafety_pack_meta_fmt,
                mPack.umbrella, mPack.urgency,
                mPack.etaMin > 0
                        ? getString(R.string.kidsafety_eta_min, mPack.etaMin)
                        : mPack.cta));

        mMessages = findViewById(R.id.kidsafety_chat_messages);
        mScroll = findViewById(R.id.kidsafety_chat_scroll);
        mNext = findViewById(R.id.kidsafety_chat_next);
        mTimerView = findViewById(R.id.kidsafety_chat_timer);

        // Intro bubble (not rewriting pack content — UI chrome only).
        addSystemBubble(mPack.oneLiner.isEmpty()
                ? getString(R.string.kidsafety_chat_intro_fallback)
                : mPack.oneLiner);
        addSystemBubble(getString(R.string.kidsafety_verbatim_notice));

        String startCta = mPack.cta.isEmpty()
                ? getString(R.string.kidsafety_chat_start)
                : mPack.cta;
        mNext.setText(startCta);
        mNext.setOnClickListener(v -> advance());

        findViewById(R.id.kidsafety_chat_call).setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))));
    }

    private void advance() {
        cancelTimer();
        mStepIndex++;
        if (mStepIndex >= mPack.steps.size()) {
            addSystemBubble(getString(R.string.kidsafety_chat_done));
            mNext.setText(R.string.kidsafety_chat_close);
            mNext.setOnClickListener(v -> finish());
            mTimerView.setVisibility(View.GONE);
            scrollToBottom();
            return;
        }

        KidsafetyStep step = mPack.steps.get(mStepIndex);
        // Verbatim step title + body — never rewrite.
        addStepBubble(mStepIndex + 1, step);

        if (mStepIndex + 1 >= mPack.steps.size()) {
            mNext.setText(R.string.kidsafety_chat_finish);
        } else {
            mNext.setText(R.string.kidsafety_chat_next);
        }

        if (step.timerSec > 0) {
            startTimer(step.timerSec);
        } else {
            mTimerView.setVisibility(View.GONE);
        }
        scrollToBottom();
    }

    private void addSystemBubble(String text) {
        TextView bubble = new TextView(this);
        bubble.setText(text);
        bubble.setTextColor(ContextCompat.getColor(this, R.color.kidsafety_text_secondary));
        bubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        bubble.setBackgroundResource(R.drawable.kidsafety_bubble_bg);
        bubble.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        bubble.setLayoutParams(lp);
        mMessages.addView(bubble);
    }

    private void addStepBubble(int number, KidsafetyStep step) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.kidsafety_bubble_bg);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        box.setLayoutParams(lp);

        TextView title = new TextView(this);
        title.setText(getString(R.string.kidsafety_step_numbered, number, step.title));
        title.setTextColor(ContextCompat.getColor(this, R.color.safealert_primary));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);

        TextView body = new TextView(this);
        body.setText(step.body);
        body.setTextColor(ContextCompat.getColor(this, R.color.kidsafety_text));
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        body.setPadding(0, dp(6), 0, 0);
        box.addView(body);

        mMessages.addView(box);
    }

    private void startTimer(int seconds) {
        mTimerView.setVisibility(View.VISIBLE);
        mTimer = new CountDownTimer(seconds * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                int sec = (int) Math.ceil(millisUntilFinished / 1000.0);
                mTimerView.setText(getString(R.string.kidsafety_timer_running, sec));
            }

            @Override
            public void onFinish() {
                mTimerView.setText(R.string.kidsafety_timer_done);
            }
        };
        mTimer.start();
    }

    private void cancelTimer() {
        if (mTimer != null) {
            mTimer.cancel();
            mTimer = null;
        }
    }

    private void scrollToBottom() {
        mMain.post(() -> mScroll.fullScroll(View.FOCUS_DOWN));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        cancelTimer();
        super.onDestroy();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
