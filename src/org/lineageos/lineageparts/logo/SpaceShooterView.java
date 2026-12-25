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

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.view.Choreographer;
import android.view.DisplayCutout;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight retro pixel-art space shooter rendered into a virtual ARGB buffer
 * and upscaled with nearest-neighbor filtering. Zero bitmap/audio assets required.
 */
final class SpaceShooterView extends View implements Choreographer.FrameCallback {

    private static final int GRID_W = 96;
    private static final int STATE_TITLE = 0;
    private static final int STATE_PLAYING = 1;
    private static final int STATE_GAMEOVER = 2;

    private static final int MAX_BULLETS = 48;
    private static final int MAX_ENEMIES = 32;
    private static final int MAX_PARTICLES = 96;
    private static final int MAX_POWERUPS = 6;
    private static final int MAX_POPUPS = 10;
    private static final int STAR_COUNT = 54;

    private static final int ENEMY_SCOUT = 0;
    private static final int ENEMY_INTERCEPTOR = 1;
    private static final int ENEMY_ASTEROID = 2;
    private static final int ENEMY_BOSS = 3;

    private static final int PWR_SHIELD = 0;
    private static final int PWR_WEAPON = 1;
    private static final int PWR_LIFE = 2;

    private static final int COL_BG = 0xFF060911;
    private static final int COL_PLAYER = 0xFFEAF2FF;
    private static final int COL_PLAYER_ACCENT = 0xFF66D9FF;
    private static final int COL_THRUST_A = 0xFFFFB74D;
    private static final int COL_THRUST_B = 0xFFFF5252;
    private static final int COL_BULLET_P = 0xFF80F0FF;
    private static final int COL_BULLET_E = 0xFFFF6B81;
    private static final int COL_SCOUT = 0xFF7AE582;
    private static final int COL_INTERCEPTOR = 0xFFFFB347;
    private static final int COL_ASTEROID = 0xFF9EAAB8;
    private static final int COL_BOSS = 0xFFFF5C8A;
    private static final int COL_BOSS_CORE = 0xFFFFF0A5;
    private static final int COL_SHIELD = 0xFF56CCF2;
    private static final int COL_WEAPON = 0xFFFFD166;
    private static final int COL_LIFE = 0xFFFF5C8A;
    private static final int COL_WHITE = 0xFFF4F7FC;
    private static final int COL_DIM = 0xFF7B8FA8;
    private static final int COL_ALERT = 0xFFFF6B6B;

    // 7x7 player starfighter sprite.
    private static final String[] SPRITE_PLAYER = {
        "...A...",
        "..AAA..",
        "..ABA..",
        ".AABAA.",
        "AAABAAA",
        "A.AAA.A",
        "..A.A..",
    };

    // 7x5 scout invader sprites (2 animation frames).
    private static final String[] SPRITE_SCOUT_A = {
        ".A...A.",
        "..AAA..",
        ".AABA..",
        "AAAAAAA",
        "A.A.A.A",
    };
    private static final String[] SPRITE_SCOUT_B = {
        "..A.A..",
        ".AAAAA.",
        "AABABAA",
        ".AAAAA.",
        "A.....A",
    };

    // 7x6 interceptor ship.
    private static final String[] SPRITE_INTERCEPTOR = {
        "A..B..A",
        "AAABAAA",
        "AAAAAAA",
        ".AABAA.",
        "..AAA..",
        "...B...",
    };

    // 8x8 asteroid rock.
    private static final String[] SPRITE_ASTEROID = {
        "..AAAA..",
        ".ABAAAA.",
        "AABAAAAB",
        "AAAAAAAA",
        "AAAABAAA",
        "AABAAABA",
        ".AAAAAA.",
        "..AAAA..",
    };

    // 15x9 boss cruiser.
    private static final String[] SPRITE_BOSS = {
        "..AAAA...AAAA..",
        ".AAAAAAAAAAAAA.",
        "AAAABBBBBBBAAAA",
        "AABBABBBBBABBAA",
        "AAAAAAAAAAAAAAA",
        ".AA.AABBBAA.AA.",
        ".A..A..B..A..A.",
        "....A.....A....",
        "...............",
    };

    // 3x5 retro pixel font (A-Z, 0-9, space, +, -, :, !).
    private static final String FONT_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 +-:!";
    private static final int[] FONT_GLYPHS = {
        0b010_101_111_101_101, // A
        0b110_101_110_101_110, // B
        0b011_100_100_100_011, // C
        0b110_101_101_101_110, // D
        0b111_100_110_100_111, // E
        0b111_100_110_100_100, // F
        0b011_100_101_101_011, // G
        0b101_101_111_101_101, // H
        0b111_010_010_010_111, // I
        0b001_001_001_101_010, // J
        0b101_101_110_101_101, // K
        0b100_100_100_100_111, // L
        0b101_111_111_101_101, // M
        0b111_101_101_101_101, // N
        0b010_101_101_101_010, // O
        0b110_101_110_100_100, // P
        0b010_101_101_111_011, // Q
        0b110_101_110_101_101, // R
        0b011_100_010_001_110, // S
        0b111_010_010_010_010, // T
        0b101_101_101_101_111, // U
        0b101_101_101_101_010, // V
        0b101_101_111_111_101, // W
        0b101_101_010_101_101, // X
        0b101_101_010_010_010, // Y
        0b111_001_010_100_111, // Z
        0b111_101_101_101_111, // 0
        0b010_110_010_010_111, // 1
        0b111_001_111_100_111, // 2
        0b111_001_111_001_111, // 3
        0b101_101_111_001_001, // 4
        0b111_100_111_001_111, // 5
        0b111_100_111_101_111, // 6
        0b111_001_001_010_010, // 7
        0b111_101_111_101_111, // 8
        0b111_101_111_001_111, // 9
        0b000_000_000_000_000, // space
        0b000_010_111_010_000, // +
        0b000_000_111_000_000, // -
        0b000_010_000_010_000, // :
        0b010_010_010_000_010, // !
    };

    private static final int PREF_HI = 0;
    private static final String PREFS_NAME = "lunar_invaders";
    private static final String KEY_HIGH_SCORE = "high_score";
    private static final String KEY_MUTED = "muted";

    private final Runnable mOnExit;
    private final SharedPreferences mPrefs;
    private final Random mRng = new Random();
    private final Paint mBitmapPaint = new Paint();
    private final Paint mScanPaint = new Paint();
    private final Rect mDstRect = new Rect();
    private final AudioManager mAudioManager;
    private final RetroSynth mSynth;

    private int mGridH = 192;
    private int[] mPixels;
    private Bitmap mBitmap;
    private int mViewW;
    private int mViewH;
    private int mCutoutTopPx;
    private int mHudTop = 4;

    private boolean mRunning;
    private long mLastFrameNs;
    private float mTime;
    private int mState = STATE_TITLE;
    private int mScore;
    private int mHighScore;
    private boolean mMuted;
    private int mLives = 3;
    private int mWave = 1;
    private int mWaveKills;
    private int mWaveQuota = 10;
    private float mWaveBannerTimer;
    private float mSpawnTimer;
    private float mBossCooldown;
    private boolean mBossActive;
    private float mShakeTimer;
    private float mShakeAmp;
    private float mGameOverLock;

    // Player state.
    private float mPx;
    private float mPy;
    private float mTargetX;
    private float mTargetY;
    private boolean mDragging;
    private float mDragLastX;
    private float mDragLastY;
    private float mFireTimer;
    private float mInvulnTimer;
    private boolean mShielded;
    private float mWeaponTimer;

    // Starfield pools.
    private final float[] mStarX = new float[STAR_COUNT];
    private final float[] mStarY = new float[STAR_COUNT];
    private final float[] mStarSpd = new float[STAR_COUNT];
    private final int[] mStarCol = new int[STAR_COUNT];

    // Bullet pools.
    private final boolean[] mBActive = new boolean[MAX_BULLETS];
    private final boolean[] mBPlayer = new boolean[MAX_BULLETS];
    private final float[] mBX = new float[MAX_BULLETS];
    private final float[] mBY = new float[MAX_BULLETS];
    private final float[] mBVx = new float[MAX_BULLETS];
    private final float[] mBVy = new float[MAX_BULLETS];

    // Enemy pools.
    private final boolean[] mEActive = new boolean[MAX_ENEMIES];
    private final int[] mEType = new int[MAX_ENEMIES];
    private final float[] mEX = new float[MAX_ENEMIES];
    private final float[] mEY = new float[MAX_ENEMIES];
    private final float[] mEVx = new float[MAX_ENEMIES];
    private final float[] mEVy = new float[MAX_ENEMIES];
    private final float[] mEPhase = new float[MAX_ENEMIES];
    private final float[] mEFire = new float[MAX_ENEMIES];
    private final int[] mEHp = new int[MAX_ENEMIES];
    private final int[] mEMaxHp = new int[MAX_ENEMIES];
    private final float[] mEHit = new float[MAX_ENEMIES];

    // Particle pools.
    private final boolean[] mPtActive = new boolean[MAX_PARTICLES];
    private final float[] mPtX = new float[MAX_PARTICLES];
    private final float[] mPtY = new float[MAX_PARTICLES];
    private final float[] mPtVx = new float[MAX_PARTICLES];
    private final float[] mPtVy = new float[MAX_PARTICLES];
    private final float[] mPtLife = new float[MAX_PARTICLES];
    private final float[] mPtMaxLife = new float[MAX_PARTICLES];
    private final int[] mPtCol = new int[MAX_PARTICLES];

    // Power-up pools.
    private final boolean[] mPwActive = new boolean[MAX_POWERUPS];
    private final int[] mPwType = new int[MAX_POWERUPS];
    private final float[] mPwX = new float[MAX_POWERUPS];
    private final float[] mPwY = new float[MAX_POWERUPS];

    // Score popup pools.
    private final boolean[] mPopActive = new boolean[MAX_POPUPS];
    private final float[] mPopX = new float[MAX_POPUPS];
    private final float[] mPopY = new float[MAX_POPUPS];
    private final float[] mPopLife = new float[MAX_POPUPS];
    private final String[] mPopText = new String[MAX_POPUPS];
    private final int[] mPopCol = new int[MAX_POPUPS];

    SpaceShooterView(Context context, Runnable onExit) {
        super(context);
        mOnExit = onExit;
        mPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        mHighScore = mPrefs.getInt(KEY_HIGH_SCORE, PREF_HI);
        mMuted = mPrefs.getBoolean(KEY_MUTED, false);
        mAudioManager = context.getSystemService(AudioManager.class);
        mSynth = new RetroSynth();

        mBitmapPaint.setFilterBitmap(false);
        mBitmapPaint.setAntiAlias(false);
        mScanPaint.setColor(0x16000000);

        initBuffer(GRID_W, mGridH);
        initStars();
        resetToTitle();
    }

    private void initBuffer(int w, int h) {
        mGridH = h;
        mPixels = new int[w * h];
        if (mBitmap != null && !mBitmap.isRecycled()) {
            mBitmap.recycle();
        }
        mBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    }

    private void initStars() {
        for (int i = 0; i < STAR_COUNT; i++) {
            mStarX[i] = mRng.nextFloat() * GRID_W;
            mStarY[i] = mRng.nextFloat() * mGridH;
            int layer = i % 3;
            mStarSpd[i] = layer == 0 ? 10f : (layer == 1 ? 22f : 38f);
            mStarCol[i] = layer == 0 ? 0xFF28344B : (layer == 1 ? 0xFF566B8C : 0xFFC5D9F2);
        }
    }

    void resetToTitle() {
        mState = STATE_TITLE;
        clearPools();
        mPx = GRID_W * 0.5f;
        mPy = mGridH * 0.80f;
        mTargetX = mPx;
        mTargetY = mPy;
        mDragging = false;
        mShielded = false;
        mWeaponTimer = 0f;
        mInvulnTimer = 0f;
    }

    private void startNewGame() {
        mState = STATE_PLAYING;
        clearPools();
        mScore = 0;
        mLives = 3;
        mWave = 1;
        mWaveKills = 0;
        mWaveQuota = 10;
        mWaveBannerTimer = 1.6f;
        mSpawnTimer = 0.55f;
        mBossActive = false;
        mBossCooldown = 0f;
        mPx = GRID_W * 0.5f;
        mPy = mGridH * 0.82f;
        mTargetX = mPx;
        mTargetY = mPy;
        mFireTimer = 0.1f;
        mInvulnTimer = 1.2f;
        mShielded = false;
        mWeaponTimer = 0f;
        mShakeTimer = 0f;
        playSfx(RetroSynth.SFX_WAVE);
    }

    private void clearPools() {
        for (int i = 0; i < MAX_BULLETS; i++) mBActive[i] = false;
        for (int i = 0; i < MAX_ENEMIES; i++) mEActive[i] = false;
        for (int i = 0; i < MAX_PARTICLES; i++) mPtActive[i] = false;
        for (int i = 0; i < MAX_POWERUPS; i++) mPwActive[i] = false;
        for (int i = 0; i < MAX_POPUPS; i++) mPopActive[i] = false;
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
        mDragging = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    void destroy() {
        pause();
        mSynth.release();
        if (mBitmap != null && !mBitmap.isRecycled()) {
            mBitmap.recycle();
            mBitmap = null;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mViewW = w;
        mViewH = h;
        mDstRect.set(0, 0, w, h);
        if (w > 0 && h > 0) {
            int desiredH = Math.max(144, Math.min(240, Math.round(GRID_W * (float) h / w)));
            if (desiredH != mGridH) {
                initBuffer(GRID_W, desiredH);
                initStars();
                mPx = Math.max(6f, Math.min(GRID_W - 6f, mPx));
                mPy = Math.min(mGridH - 12f, mGridH * 0.80f);
                mTargetX = mPx;
                mTargetY = mPy;
            }
            updateHudTop();
        }
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!mRunning) return;
        float dt = mLastFrameNs == 0L ? 0.016f
                : Math.min(0.05f, (frameTimeNanos - mLastFrameNs) / 1_000_000_000f);
        mLastFrameNs = frameTimeNanos;
        mTime += dt;

        update(dt);
        render();
        invalidate();
        Choreographer.getInstance().postFrameCallback(this);
    }

    private void update(float dt) {
        for (int i = 0; i < STAR_COUNT; i++) {
            mStarY[i] += mStarSpd[i] * dt * (mState == STATE_PLAYING ? 1.15f : 0.7f);
            if (mStarY[i] >= mGridH) {
                mStarY[i] -= mGridH;
                mStarX[i] = mRng.nextFloat() * GRID_W;
            }
        }

        if (mShakeTimer > 0f) {
            mShakeTimer = Math.max(0f, mShakeTimer - dt);
        }

        if (mState == STATE_TITLE) {
            mPx = GRID_W * 0.5f + (float) Math.sin(mTime * 1.4f) * 18f;
            mPy = mGridH * 0.78f + (float) Math.sin(mTime * 2.7f) * 2.5f;
            updateParticles(dt);
            return;
        }

        if (mState == STATE_GAMEOVER) {
            mGameOverLock = Math.max(0f, mGameOverLock - dt);
            updateParticles(dt);
            updatePopups(dt);
            return;
        }

        // Smooth player tracking toward target position.
        float follow = Math.min(1f, dt * 18f);
        mPx += (mTargetX - mPx) * follow;
        mPy += (mTargetY - mPy) * follow;
        mPx = Math.max(5f, Math.min(GRID_W - 5f, mPx));
        mPy = Math.max(22f, Math.min(mGridH - 10f, mPy));

        if (mInvulnTimer > 0f) mInvulnTimer = Math.max(0f, mInvulnTimer - dt);
        if (mWeaponTimer > 0f) mWeaponTimer = Math.max(0f, mWeaponTimer - dt);
        if (mWaveBannerTimer > 0f) mWaveBannerTimer = Math.max(0f, mWaveBannerTimer - dt);

        // Auto-fire blaster.
        mFireTimer -= dt;
        if (mFireTimer <= 0f) {
            boolean upgraded = mWeaponTimer > 0f;
            mFireTimer = upgraded ? 0.115f : 0.165f;
            if (upgraded) {
                spawnBullet(true, mPx, mPy - 5f, 0f, -155f);
                spawnBullet(true, mPx - 3f, mPy - 2f, -22f, -148f);
                spawnBullet(true, mPx + 3f, mPy - 2f, 22f, -148f);
            } else {
                spawnBullet(true, mPx, mPy - 5f, 0f, -150f);
            }
            playSfx(RetroSynth.SFX_SHOOT);
        }

        // Wave spawning.
        if (!mBossActive) {
            mSpawnTimer -= dt;
            if (mSpawnTimer <= 0f) {
                spawnWaveEnemy();
                float base = Math.max(0.36f, 0.98f - (mWave - 1) * 0.08f);
                mSpawnTimer = base * (0.78f + mRng.nextFloat() * 0.44f);
            }
        } else {
            mBossCooldown -= dt;
        }

        updateBullets(dt);
        updateEnemies(dt);
        updatePowerups(dt);
        updateParticles(dt);
        updatePopups(dt);
    }

    private void spawnWaveEnemy() {
        int slot = -1;
        for (int i = 0; i < MAX_ENEMIES; i++) {
            if (!mEActive[i]) {
                slot = i;
                break;
            }
        }
        if (slot < 0) return;

        int roll = mRng.nextInt(100);
        int type;
        if (mWave >= 2 && roll < 28) {
            type = ENEMY_INTERCEPTOR;
        } else if (roll < 50) {
            type = ENEMY_ASTEROID;
        } else {
            type = ENEMY_SCOUT;
        }

        mEActive[slot] = true;
        mEType[slot] = type;
        mEX[slot] = 9f + mRng.nextFloat() * (GRID_W - 18f);
        mEY[slot] = -10f;
        mEPhase[slot] = mRng.nextFloat() * 6.283f;
        mEHit[slot] = 0f;
        float speedBoost = 1f + Math.min(1.1f, (mWave - 1) * 0.11f);
        if (type == ENEMY_SCOUT) {
            mEVx[slot] = 0f;
            mEVy[slot] = (26f + mRng.nextFloat() * 14f) * speedBoost;
            mEHp[slot] = 1;
            mEFire[slot] = 1.4f + mRng.nextFloat() * 1.8f;
        } else if (type == ENEMY_INTERCEPTOR) {
            mEVx[slot] = 0f;
            mEVy[slot] = (34f + mRng.nextFloat() * 12f) * speedBoost;
            mEHp[slot] = 2;
            mEFire[slot] = 0.85f + mRng.nextFloat() * 1.1f;
        } else {
            mEVx[slot] = (mRng.nextFloat() - 0.5f) * 16f;
            mEVy[slot] = (24f + mRng.nextFloat() * 18f) * speedBoost;
            mEHp[slot] = 2 + (mWave / 4);
            mEFire[slot] = 999f;
        }
        mEMaxHp[slot] = mEHp[slot];
    }

    private void spawnBoss() {
        for (int i = 0; i < MAX_ENEMIES; i++) {
            if (!mEActive[i]) {
                mBossActive = true;
                mEActive[i] = true;
                mEType[i] = ENEMY_BOSS;
                mEX[i] = GRID_W * 0.5f;
                mEY[i] = -14f;
                mEVx[i] = 24f;
                mEVy[i] = 18f;
                mEPhase[i] = 0f;
                mEFire[i] = 1.1f;
                mEHp[i] = 20 + mWave * 8;
                mEMaxHp[i] = mEHp[i];
                mEHit[i] = 0f;
                mWaveBannerTimer = 1.8f;
                playSfx(RetroSynth.SFX_WAVE);
                return;
            }
        }
    }

    private void spawnBullet(boolean player, float x, float y, float vx, float vy) {
        for (int i = 0; i < MAX_BULLETS; i++) {
            if (!mBActive[i]) {
                mBActive[i] = true;
                mBPlayer[i] = player;
                mBX[i] = x;
                mBY[i] = y;
                mBVx[i] = vx;
                mBVy[i] = vy;
                return;
            }
        }
    }

    private void spawnBurst(float x, float y, int count, int color) {
        int spawned = 0;
        for (int i = 0; i < MAX_PARTICLES && spawned < count; i++) {
            if (!mPtActive[i]) {
                float a = mRng.nextFloat() * 6.283f;
                float s = 14f + mRng.nextFloat() * 48f;
                mPtActive[i] = true;
                mPtX[i] = x;
                mPtY[i] = y;
                mPtVx[i] = (float) Math.cos(a) * s;
                mPtVy[i] = (float) Math.sin(a) * s;
                mPtMaxLife[i] = 0.25f + mRng.nextFloat() * 0.35f;
                mPtLife[i] = mPtMaxLife[i];
                mPtCol[i] = color;
                spawned++;
            }
        }
    }

    private void spawnPowerup(float x, float y) {
        for (int i = 0; i < MAX_POWERUPS; i++) {
            if (!mPwActive[i]) {
                int r = mRng.nextInt(100);
                mPwActive[i] = true;
                mPwType[i] = r < 45 ? PWR_WEAPON : (r < 85 ? PWR_SHIELD : PWR_LIFE);
                mPwX[i] = x;
                mPwY[i] = y;
                return;
            }
        }
    }

    private void spawnPopup(float x, float y, String text, int color) {
        for (int i = 0; i < MAX_POPUPS; i++) {
            if (!mPopActive[i]) {
                mPopActive[i] = true;
                mPopX[i] = Math.max(8f, Math.min(GRID_W - 8f, x));
                mPopY[i] = y;
                mPopLife[i] = 0.65f;
                mPopText[i] = text;
                mPopCol[i] = color;
                return;
            }
        }
    }

    private void addScore(int points, float x, float y, int color) {
        mScore += points;
        if (mScore > mHighScore) {
            mHighScore = mScore;
            mPrefs.edit().putInt(KEY_HIGH_SCORE, mHighScore).apply();
        }
        spawnPopup(x, y, "+" + points, color);
    }

    private void updateBullets(float dt) {
        for (int i = 0; i < MAX_BULLETS; i++) {
            if (!mBActive[i]) continue;
            mBX[i] += mBVx[i] * dt;
            mBY[i] += mBVy[i] * dt;
            if (mBY[i] < -4f || mBY[i] > mGridH + 4f || mBX[i] < -4f || mBX[i] > GRID_W + 4f) {
                mBActive[i] = false;
                continue;
            }
            if (mBPlayer[i]) {
                for (int e = 0; e < MAX_ENEMIES; e++) {
                    if (!mEActive[e]) continue;
                    float hw = mEType[e] == ENEMY_BOSS ? 8f : 4.2f;
                    float hh = mEType[e] == ENEMY_BOSS ? 5f : 3.8f;
                    if (Math.abs(mBX[i] - mEX[e]) <= hw && Math.abs(mBY[i] - mEY[e]) <= hh) {
                        mBActive[i] = false;
                        damageEnemy(e);
                        break;
                    }
                }
            } else if (mInvulnTimer <= 0f
                    && Math.abs(mBX[i] - mPx) <= 2.6f
                    && Math.abs(mBY[i] - mPy) <= 2.8f) {
                mBActive[i] = false;
                hitPlayer();
            }
        }
    }

    private void damageEnemy(int idx) {
        mEHp[idx]--;
        mEHit[idx] = 0.08f;
        if (mEHp[idx] > 0) {
            spawnBurst(mEX[idx], mEY[idx], 3, COL_WHITE);
            playSfx(RetroSynth.SFX_HIT);
            return;
        }
        int type = mEType[idx];
        float ex = mEX[idx];
        float ey = mEY[idx];
        mEActive[idx] = false;

        if (type == ENEMY_BOSS) {
            mBossActive = false;
            spawnBurst(ex, ey, 28, COL_BOSS);
            spawnBurst(ex - 4f, ey + 1f, 14, COL_BOSS_CORE);
            addScore(500 + mWave * 100, ex, ey, COL_BOSS_CORE);
            spawnPowerup(ex, ey);
            mShakeTimer = 0.35f;
            mShakeAmp = 2.8f;
            playSfx(RetroSynth.SFX_BOOM);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            advanceWave();
        } else {
            int col = type == ENEMY_SCOUT ? COL_SCOUT
                    : (type == ENEMY_INTERCEPTOR ? COL_INTERCEPTOR : COL_ASTEROID);
            int pts = type == ENEMY_SCOUT ? 100 : (type == ENEMY_INTERCEPTOR ? 200 : 150);
            spawnBurst(ex, ey, 9, col);
            addScore(pts, ex, ey, col);
            playSfx(RetroSynth.SFX_BOOM);
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if (mRng.nextInt(100) < 16) {
                spawnPowerup(ex, ey);
            }
            mWaveKills++;
            if (!mBossActive && mWaveKills >= mWaveQuota) {
                if (mWave % 3 == 0) {
                    spawnBoss();
                } else {
                    advanceWave();
                }
            }
        }
    }

    private void advanceWave() {
        mWave++;
        mWaveKills = 0;
        mWaveQuota = 10 + mWave * 3;
        mWaveBannerTimer = 1.6f;
        playSfx(RetroSynth.SFX_WAVE);
    }

    private void updateEnemies(float dt) {
        for (int i = 0; i < MAX_ENEMIES; i++) {
            if (!mEActive[i]) continue;
            if (mEHit[i] > 0f) mEHit[i] = Math.max(0f, mEHit[i] - dt);
            int type = mEType[i];

            if (type == ENEMY_BOSS) {
                float targetY = 30f;
                if (mEY[i] < targetY) {
                    mEY[i] = Math.min(targetY, mEY[i] + mEVy[i] * dt);
                } else {
                    mEX[i] += mEVx[i] * dt;
                    if (mEX[i] < 14f) {
                        mEX[i] = 14f;
                        mEVx[i] = Math.abs(mEVx[i]);
                    } else if (mEX[i] > GRID_W - 14f) {
                        mEX[i] = GRID_W - 14f;
                        mEVx[i] = -Math.abs(mEVx[i]);
                    }
                }
                mEFire[i] -= dt;
                if (mEFire[i] <= 0f) {
                    mEFire[i] = Math.max(0.55f, 1.05f - mWave * 0.04f);
                    spawnBullet(false, mEX[i] - 5f, mEY[i] + 5f, -14f, 68f);
                    spawnBullet(false, mEX[i], mEY[i] + 5f, 0f, 76f);
                    spawnBullet(false, mEX[i] + 5f, mEY[i] + 5f, 14f, 68f);
                }
            } else {
                mEY[i] += mEVy[i] * dt;
                if (type == ENEMY_INTERCEPTOR) {
                    mEPhase[i] += dt * 3.4f;
                    mEX[i] += (float) Math.sin(mEPhase[i]) * 26f * dt;
                } else if (type == ENEMY_ASTEROID) {
                    mEX[i] += mEVx[i] * dt;
                }
                mEX[i] = Math.max(5f, Math.min(GRID_W - 5f, mEX[i]));
                mEFire[i] -= dt;
                if (mEFire[i] <= 0f && mEY[i] > 10f && mEY[i] < mGridH * 0.65f) {
                    mEFire[i] = type == ENEMY_INTERCEPTOR ? 1.45f : 2.3f;
                    spawnBullet(false, mEX[i], mEY[i] + 4f, 0f, 64f + mWave * 4f);
                }
                if (mEY[i] > mGridH + 10f) {
                    mEActive[i] = false;
                    continue;
                }
            }

            float hitR = type == ENEMY_BOSS ? 7f : 4.5f;
            if (mInvulnTimer <= 0f
                    && Math.abs(mEX[i] - mPx) <= hitR
                    && Math.abs(mEY[i] - mPy) <= hitR) {
                if (type != ENEMY_BOSS) {
                    mEActive[i] = false;
                    spawnBurst(mEX[i], mEY[i], 8, COL_ALERT);
                }
                hitPlayer();
            }
        }
    }

    private void hitPlayer() {
        if (mShielded) {
            mShielded = false;
            mInvulnTimer = 1.0f;
            spawnBurst(mPx, mPy, 12, COL_SHIELD);
            mShakeTimer = 0.14f;
            mShakeAmp = 1.4f;
            playSfx(RetroSynth.SFX_HIT);
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            return;
        }
        mLives--;
        mInvulnTimer = 1.8f;
        mWeaponTimer = 0f;
        mShakeTimer = 0.28f;
        mShakeAmp = 2.4f;
        spawnBurst(mPx, mPy, 18, COL_ALERT);
        playSfx(RetroSynth.SFX_DAMAGE);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (mLives <= 0) {
            mState = STATE_GAMEOVER;
            mGameOverLock = 0.7f;
            playSfx(RetroSynth.SFX_GAMEOVER);
        }
    }

    private void updatePowerups(float dt) {
        for (int i = 0; i < MAX_POWERUPS; i++) {
            if (!mPwActive[i]) continue;
            mPwY[i] += 30f * dt;
            if (mPwY[i] > mGridH + 6f) {
                mPwActive[i] = false;
                continue;
            }
            if (Math.abs(mPwX[i] - mPx) <= 6f && Math.abs(mPwY[i] - mPy) <= 6f) {
                int t = mPwType[i];
                mPwActive[i] = false;
                if (t == PWR_SHIELD) {
                    mShielded = true;
                    spawnPopup(mPx, mPy - 7f, "SHIELD", COL_SHIELD);
                } else if (t == PWR_WEAPON) {
                    mWeaponTimer = 10f;
                    spawnPopup(mPx, mPy - 7f, "TRIPLE", COL_WEAPON);
                } else {
                    mLives = Math.min(4, mLives + 1);
                    spawnPopup(mPx, mPy - 7f, "1UP", COL_LIFE);
                }
                playSfx(RetroSynth.SFX_POWERUP);
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
        }
    }

    private void updateParticles(float dt) {
        for (int i = 0; i < MAX_PARTICLES; i++) {
            if (!mPtActive[i]) continue;
            mPtX[i] += mPtVx[i] * dt;
            mPtY[i] += mPtVy[i] * dt;
            mPtVx[i] *= 0.96f;
            mPtVy[i] *= 0.96f;
            mPtLife[i] -= dt;
            if (mPtLife[i] <= 0f) {
                mPtActive[i] = false;
            }
        }
    }

    private void updatePopups(float dt) {
        for (int i = 0; i < MAX_POPUPS; i++) {
            if (!mPopActive[i]) continue;
            mPopY[i] -= 18f * dt;
            mPopLife[i] -= dt;
            if (mPopLife[i] <= 0f) {
                mPopActive[i] = false;
            }
        }
    }

    private void playSfx(int id) {
        if (mMuted) return;
        if (mAudioManager != null && mAudioManager.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
            return;
        }
        mSynth.play(id);
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        DisplayCutout cutout = insets.getDisplayCutout();
        mCutoutTopPx = cutout != null ? cutout.getSafeInsetTop() : 0;
        updateHudTop();
        return super.onApplyWindowInsets(insets);
    }

    private void updateHudTop() {
        if (mViewH <= 0) {
            mHudTop = 4;
            return;
        }
        int safeGridY = (int) Math.ceil((double) mCutoutTopPx * mGridH / mViewH);
        mHudTop = Math.max(4, safeGridY + 2);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (mViewW == 0 || mViewH == 0) return true;
        float gx = event.getX() * GRID_W / mViewW;
        float gy = event.getY() * mGridH / mViewH;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // Top-right mute button hit target.
                if (gx >= GRID_W - 14f && gy >= mHudTop - 6f && gy <= mHudTop + 10f) {
                    mMuted = !mMuted;
                    mPrefs.edit().putBoolean(KEY_MUTED, mMuted).apply();
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    return true;
                }
                if (mState == STATE_TITLE) {
                    if (gy > mGridH * 0.88f) {
                        mOnExit.run();
                    } else {
                        startNewGame();
                    }
                    return true;
                }
                if (mState == STATE_GAMEOVER) {
                    if (mGameOverLock <= 0f) {
                        if (gy > mGridH * 0.84f) {
                            mOnExit.run();
                        } else {
                            startNewGame();
                        }
                    }
                    return true;
                }
                mDragging = true;
                mDragLastX = gx;
                mDragLastY = gy;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (mDragging && mState == STATE_PLAYING) {
                    mTargetX += (gx - mDragLastX) * 1.15f;
                    mTargetY += (gy - mDragLastY) * 1.15f;
                    mTargetX = Math.max(5f, Math.min(GRID_W - 5f, mTargetX));
                    mTargetY = Math.max(22f, Math.min(mGridH - 10f, mTargetY));
                    mDragLastX = gx;
                    mDragLastY = gy;
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mDragging = false;
                return true;
            default:
                return true;
        }
    }

    private void render() {
        for (int i = 0; i < mPixels.length; i++) {
            mPixels[i] = COL_BG;
        }

        int sxOff = 0;
        int syOff = 0;
        if (mShakeTimer > 0f) {
            sxOff = Math.round((mRng.nextFloat() * 2f - 1f) * mShakeAmp);
            syOff = Math.round((mRng.nextFloat() * 2f - 1f) * mShakeAmp);
        }

        // Stars.
        for (int i = 0; i < STAR_COUNT; i++) {
            plot((int) mStarX[i] + sxOff, (int) mStarY[i] + syOff, mStarCol[i]);
        }

        // Power-ups.
        for (int i = 0; i < MAX_POWERUPS; i++) {
            if (!mPwActive[i]) continue;
            int px = Math.round(mPwX[i]) + sxOff;
            int py = Math.round(mPwY[i]) + syOff;
            int col = mPwType[i] == PWR_SHIELD ? COL_SHIELD
                    : (mPwType[i] == PWR_WEAPON ? COL_WEAPON : COL_LIFE);
            if (((int) (mTime * 8f) & 1) == 0) {
                fillRect(px - 2, py - 2, 5, 5, col);
                plot(px, py, COL_BG);
            } else {
                fillRect(px - 2, py - 2, 5, 5, COL_WHITE);
                fillRect(px - 1, py - 1, 3, 3, col);
            }
        }

        // Bullets.
        for (int i = 0; i < MAX_BULLETS; i++) {
            if (!mBActive[i]) continue;
            int bx = Math.round(mBX[i]) + sxOff;
            int by = Math.round(mBY[i]) + syOff;
            if (mBPlayer[i]) {
                plot(bx, by, COL_WHITE);
                plot(bx, by + 1, COL_BULLET_P);
                plot(bx, by + 2, COL_BULLET_P);
            } else {
                fillRect(bx, by, 2, 2, COL_BULLET_E);
            }
        }

        // Enemies.
        boolean animFrame = ((int) (mTime * 5f) & 1) == 0;
        for (int i = 0; i < MAX_ENEMIES; i++) {
            if (!mEActive[i]) continue;
            int ex = Math.round(mEX[i]) + sxOff;
            int ey = Math.round(mEY[i]) + syOff;
            boolean flash = mEHit[i] > 0f;
            switch (mEType[i]) {
                case ENEMY_SCOUT:
                    drawSprite(animFrame ? SPRITE_SCOUT_A : SPRITE_SCOUT_B, ex, ey,
                            flash ? COL_WHITE : COL_SCOUT, flash ? COL_WHITE : COL_BG);
                    break;
                case ENEMY_INTERCEPTOR:
                    drawSprite(SPRITE_INTERCEPTOR, ex, ey,
                            flash ? COL_WHITE : COL_INTERCEPTOR, flash ? COL_WHITE : COL_ALERT);
                    break;
                case ENEMY_ASTEROID:
                    drawSprite(SPRITE_ASTEROID, ex, ey,
                            flash ? COL_WHITE : COL_ASTEROID, flash ? COL_WHITE : 0xFF6B7785);
                    break;
                case ENEMY_BOSS:
                    drawSprite(SPRITE_BOSS, ex, ey,
                            flash ? COL_WHITE : COL_BOSS, flash ? COL_WHITE : COL_BOSS_CORE);
                    int barW = 24;
                    int filled = Math.max(1, Math.round((float) barW * mEHp[i] / mEMaxHp[i]));
                    fillRect(ex - barW / 2, ey - 7, barW, 2, 0xFF28192A);
                    fillRect(ex - barW / 2, ey - 7, filled, 2, COL_BOSS_CORE);
                    break;
            }
        }

        // Player starfighter.
        boolean drawPlayer = mState != STATE_GAMEOVER
                && (mInvulnTimer <= 0f || ((int) (mTime * 18f) & 1) == 0);
        if (drawPlayer) {
            int px = Math.round(mPx) + sxOff;
            int py = Math.round(mPy) + syOff;
            if (mShielded) {
                for (int dy = -5; dy <= 5; dy++) {
                    for (int dx = -5; dx <= 5; dx++) {
                        int d2 = dx * dx + dy * dy;
                        if (d2 >= 18 && d2 <= 26) {
                            plot(px + dx, py + dy, COL_SHIELD);
                        }
                    }
                }
            }
            drawSprite(SPRITE_PLAYER, px, py, COL_PLAYER, COL_PLAYER_ACCENT);
            // Exhaust flicker.
            int flame = ((int) (mTime * 22f) & 1) == 0 ? 3 : 2;
            for (int f = 0; f < flame; f++) {
                plot(px, py + 4 + f, f == 0 ? COL_THRUST_A : COL_THRUST_B);
            }
        }

        // Particles.
        for (int i = 0; i < MAX_PARTICLES; i++) {
            if (!mPtActive[i]) continue;
            float k = mPtLife[i] / mPtMaxLife[i];
            int px = Math.round(mPtX[i]) + sxOff;
            int py = Math.round(mPtY[i]) + syOff;
            plot(px, py, k > 0.35f ? mPtCol[i] : 0xFF39465A);
        }

        // Floating score popups.
        for (int i = 0; i < MAX_POPUPS; i++) {
            if (!mPopActive[i]) continue;
            drawTextCentered(mPopText[i], Math.round(mPopX[i]), Math.round(mPopY[i]), mPopCol[i]);
        }

        // Top HUD (shifted below camera cutout).
        int hudY = mHudTop;
        if (mState != STATE_TITLE) {
            drawText(String.valueOf(mScore), 3, hudY, COL_WHITE);
            drawTextCentered("W" + mWave, GRID_W / 2, hudY, COL_DIM);
            for (int l = 0; l < mLives; l++) {
                fillRect(3 + l * 4, hudY + 7, 2, 2, COL_PLAYER_ACCENT);
            }
            if (mWeaponTimer > 0f) {
                int bw = Math.round(14f * (mWeaponTimer / 10f));
                fillRect(3, hudY + 11, 14, 1, 0xFF2B2D3E);
                fillRect(3, hudY + 11, bw, 1, COL_WEAPON);
            }
        }
        drawMuteIcon(GRID_W - 8, hudY);

        // Wave / boss banner.
        if (mState == STATE_PLAYING && mWaveBannerTimer > 0f) {
            String msg = mBossActive ? "BOSS!" : "WAVE " + mWave;
            drawTextCentered(msg, GRID_W / 2, mGridH / 3, mBossActive ? COL_BOSS_CORE : COL_WHITE);
        }

        // Title overlay.
        if (mState == STATE_TITLE) {
            int mid = Math.round(mGridH * 0.34f);
            drawTextCentered("LUNAR", GRID_W / 2, mid - 12, COL_PLAYER_ACCENT);
            drawTextCentered("INVADERS", GRID_W / 2, mid - 4, COL_WHITE);
            drawTextCentered("HI " + mHighScore, GRID_W / 2, mid + 10, COL_WEAPON);
            if (((int) (mTime * 2.5f) & 1) == 0) {
                drawTextCentered("TAP TO START", GRID_W / 2, mid + 28, COL_WHITE);
            }
            drawTextCentered("BACK", GRID_W / 2, mGridH - 12, COL_DIM);
        } else if (mState == STATE_GAMEOVER) {
            int mid = Math.round(mGridH * 0.42f);
            drawTextCentered("GAME OVER", GRID_W / 2, mid - 14, COL_ALERT);
            drawTextCentered("SCORE " + mScore, GRID_W / 2, mid - 2, COL_WHITE);
            drawTextCentered("HI " + mHighScore, GRID_W / 2, mid + 7, COL_WEAPON);
            if (mGameOverLock <= 0f && ((int) (mTime * 2.5f) & 1) == 0) {
                drawTextCentered("TAP TO RETRY", GRID_W / 2, mid + 22, COL_PLAYER_ACCENT);
            }
            drawTextCentered("EXIT", GRID_W / 2, mGridH - 14, COL_DIM);
        }

        mBitmap.setPixels(mPixels, 0, GRID_W, 0, 0, GRID_W, mGridH);
    }

    private void drawMuteIcon(int x, int y) {
        int col = mMuted ? COL_ALERT : COL_DIM;
        plot(x, y + 1, col);
        plot(x, y + 2, col);
        plot(x + 1, y + 1, col);
        plot(x + 1, y + 2, col);
        plot(x + 2, y, col);
        plot(x + 2, y + 1, col);
        plot(x + 2, y + 2, col);
        plot(x + 2, y + 3, col);
        if (mMuted) {
            plot(x + 4, y + 1, col);
            plot(x + 5, y + 2, col);
            plot(x + 4, y + 2, col);
            plot(x + 5, y + 1, col);
        } else {
            plot(x + 4, y + 1, col);
            plot(x + 4, y + 2, col);
        }
    }

    private void drawSprite(String[] sprite, int cx, int cy, int colA, int colB) {
        int h = sprite.length;
        int w = sprite[0].length();
        int ox = cx - w / 2;
        int oy = cy - h / 2;
        for (int r = 0; r < h; r++) {
            String row = sprite[r];
            for (int c = 0; c < w; c++) {
                char ch = row.charAt(c);
                if (ch == 'A') {
                    plot(ox + c, oy + r, colA);
                } else if (ch == 'B') {
                    plot(ox + c, oy + r, colB);
                }
            }
        }
    }

    private void drawTextCentered(String text, int cx, int y, int color) {
        int width = text.length() * 4 - 1;
        drawText(text, cx - width / 2, y, color);
    }

    private void drawText(String text, int x, int y, int color) {
        int cursor = x;
        for (int i = 0; i < text.length(); i++) {
            int idx = FONT_CHARS.indexOf(Character.toUpperCase(text.charAt(i)));
            if (idx >= 0) {
                int glyph = FONT_GLYPHS[idx];
                for (int r = 0; r < 5; r++) {
                    for (int c = 0; c < 3; c++) {
                        int bit = (4 - r) * 3 + (2 - c);
                        if (((glyph >> bit) & 1) != 0) {
                            plot(cursor + c, y + r, color);
                        }
                    }
                }
            }
            cursor += 4;
        }
    }

    private void fillRect(int x, int y, int w, int h, int color) {
        int x0 = Math.max(0, x);
        int y0 = Math.max(0, y);
        int x1 = Math.min(GRID_W, x + w);
        int y1 = Math.min(mGridH, y + h);
        for (int py = y0; py < y1; py++) {
            int row = py * GRID_W;
            for (int px = x0; px < x1; px++) {
                mPixels[row + px] = color;
            }
        }
    }

    private void plot(int x, int y, int color) {
        if (x >= 0 && x < GRID_W && y >= 0 && y < mGridH) {
            mPixels[y * GRID_W + x] = color;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mBitmap == null || mViewW == 0 || mViewH == 0) return;
        canvas.drawBitmap(mBitmap, null, mDstRect, mBitmapPaint);
        // Subtle retro scanlines.
        float step = Math.max(4f, (float) mViewH / mGridH);
        for (float y = step * 0.5f; y < mViewH; y += step) {
            canvas.drawRect(0f, y, mViewW, y + 1f, mScanPaint);
        }
    }

    /**
     * Synthesizes tiny static PCM square-wave retro sound effects with zero assets.
     */
    private static final class RetroSynth {
        static final int SFX_SHOOT = 0;
        static final int SFX_HIT = 1;
        static final int SFX_BOOM = 2;
        static final int SFX_POWERUP = 3;
        static final int SFX_DAMAGE = 4;
        static final int SFX_WAVE = 5;
        static final int SFX_GAMEOVER = 6;
        private static final int RATE = 22050;

        private final ExecutorService mExec = Executors.newSingleThreadExecutor();
        private final AudioTrack[] mTracks = new AudioTrack[7];
        private boolean mReleased;

        RetroSynth() {
            mExec.execute(this::initTracks);
        }

        private void initTracks() {
            try {
                mTracks[SFX_SHOOT] = buildSweep(920f, 360f, 55, 0.16f, false);
                mTracks[SFX_HIT] = buildSweep(320f, 180f, 45, 0.22f, false);
                mTracks[SFX_BOOM] = buildSweep(190f, 45f, 170, 0.28f, true);
                mTracks[SFX_POWERUP] = buildSweep(440f, 1180f, 180, 0.24f, false);
                mTracks[SFX_DAMAGE] = buildSweep(150f, 52f, 220, 0.34f, true);
                mTracks[SFX_WAVE] = buildSweep(330f, 660f, 210, 0.22f, false);
                mTracks[SFX_GAMEOVER] = buildSweep(360f, 95f, 420, 0.28f, false);
            } catch (RuntimeException ignored) {
                // Audio is optional for the Easter egg.
            }
        }

        private AudioTrack buildSweep(float f0, float f1, int ms, float amp, boolean noise) {
            int samples = RATE * ms / 1000;
            short[] pcm = new short[samples];
            Random rng = new Random(42L);
            double phase = 0.0;
            for (int i = 0; i < samples; i++) {
                float t = (float) i / samples;
                float freq = f0 + (f1 - f0) * t;
                phase += 2.0 * Math.PI * freq / RATE;
                double wave = noise
                        ? (rng.nextDouble() * 2.0 - 1.0)
                        : (Math.sin(phase) >= 0.0 ? 1.0 : -1.0);
                float env = 1f - t;
                pcm[i] = (short) (wave * amp * env * Short.MAX_VALUE);
            }
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(pcm.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            if (track.getState() == AudioTrack.STATE_INITIALIZED) {
                track.write(pcm, 0, pcm.length);
            }
            return track;
        }

        void play(int id) {
            if (mReleased) return;
            mExec.execute(() -> {
                if (mReleased || id < 0 || id >= mTracks.length) return;
                AudioTrack t = mTracks[id];
                if (t == null || t.getState() != AudioTrack.STATE_INITIALIZED) return;
                try {
                    t.stop();
                    t.reloadStaticData();
                    t.play();
                } catch (IllegalStateException ignored) {
                    // Ignore transient state errors while exiting.
                }
            });
        }

        void release() {
            mReleased = true;
            mExec.execute(() -> {
                for (int i = 0; i < mTracks.length; i++) {
                    AudioTrack t = mTracks[i];
                    if (t != null) {
                        try {
                            t.release();
                        } catch (RuntimeException ignored) {
                        }
                        mTracks[i] = null;
                    }
                }
            });
            mExec.shutdown();
        }
    }
}
