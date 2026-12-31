package com.android.systemui.statusbar.phone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * Clean-room TouchWiz Lollipop 5.1.1 Water-Ripple & Luminous Ring lockscreen effect.
 * Zero per-frame heap allocations; auto-stops invalidating when all ripples settle.
 */
public class TouchWizRippleView extends View {
    private static final int MAX_RIPPLES = 12;
    private static final long RIPPLE_DURATION_MS = 650L;

    private final float[] mX = new float[MAX_RIPPLES];
    private final float[] mY = new float[MAX_RIPPLES];
    private final long[] mStartMs = new long[MAX_RIPPLES];
    private final boolean[] mActive = new boolean[MAX_RIPPLES];
    private int mNextSlot = 0;
    private long mLastMoveSpawnMs = 0L;

    private final Paint mOuterRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mInnerRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mGlowFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float mMaxRadiusPx;

    public TouchWizRippleView(Context context) {
        super(context);
        float d = context.getResources().getDisplayMetrics().density;
        mMaxRadiusPx = 155f * d;

        mOuterRing.setStyle(Paint.Style.STROKE);
        mOuterRing.setStrokeWidth(3.2f * d);
        mOuterRing.setColor(0xFFFFFFFF);

        mInnerRing.setStyle(Paint.Style.STROKE);
        mInnerRing.setStrokeWidth(1.6f * d);
        mInnerRing.setColor(0xFF4CE8FF);

        mGlowFill.setStyle(Paint.Style.FILL);
        mGlowFill.setColor(0xFF00C4CC);

        setClickable(false);
        setFocusable(false);
    }

    public void onKeyguardTouch(MotionEvent event) {
        int action = event.getActionMasked();
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) {
            spawnRipple(event.getX(), event.getY(), now);
            mLastMoveSpawnMs = now;
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (now - mLastMoveSpawnMs >= 65L) {
                spawnRipple(event.getX(), event.getY(), now);
                mLastMoveSpawnMs = now;
            }
        }
    }

    private void spawnRipple(float x, float y, long now) {
        int idx = mNextSlot;
        mNextSlot = (mNextSlot + 1) % MAX_RIPPLES;
        mX[idx] = x;
        mY[idx] = y;
        mStartMs[idx] = now;
        mActive[idx] = true;
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean anyActive = false;

        for (int i = 0; i < MAX_RIPPLES; i++) {
            if (!mActive[i]) continue;
            long elapsed = now - mStartMs[i];
            if (elapsed >= RIPPLE_DURATION_MS) {
                mActive[i] = false;
                continue;
            }
            anyActive = true;
            float t = (float) elapsed / (float) RIPPLE_DURATION_MS;
            // Smooth water-wave ease-out
            float ease = 1f - (1f - t) * (1f - t);
            float r = (18f + ease * mMaxRadiusPx);
            float fade = 1f - t;

            mGlowFill.setAlpha((int) (46f * fade * fade));
            canvas.drawCircle(mX[i], mY[i], r * 0.85f, mGlowFill);

            mOuterRing.setAlpha((int) (185f * fade));
            canvas.drawCircle(mX[i], mY[i], r, mOuterRing);

            mInnerRing.setAlpha((int) (150f * fade));
            canvas.drawCircle(mX[i], mY[i], r * 0.68f, mInnerRing);
        }

        if (anyActive) {
            postInvalidateOnAnimation();
        }
    }
}
