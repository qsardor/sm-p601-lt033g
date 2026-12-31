package org.shev.aircommand;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;

/**
 * Clean-room open-source TouchWiz 5.1.1 semicircular Air Command radial launcher
 * for SM-P601 Wacom EMR S-Pen & touch.
 */
public class AirCommandActivity extends Activity {
    private static final String[] LABELS = {
        "Camera", "Gallery", "Browser", "Calc", "Settings"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(new RadialFanView(this));
    }

    private void launchSlice(int idx) {
        Intent intent = null;
        switch (idx) {
            case 0:
                intent = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
                break;
            case 1:
                intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_APP_GALLERY);
                break;
            case 2:
                intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_APP_BROWSER);
                break;
            case 3:
                intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_APP_CALCULATOR);
                break;
            case 4:
                intent = new Intent(Settings.ACTION_SETTINGS);
                break;
            default:
                break;
        }
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(intent);
            } catch (Exception ignored) {
            }
        }
        finish();
    }

    private class RadialFanView extends View {
        private final Paint mDimPaint = new Paint();
        private final Paint mArcBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mArcBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mCenterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF mOuterRect = new RectF();
        private float mCx, mCy, mOuterR, mInnerR;

        RadialFanView(Context ctx) {
            super(ctx);
            float d = ctx.getResources().getDisplayMetrics().density;
            mDimPaint.setColor(0x88000000);
            mArcBg.setColor(0xE8005370);
            mArcBg.setStyle(Paint.Style.FILL);
            mArcBorder.setColor(0xFF00C4CC);
            mArcBorder.setStyle(Paint.Style.STROKE);
            mArcBorder.setStrokeWidth(2.5f * d);
            mCenterPaint.setColor(0xFF0094B0);
            mTextPaint.setColor(0xFFFFFFFF);
            mTextPaint.setTextSize(15f * d);
            mTextPaint.setTextAlign(Paint.Align.CENTER);
            mOuterR = 175f * d;
            mInnerR = 54f * d;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            mCx = w * 0.5f;
            mCy = h * 0.58f;
            mOuterRect.set(mCx - mOuterR, mCy - mOuterR, mCx + mOuterR, mCy + mOuterR);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawRect(0, 0, getWidth(), getHeight(), mDimPaint);
            // Semicircular TouchWiz Air Command fan (180 deg across top)
            canvas.drawArc(mOuterRect, 180f, 180f, true, mArcBg);
            canvas.drawArc(mOuterRect, 180f, 180f, true, mArcBorder);

            float sweep = 180f / LABELS.length;
            for (int i = 0; i < LABELS.length; i++) {
                float startDeg = 180f + i * sweep;
                float midRad = (float) Math.toRadians(startDeg + sweep * 0.5f);
                if (i > 0) {
                    float sepRad = (float) Math.toRadians(startDeg);
                    canvas.drawLine(
                        mCx + (float) Math.cos(sepRad) * mInnerR,
                        mCy + (float) Math.sin(sepRad) * mInnerR,
                        mCx + (float) Math.cos(sepRad) * mOuterR,
                        mCy + (float) Math.sin(sepRad) * mOuterR,
                        mArcBorder
                    );
                }
                float tr = (mInnerR + mOuterR) * 0.55f;
                float tx = mCx + (float) Math.cos(midRad) * tr;
                float ty = mCy + (float) Math.sin(midRad) * tr + 6f;
                canvas.drawText(LABELS[i], tx, ty, mTextPaint);
            }
            canvas.drawCircle(mCx, mCy, mInnerR, mCenterPaint);
            canvas.drawCircle(mCx, mCy, mInnerR, mArcBorder);
            canvas.drawText("S-Pen", mCx, mCy + 6f, mTextPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                float dx = event.getX() - mCx;
                float dy = event.getY() - mCy;
                float dist = (float) Math.hypot(dx, dy);
                if (dist >= mInnerR && dist <= mOuterR && dy <= 0f) {
                    double deg = Math.toDegrees(Math.atan2(dy, dx));
                    if (deg < 0) deg += 360.0;
                    int idx = (int) ((deg - 180.0) / (180.0 / LABELS.length));
                    if (idx >= 0 && idx < LABELS.length) {
                        launchSlice(idx);
                        return true;
                    }
                }
                finish();
                return true;
            }
            return true;
        }
    }
}
