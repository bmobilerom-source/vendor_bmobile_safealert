package com.bmobile.safealert.service;

/**
 * Reliable shake pattern detector for SOS.
 *
 * Uses a gravity low-pass filter and linear acceleration (high-pass) instead of
 * {@code sqrt(x²+y²+z²) − g}, which stays near zero during rotation-heavy shakes.
 * Requires multiple peaks within a short window so pocket bumps do not fire SOS.
 */
final class ShakeDetector {

    /** Low-pass coefficient — higher = slower gravity estimate, stabler baseline. */
    private static final float GRAVITY_ALPHA = 0.82f;

    private final float mPeakThreshold;
    private final int mRequiredPeaks;
    private final long mPatternWindowMs;
    private final long mMinPeakGapMs;

    private final float[] mGravity = new float[3];
    private boolean mGravityInitialized;

    private int mPeakCount;
    private long mFirstPeakMs;
    private long mLastPeakMs;
    private float mLastLinearAccel;

    ShakeDetector(float peakThreshold, int requiredPeaks, long patternWindowMs, long minPeakGapMs) {
        mPeakThreshold = peakThreshold;
        mRequiredPeaks = Math.max(1, requiredPeaks);
        mPatternWindowMs = patternWindowMs;
        mMinPeakGapMs = minPeakGapMs;
    }

    /**
     * @param nowMs {@link android.os.SystemClock#elapsedRealtime()}
     * @return {@code true} when the configured shake pattern is complete
     */
    boolean onSensorSample(float x, float y, float z, long nowMs) {
        updateGravity(x, y, z);

        final float dx = x - mGravity[0];
        final float dy = y - mGravity[1];
        final float dz = z - mGravity[2];
        mLastLinearAccel = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (mLastLinearAccel < mPeakThreshold) {
            return false;
        }
        if (mLastPeakMs != 0 && nowMs - mLastPeakMs < mMinPeakGapMs) {
            return false;
        }

        mLastPeakMs = nowMs;
        if (mPeakCount == 0 || nowMs - mFirstPeakMs > mPatternWindowMs) {
            mPeakCount = 1;
            mFirstPeakMs = nowMs;
            return false;
        }

        mPeakCount++;
        if (mPeakCount < mRequiredPeaks) {
            return false;
        }

        resetPattern();
        return true;
    }

    float getLastLinearAccel() {
        return mLastLinearAccel;
    }

    float getPeakThreshold() {
        return mPeakThreshold;
    }

    void resetPattern() {
        mPeakCount = 0;
        mFirstPeakMs = 0;
    }

    void resetAll() {
        resetPattern();
        mLastPeakMs = 0;
        mGravityInitialized = false;
    }

    private void updateGravity(float x, float y, float z) {
        if (!mGravityInitialized) {
            mGravity[0] = x;
            mGravity[1] = y;
            mGravity[2] = z;
            mGravityInitialized = true;
            return;
        }
        mGravity[0] = GRAVITY_ALPHA * mGravity[0] + (1f - GRAVITY_ALPHA) * x;
        mGravity[1] = GRAVITY_ALPHA * mGravity[1] + (1f - GRAVITY_ALPHA) * y;
        mGravity[2] = GRAVITY_ALPHA * mGravity[2] + (1f - GRAVITY_ALPHA) * z;
    }
}
