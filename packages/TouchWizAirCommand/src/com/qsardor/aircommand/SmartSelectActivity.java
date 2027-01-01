package com.qsardor.aircommand;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.File;

public class SmartSelectActivity extends Activity {
    private Bitmap mBaseBitmap;
    private CropView mCropView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mBaseBitmap = ScreenCaptureUtil.consumePendingCapture();
        if (mBaseBitmap == null) {
            Toast.makeText(this, "No screenshot available", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        FrameLayout root = new FrameLayout(this);
        mCropView = new CropView(this, mBaseBitmap);
        root.addView(mCropView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.argb(215, 22, 26, 32));
        toolbar.setPadding(20, 12, 20, 12);

        toolbar.addView(makeBtn("Save Crop", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveCrop();
            }
        }));
        toolbar.addView(makeBtn("Cancel", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        }));

        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        tlp.topMargin = 36;
        root.addView(toolbar, tlp);

        setContentView(root);
        Toast.makeText(this, "Drag to select area, then tap Save Crop", Toast.LENGTH_SHORT).show();
    }

    private Button makeBtn(String label, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15f);
        b.setPadding(20, 6, 20, 6);
        b.setOnClickListener(l);
        return b;
    }

    private void saveCrop() {
        try {
            Bitmap cropped = mCropView.getCroppedBitmap();
            if (cropped == null) {
                Toast.makeText(this, "Drag to select a region first", Toast.LENGTH_SHORT).show();
                return;
            }
            File f = ScreenCaptureUtil.saveBitmap(this, cropped, "Screenshots", "SmartSelect");
            Toast.makeText(this, "Saved to Pictures/Screenshots/" + f.getName(), Toast.LENGTH_SHORT).show();
            finish();
        } catch (Throwable t) {
            Toast.makeText(this, "Save failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static class CropView extends View {
        private final Bitmap mBg;
        private final Paint mBmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint mDimPaint = new Paint();
        private final Paint mBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float mStartX, mStartY, mEndX, mEndY;
        private boolean mHasSelection = false;

        CropView(Context ctx, Bitmap bg) {
            super(ctx);
            mBg = bg;
            mDimPaint.setColor(Color.argb(130, 0, 0, 0));
            mBorderPaint.setColor(Color.parseColor("#00AEEF"));
            mBorderPaint.setStyle(Paint.Style.STROKE);
            mBorderPaint.setStrokeWidth(5f);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (!mHasSelection && w > 0 && h > 0) {
                mStartX = w * 0.2f;
                mStartY = h * 0.2f;
                mEndX = w * 0.8f;
                mEndY = h * 0.8f;
                mHasSelection = true;
            }
        }

        Bitmap getCroppedBitmap() {
            if (!mHasSelection || getWidth() <= 0 || getHeight() <= 0) return null;
            float sx = (float) mBg.getWidth() / getWidth();
            float sy = (float) mBg.getHeight() / getHeight();
            int left = Math.max(0, Math.round(Math.min(mStartX, mEndX) * sx));
            int top = Math.max(0, Math.round(Math.min(mStartY, mEndY) * sy));
            int right = Math.min(mBg.getWidth(), Math.round(Math.max(mStartX, mEndX) * sx));
            int bottom = Math.min(mBg.getHeight(), Math.round(Math.max(mStartY, mEndY) * sy));
            int cw = right - left;
            int ch = bottom - top;
            if (cw < 20 || ch < 20) return null;
            return Bitmap.createBitmap(mBg, left, top, cw, ch);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawBitmap(mBg, null, new RectF(0, 0, getWidth(), getHeight()), mBmpPaint);
            canvas.drawRect(0, 0, getWidth(), getHeight(), mDimPaint);
            if (mHasSelection) {
                float l = Math.min(mStartX, mEndX);
                float t = Math.min(mStartY, mEndY);
                float r = Math.max(mStartX, mEndX);
                float b = Math.max(mStartY, mEndY);
                float sx = (float) mBg.getWidth() / getWidth();
                float sy = (float) mBg.getHeight() / getHeight();
                Rect src = new Rect(Math.round(l * sx), Math.round(t * sy), Math.round(r * sx), Math.round(b * sy));
                RectF dst = new RectF(l, t, r, b);
                canvas.drawBitmap(mBg, src, dst, mBmpPaint);
                canvas.drawRect(dst, mBorderPaint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mStartX = event.getX();
                    mStartY = event.getY();
                    mEndX = mStartX;
                    mEndY = mStartY;
                    mHasSelection = true;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    mEndX = event.getX();
                    mEndY = event.getY();
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }
    }
}
