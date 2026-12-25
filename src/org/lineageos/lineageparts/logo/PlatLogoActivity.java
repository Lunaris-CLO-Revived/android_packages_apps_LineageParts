/*
 * Copyright (C) 2026 Lunaris CLO
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.lineageos.lineageparts.logo;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemProperties;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.util.Random;

/**
 * Lunaris CLO Easter egg: displays the lunar emblem and launches the retro
 * pixel space shooter on either a long-press or 5 rapid taps on the emblem.
 */
public class PlatLogoActivity extends Activity {

    private LogoView mLogoView;
    private SpaceShooterView mGameView;
    private boolean mInGame;
    private OnBackInvokedCallback mBackCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mLogoView = new LogoView(this, this::launchGame);
        setContentView(mLogoView);
        hideSystemBars();

        mBackCallback = () -> {
            if (mInGame) {
                returnToLogo();
            } else {
                finish();
            }
        };
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, mBackCallback);
    }

    private void hideSystemBars() {
        WindowInsetsController controller = getWindow().getInsetsController();
        if (controller != null) {
            controller.hide(WindowInsets.Type.systemBars());
            controller.setSystemBarsBehavior(
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    private void launchGame() {
        if (mInGame) return;
        mInGame = true;
        mLogoView.pause();
        if (mGameView == null) {
            mGameView = new SpaceShooterView(this, this::returnToLogo);
        }
        mGameView.resetToTitle();
        setContentView(mGameView);
        hideSystemBars();
        mGameView.resume();
    }

    private void returnToLogo() {
        if (!mInGame) return;
        mInGame = false;
        if (mGameView != null) {
            mGameView.pause();
        }
        mLogoView.resetState();
        setContentView(mLogoView);
        hideSystemBars();
        mLogoView.resume();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemBars();
        if (mInGame && mGameView != null) {
            mGameView.resume();
        } else if (mLogoView != null) {
            mLogoView.resume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mLogoView != null) {
            mLogoView.pause();
        }
        if (mGameView != null) {
            mGameView.pause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mBackCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(mBackCallback);
        }
        if (mLogoView != null) {
            mLogoView.destroy();
        }
        if (mGameView != null) {
            mGameView.destroy();
        }
    }

    private static final class LogoView extends View implements Choreographer.FrameCallback {

        private static final int TAPS_TO_LAUNCH = 5;
        private static final long TAP_RESET_MS = 1500L;
        private static final long LONG_PRESS_MS = 600L;
        private static final long WARP_DURATION_MS = 280L;
        private static final int STAR_COUNT = 72;

        private final Runnable mOnTrigger;
        private final Handler mHandler = new Handler(Looper.getMainLooper());
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mCutPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path mMoonPath = new Path();
        private final Path mStarPath = new Path();
        private final RectF mOval = new RectF();

        private final float[] mStarX = new float[STAR_COUNT];
        private final float[] mStarY = new float[STAR_COUNT];
        private final float[] mStarSpeed = new float[STAR_COUNT];
        private final float[] mStarAlpha = new float[STAR_COUNT];

        private final String mVersion;
        private int mWidth;
        private int mHeight;
        private float mDensity;
        private float mEmblemRadius;

        private boolean mRunning;
        private long mLastFrameNs;
        private float mTime;

        private int mTapCount;
        private long mLastTapMs;
        private float mPulse;
        private float mRipple;

        private boolean mHolding;
        private float mHoldProgress;
        private boolean mWarping;
        private float mWarpProgress;

        private final Runnable mResetTapRunnable = () -> mTapCount = 0;

        LogoView(Context context, Runnable onTrigger) {
            super(context);
            mOnTrigger = onTrigger;
            mDensity = context.getResources().getDisplayMetrics().density;
            String ver = SystemProperties.get("ro.lunaris.build.version", "");
            mVersion = ver.isEmpty() ? "CLO" : "v" + ver;

            mCutPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));

            mRingPaint.setStyle(Paint.Style.STROKE);
            mRingPaint.setStrokeCap(Paint.Cap.ROUND);

            mTextPaint.setTextAlign(Paint.Align.CENTER);
            mTextPaint.setTypeface(Typeface.MONOSPACE);

            Random rng = new Random(1337L);
            for (int i = 0; i < STAR_COUNT; i++) {
                mStarX[i] = rng.nextFloat();
                mStarY[i] = rng.nextFloat();
                mStarSpeed[i] = 0.015f + rng.nextFloat() * 0.055f;
                mStarAlpha[i] = 0.2f + rng.nextFloat() * 0.65f;
            }
        }

        void resetState() {
            mTapCount = 0;
            mHolding = false;
            mHoldProgress = 0f;
            mWarping = false;
            mWarpProgress = 0f;
            mPulse = 0f;
            mRipple = 0f;
            mHandler.removeCallbacks(mResetTapRunnable);
        }

        void resume() {
            if (mRunning) return;
            mRunning = true;
            mLastFrameNs = 0L;
            Choreographer.getInstance().postFrameCallback(this);
        }

        void pause() {
            if (!mRunning) return;
            mRunning = false;
            mHolding = false;
            Choreographer.getInstance().removeFrameCallback(this);
        }

        void destroy() {
            pause();
            mHandler.removeCallbacksAndMessages(null);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            mWidth = w;
            mHeight = h;
            mEmblemRadius = Math.min(w, h) * 0.16f;
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!mRunning) return;
            float dt = mLastFrameNs == 0L ? 0.016f
                    : Math.min(0.05f, (frameTimeNanos - mLastFrameNs) / 1_000_000_000f);
            mLastFrameNs = frameTimeNanos;
            mTime += dt;

            float warpMult = mWarping ? (1f + mWarpProgress * 22f) : 1f;
            for (int i = 0; i < STAR_COUNT; i++) {
                mStarY[i] += mStarSpeed[i] * dt * warpMult;
                if (mStarY[i] > 1.02f) {
                    mStarY[i] -= 1.04f;
                }
            }

            if (mPulse > 0f) {
                mPulse = Math.max(0f, mPulse - dt * 3.8f);
            }
            if (mRipple > 0f) {
                mRipple = Math.max(0f, mRipple - dt * 2.1f);
            }

            if (mHolding && !mWarping) {
                mHoldProgress = Math.min(1f, mHoldProgress + dt * 1000f / LONG_PRESS_MS);
                if (mHoldProgress >= 1f) {
                    mHolding = false;
                    beginWarp();
                }
            } else if (!mWarping && mHoldProgress > 0f) {
                mHoldProgress = Math.max(0f, mHoldProgress - dt * 4f);
            }

            if (mWarping) {
                mWarpProgress = Math.min(1f, mWarpProgress + dt * 1000f / WARP_DURATION_MS);
                if (mWarpProgress >= 1f) {
                    mWarping = false;
                    mOnTrigger.run();
                    return;
                }
            }

            invalidate();
            Choreographer.getInstance().postFrameCallback(this);
        }

        private void beginWarp() {
            mWarping = true;
            mWarpProgress = 0f;
            mHandler.removeCallbacks(mResetTapRunnable);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }

        private boolean hitEmblem(float x, float y) {
            float dx = x - mWidth * 0.5f;
            float dy = y - mHeight * 0.46f;
            float r = mEmblemRadius * 1.45f;
            return dx * dx + dy * dy <= r * r;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (mWarping) return true;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (hitEmblem(event.getX(), event.getY())) {
                        mHolding = true;
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (mHolding) {
                        mHolding = false;
                        if (mHoldProgress < 0.85f && hitEmblem(event.getX(), event.getY())) {
                            long now = System.currentTimeMillis();
                            if (now - mLastTapMs > TAP_RESET_MS) {
                                mTapCount = 0;
                            }
                            mLastTapMs = now;
                            mTapCount++;
                            mPulse = 1f;
                            mRipple = 1f;
                            mHandler.removeCallbacks(mResetTapRunnable);
                            mHandler.postDelayed(mResetTapRunnable, TAP_RESET_MS);
                            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                            if (mTapCount >= TAPS_TO_LAUNCH) {
                                mTapCount = 0;
                                beginWarp();
                            }
                        }
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    mHolding = false;
                    return true;
                default:
                    return true;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawColor(0xFF060911);
            if (mWidth == 0 || mHeight == 0) return;

            float cx = mWidth * 0.5f;
            float cy = mHeight * 0.46f;

            // Drifting retro starfield (stretches into warp streaks on launch).
            float streak = mWarping ? mWarpProgress * 26f * mDensity : 0f;
            for (int i = 0; i < STAR_COUNT; i++) {
                float sx = mStarX[i] * mWidth;
                float sy = mStarY[i] * mHeight;
                float twinkle = 0.72f + 0.28f * (float) Math.sin(mTime * 2.2f + i * 1.7f);
                int alpha = Math.min(255, (int) (mStarAlpha[i] * twinkle * 255f));
                mPaint.setColor(Color.argb(alpha, 210, 224, 245));
                float sz = (i % 5 == 0 ? 2.2f : 1.3f) * mDensity;
                if (streak > 0.5f) {
                    canvas.drawRect(sx - sz * 0.5f, sy - streak, sx + sz * 0.5f, sy + sz * 0.5f,
                            mPaint);
                } else {
                    canvas.drawRect(sx - sz * 0.5f, sy - sz * 0.5f, sx + sz * 0.5f, sy + sz * 0.5f,
                            mPaint);
                }
            }

            float breathe = 1f + 0.025f * (float) Math.sin(mTime * 1.6f);
            float warpScale = mWarping ? (1f - mWarpProgress * 0.85f) : 1f;
            float r = mEmblemRadius * breathe * (1f + mPulse * 0.1f) * warpScale;
            int uiAlpha = mWarping ? (int) ((1f - mWarpProgress) * 255f) : 255;

            // Subtle orbital ring.
            mRingPaint.setStrokeWidth(1.5f * mDensity);
            mRingPaint.setColor(Color.argb((int) (uiAlpha * 0.22f), 140, 178, 224));
            canvas.drawCircle(cx, cy, r * 1.48f, mRingPaint);

            // Tap ripple ring.
            if (mRipple > 0.01f && !mWarping) {
                float rp = 1f - mRipple;
                mRingPaint.setStrokeWidth((2.5f * mRipple + 0.5f) * mDensity);
                mRingPaint.setColor(Color.argb((int) (mRipple * 180f), 196, 220, 250));
                canvas.drawCircle(cx, cy, mEmblemRadius * (1.15f + rp * 0.9f), mRingPaint);
            }

            // Long-press charge arc (or tap-progress arc).
            float progress = Math.max(mHoldProgress, (float) mTapCount / TAPS_TO_LAUNCH);
            if (progress > 0.01f && !mWarping) {
                mRingPaint.setStrokeWidth(3f * mDensity);
                mRingPaint.setColor(Color.argb(235, 130, 212, 255));
                float arcR = mEmblemRadius * 1.48f;
                mOval.set(cx - arcR, cy - arcR, cx + arcR, cy + arcR);
                canvas.drawArc(mOval, -90f, progress * 360f, false, mRingPaint);
            }

            // Emblem disc with Lunaris crescent moon + 4-point star cutout.
            int saved = canvas.saveLayer(cx - r * 1.2f, cy - r * 1.2f,
                    cx + r * 1.2f, cy + r * 1.2f, null);
            mPaint.setColor(Color.argb(uiAlpha, 234, 240, 248));
            mMoonPath.reset();
            mMoonPath.addCircle(cx, cy, r, Path.Direction.CW);
            canvas.drawPath(mMoonPath, mPaint);

            // Crescent shadow cutout (matches GameSpace Lunaris mark).
            canvas.drawCircle(cx + r * 0.44f, cy - r * 0.30f, r * 0.86f, mCutPaint);
            canvas.restoreToCount(saved);

            // Four-point star nestled inside the crescent cavity.
            float sx = cx + r * 0.56f;
            float sy = cy - r * 0.40f;
            float outer = r * 0.28f;
            float inner = outer * 0.28f;
            mStarPath.reset();
            mStarPath.moveTo(sx, sy - outer);
            mStarPath.lineTo(sx + inner, sy - inner);
            mStarPath.lineTo(sx + outer, sy);
            mStarPath.lineTo(sx + inner, sy + inner);
            mStarPath.lineTo(sx, sy + outer);
            mStarPath.lineTo(sx - inner, sy + inner);
            mStarPath.lineTo(sx - outer, sy);
            mStarPath.lineTo(sx - inner, sy - inner);
            mStarPath.close();
            mPaint.setColor(Color.argb(uiAlpha, 234, 240, 248));
            canvas.drawPath(mStarPath, mPaint);

            // Minimal wordmark below emblem.
            mTextPaint.setColor(Color.argb((int) (uiAlpha * 0.9f), 226, 234, 246));
            mTextPaint.setTextSize(17f * mDensity);
            mTextPaint.setLetterSpacing(0.32f);
            canvas.drawText("LUNARIS CLO", cx, cy + mEmblemRadius * 2.15f, mTextPaint);

            mTextPaint.setColor(Color.argb((int) (uiAlpha * 0.46f), 160, 184, 214));
            mTextPaint.setTextSize(12f * mDensity);
            mTextPaint.setLetterSpacing(0.22f);
            canvas.drawText(mVersion, cx, cy + mEmblemRadius * 2.52f, mTextPaint);
        }
    }
}
