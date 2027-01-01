package com.qsardor.aircommand;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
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
import java.util.ArrayList;
import java.util.List;

public class ScreenWriteActivity extends Activity {
    private Bitmap mBaseBitmap;
    private AnnotateView mAnnotateView;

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
        mAnnotateView = new AnnotateView(this, mBaseBitmap);
        root.addView(mAnnotateView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.argb(215, 22, 26, 32));
        toolbar.setPadding(20, 12, 20, 12);

        addColorSwatch(toolbar, Color.parseColor("#FF3B30"));
        addColorSwatch(toolbar, Color.parseColor("#00AEEF"));
        addColorSwatch(toolbar, Color.parseColor("#FFD60A"));
        addColorSwatch(toolbar, Color.WHITE);
        addColorSwatch(toolbar, Color.BLACK);

        toolbar.addView(makeBtn("Undo", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mAnnotateView.undo();
            }
        }));
        toolbar.addView(makeBtn("Save", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveAnnotated();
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
    }

    private void addColorSwatch(LinearLayout bar, final int color) {
        View v = new View(this);
        v.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(42, 42);
        lp.setMargins(10, 0, 10, 0);
        v.setLayoutParams(lp);
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                mAnnotateView.setPenColor(color);
            }
        });
        bar.addView(v);
    }

    private Button makeBtn(String label, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15f);
        b.setPadding(18, 6, 18, 6);
        b.setOnClickListener(l);
        return b;
    }

    private void saveAnnotated() {
        try {
            Bitmap outBmp = mAnnotateView.exportAnnotated();
            File f = ScreenCaptureUtil.saveBitmap(this, outBmp, "Screenshots", "ScreenWrite");
            Toast.makeText(this, "Saved to Pictures/Screenshots/" + f.getName(), Toast.LENGTH_SHORT).show();
            finish();
        } catch (Throwable t) {
            Toast.makeText(this, "Save failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static class Stroke {
        final Path path;
        final Paint paint;
        Stroke(Path p, Paint pt) {
            path = p;
            paint = pt;
        }
    }

    private static class AnnotateView extends View {
        private final Bitmap mBg;
        private final List<Stroke> mStrokes = new ArrayList<Stroke>();
        private final Paint mBmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private Path mCurrentPath;
        private int mColor = Color.parseColor("#FF3B30");

        AnnotateView(Context ctx, Bitmap bg) {
            super(ctx);
            mBg = bg;
        }

        void setPenColor(int c) {
            mColor = c;
        }

        void undo() {
            if (!mStrokes.isEmpty()) {
                mStrokes.remove(mStrokes.size() - 1);
                invalidate();
            }
        }

        Bitmap exportAnnotated() {
            Bitmap bmp = Bitmap.createBitmap(Math.max(1, getWidth()), Math.max(1, getHeight()), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            draw(c);
            return bmp;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawBitmap(mBg, null, new RectF(0, 0, getWidth(), getHeight()), mBmpPaint);
            for (Stroke s : mStrokes) {
                canvas.drawPath(s.path, s.paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mCurrentPath = new Path();
                    mCurrentPath.moveTo(x, y);
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                    p.setColor(mColor);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeCap(Paint.Cap.ROUND);
                    p.setStrokeJoin(Paint.Join.ROUND);
                    p.setStrokeWidth(7f);
                    mStrokes.add(new Stroke(mCurrentPath, p));
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (mCurrentPath != null) {
                        mCurrentPath.lineTo(x, y);
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    mCurrentPath = null;
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }
    }
}
