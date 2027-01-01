package com.qsardor.aircommand;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Toast;

public class AirCommandActivity extends Activity {
    private SoundPool mSoundPool;
    private int mSfxOpen = 0;
    private int mSfxClose = 0;
    private boolean mSoundLoaded = false;
    private boolean mLaunchingAction = false;
    private AirWheelView mWheelView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        mSoundPool = new SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attrs).build();
        mSoundPool.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
            @Override
            public void onLoadComplete(SoundPool sp, int sampleId, int status) {
                if (status == 0 && sampleId == mSfxOpen && !mSoundLoaded) {
                    mSoundLoaded = true;
                    sp.play(mSfxOpen, 0.7f, 0.7f, 1, 0, 1.0f);
                }
            }
        });
        mSfxOpen = mSoundPool.load(this, R.raw.airbutton_open, 1);
        mSfxClose = mSoundPool.load(this, R.raw.airbutton_close, 1);

        mWheelView = new AirWheelView(this);
        setContentView(mWheelView);

        mWheelView.setScaleX(0.72f);
        mWheelView.setScaleY(0.72f);
        mWheelView.setAlpha(0f);
        mWheelView.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(190)
                .setInterpolator(new DecelerateInterpolator(2.0f))
                .start();
    }

    private void dismissWithSound() {
        if (mLaunchingAction) return;
        mLaunchingAction = true;
        if (mSoundPool != null && mSfxClose != 0) {
            mSoundPool.play(mSfxClose, 0.65f, 0.65f, 1, 0, 1.0f);
        }
        finish();
        overridePendingTransition(0, 0);
    }

    private void launchSector(int index) {
        if (mLaunchingAction) return;
        mLaunchingAction = true;

        if (index == 0) {
            // Action Memo
            startActivity(new Intent(this, ActionMemoActivity.class));
            finish();
            overridePendingTransition(0, 0);
        } else if (index == 1 || index == 2) {
            // Smart Select (1) or Screen Write (2): hide wheel first, capture screen cleanly, then launch
            final boolean isScreenWrite = (index == 2);
            mWheelView.setVisibility(View.INVISIBLE);
            getWindow().setDimAmount(0f);
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    Bitmap bmp = ScreenCaptureUtil.captureScreen(AirCommandActivity.this);
                    if (bmp == null) {
                        Toast.makeText(AirCommandActivity.this, "Could not capture screen", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }
                    ScreenCaptureUtil.setPendingCapture(bmp);
                    Intent i = new Intent(AirCommandActivity.this,
                            isScreenWrite ? ScreenWriteActivity.class : SmartSelectActivity.class);
                    startActivity(i);
                    finish();
                    overridePendingTransition(0, 0);
                }
            }, 140);
        } else if (index == 3) {
            // Pen Window
            startActivity(new Intent(this, PenWindowActivity.class));
            finish();
            overridePendingTransition(0, 0);
        }
    }

    @Override
    public void onBackPressed() {
        dismissWithSound();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mSoundPool != null) {
            mSoundPool.release();
            mSoundPool = null;
        }
    }

    private class AirWheelView extends View {
        private final Bitmap mBg;
        private final Bitmap mCenter;
        private final Bitmap mCenterShadow;
        private final Bitmap mFocus;
        private final Bitmap[] mIcons;
        private final String[] mLabels;
        // Authentic 225-degree TouchWiz 5.1.1 fan arc: 175 deg -> 400 deg (4 sectors of 56.25 deg)
        private final float[] mSectorAngles = new float[]{203.1f, 259.4f, 315.6f, 371.9f};

        private final Paint mBmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mFocusGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private float mCenterX;
        private float mCenterY;
        private float mWheelSize;
        private int mActiveSector = -1;

        AirWheelView(Context ctx) {
            super(ctx);
            mBg = BitmapFactory.decodeResource(getResources(), R.drawable.airbutton_global_bg);
            mCenter = BitmapFactory.decodeResource(getResources(), R.drawable.airbutton_global_center);
            mCenterShadow = BitmapFactory.decodeResource(getResources(), R.drawable.airbutton_global_center_shadow);
            mFocus = BitmapFactory.decodeResource(getResources(), R.drawable.airbutton_global_focus01);
            mIcons = new Bitmap[]{
                    BitmapFactory.decodeResource(getResources(), R.drawable.airbutton_global_icon_quickmemo),
                    BitmapFactory.decodeResource(getResources(), R.drawable.airbutton_global_icon_easyclip),
                    BitmapFactory.decodeResource(getResources(), R.drawable.airbutton_global_icon_flashannotation),
                    BitmapFactory.decodeResource(getResources(), R.drawable.airbutton_global_icon_multiwindow)
            };
            mLabels = new String[]{
                    getString(R.string.action_memo),
                    getString(R.string.smart_select),
                    getString(R.string.screen_write),
                    getString(R.string.pen_window)
            };

            mTextPaint.setColor(Color.WHITE);
            mTextPaint.setTextAlign(Paint.Align.CENTER);
            mTextPaint.setFakeBoldText(false);

            mFocusGlowPaint.setColor(Color.argb(115, 0, 174, 239));
            mFocusGlowPaint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            mWheelSize = Math.min(w, h) * 0.44f;
            if (mWheelSize < 560f) mWheelSize = Math.min(Math.min(w, h) * 0.72f, 660f);
            // Position comfortably on right-center (classic Note 10.1 Air Command spot)
            mCenterX = w * 0.54f;
            mCenterY = h * 0.54f;
            mTextPaint.setTextSize(mWheelSize * 0.056f);
        }

        private int hitTestSector(float x, float y) {
            float dx = x - mCenterX;
            float dy = y - mCenterY;
            float dist = (float) Math.hypot(dx, dy);
            float innerR = mWheelSize * 0.21f;
            float outerR = mWheelSize * 0.52f;
            if (dist < innerR || dist > outerR) {
                return -1;
            }
            double deg = Math.toDegrees(Math.atan2(dy, dx));
            if (deg < 0) deg += 360.0;
            // Normalize into [175, 405] span
            double norm = (deg < 60.0) ? (deg + 360.0) : deg;
            if (norm < 175.0 || norm > 400.0) {
                return -1;
            }
            int idx = (int) ((norm - 175.0) / 56.25);
            if (idx < 0) idx = 0;
            if (idx > 3) idx = 3;
            return idx;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float half = mWheelSize * 0.5f;
            RectF bgRect = new RectF(mCenterX - half, mCenterY - half, mCenterX + half, mCenterY + half);

            // 1. Authentic Stock TouchWiz 5.1.1 translucent fan wheel
            if (mBg != null) {
                canvas.drawBitmap(mBg, null, bgRect, mBmpPaint);
            }

            // 2. Highlight active sector with subtle TouchWiz cyan glow arc
            if (mActiveSector >= 0 && mActiveSector < 4) {
                float startDeg = 175.0f + mActiveSector * 56.25f;
                float ringInset = mWheelSize * 0.045f;
                RectF arcRect = new RectF(
                        mCenterX - half + ringInset, mCenterY - half + ringInset,
                        mCenterX + half - ringInset, mCenterY + half - ringInset);
                canvas.drawArc(arcRect, startDeg, 56.25f, true, mFocusGlowPaint);
            }

            // 3. Draw the 4 authentic Stock white-line icons along the fan arc
            float iconRadius = mWheelSize * 0.348f;
            float iconSize = mWheelSize * 0.145f;
            for (int i = 0; i < 4; i++) {
                double rad = Math.toRadians(mSectorAngles[i]);
                float ix = mCenterX + (float) (iconRadius * Math.cos(rad));
                float iy = mCenterY + (float) (iconRadius * Math.sin(rad));
                float scale = (i == mActiveSector) ? 1.12f : 1.0f;
                float ih = (iconSize * scale) * 0.5f;
                RectF ir = new RectF(ix - ih, iy - ih, ix + ih, iy + ih);
                if (mIcons[i] != null) {
                    canvas.drawBitmap(mIcons[i], null, ir, mBmpPaint);
                }
            }

            // 4. Authentic Stock dark center hub + shadow
            float hubHalf = mWheelSize * (264f / 588f) * 0.5f;
            RectF hubRect = new RectF(mCenterX - hubHalf, mCenterY - hubHalf, mCenterX + hubHalf, mCenterY + hubHalf);
            if (mCenterShadow != null) {
                canvas.drawBitmap(mCenterShadow, null, hubRect, mBmpPaint);
            }
            if (mCenter != null) {
                canvas.drawBitmap(mCenter, null, hubRect, mBmpPaint);
            }

            // 5. Center label (active action or "Air Command")
            String label = (mActiveSector >= 0) ? mLabels[mActiveSector] : getString(R.string.app_name);
            String[] words = label.split(" ");
            Paint.FontMetrics fm = mTextPaint.getFontMetrics();
            float lineH = fm.descent - fm.ascent;
            if (words.length == 2) {
                canvas.drawText(words[0], mCenterX, mCenterY - lineH * 0.12f, mTextPaint);
                canvas.drawText(words[1], mCenterX, mCenterY + lineH * 0.85f, mTextPaint);
            } else {
                canvas.drawText(label, mCenterX, mCenterY - (fm.ascent + fm.descent) * 0.5f, mTextPaint);
            }
        }

        @Override
        public boolean onHoverEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_HOVER_MOVE || action == MotionEvent.ACTION_HOVER_ENTER) {
                int hit = hitTestSector(event.getX(), event.getY());
                if (hit != mActiveSector) {
                    mActiveSector = hit;
                    invalidate();
                }
                return true;
            } else if (action == MotionEvent.ACTION_HOVER_EXIT) {
                if (mActiveSector != -1) {
                    mActiveSector = -1;
                    invalidate();
                }
                return true;
            }
            return super.onHoverEvent(event);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            int hit = hitTestSector(event.getX(), event.getY());
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                if (hit != mActiveSector) {
                    mActiveSector = hit;
                    invalidate();
                }
                return true;
            } else if (action == MotionEvent.ACTION_UP) {
                if (hit >= 0) {
                    launchSector(hit);
                } else {
                    dismissWithSound();
                }
                return true;
            }
            return true;
        }
    }
}
