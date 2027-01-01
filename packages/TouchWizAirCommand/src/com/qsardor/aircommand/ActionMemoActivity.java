package com.qsardor.aircommand;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class ActionMemoActivity extends Activity {
    private MemoCanvasView mCanvasView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#FFF4B8"));

        // TouchWiz Action Memo header bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.parseColor("#E6C85C"));
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(24, 14, 18, 14);

        TextView title = new TextView(this);
        title.setText(R.string.action_memo);
        title.setTextColor(Color.parseColor("#3B2F0B"));
        title.setTextSize(18f);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(title);

        addColorDot(bar, Color.parseColor("#1A1A1A"));
        addColorDot(bar, Color.parseColor("#1565C0"));
        addColorDot(bar, Color.parseColor("#C62828"));
        addColorDot(bar, Color.parseColor("#2E7D32"));

        bar.addView(makeBarButton("Undo", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mCanvasView.undo();
            }
        }));
        bar.addView(makeBarButton("Clear", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mCanvasView.clear();
            }
        }));
        bar.addView(makeBarButton("Save", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveMemo();
            }
        }));
        bar.addView(makeBarButton("Close", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        }));

        mCanvasView = new MemoCanvasView(this);
        root.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(mCanvasView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 760));

        setContentView(root);
    }

    private void addColorDot(LinearLayout bar, final int color) {
        View dot = new View(this);
        dot.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(42, 42);
        lp.setMargins(8, 0, 8, 0);
        dot.setLayoutParams(lp);
        dot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mCanvasView.setPenColor(color);
            }
        });
        bar.addView(dot);
    }

    private Button makeBarButton(String text, View.OnClickListener listener) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.parseColor("#3B2F0B"));
        b.setTextSize(14f);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(16, 6, 16, 6);
        b.setOnClickListener(listener);
        return b;
    }

    private void saveMemo() {
        try {
            Bitmap bmp = mCanvasView.exportBitmap();
            File out = ScreenCaptureUtil.saveBitmap(this, bmp, "ActionMemo", "Memo");
            Toast.makeText(this, "Saved to Pictures/ActionMemo/" + out.getName(), Toast.LENGTH_SHORT).show();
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

    private static class MemoCanvasView extends View {
        private final List<Stroke> mStrokes = new ArrayList<Stroke>();
        private final Paint mRulePaint = new Paint();
        private Path mCurrentPath;
        private int mColor = Color.parseColor("#1A1A1A");

        MemoCanvasView(Context ctx) {
            super(ctx);
            setBackgroundColor(Color.parseColor("#FFF4B8"));
            mRulePaint.setColor(Color.parseColor("#26A68A2D"));
            mRulePaint.setStrokeWidth(1.5f);
        }

        void setPenColor(int color) {
            mColor = color;
        }

        void undo() {
            if (!mStrokes.isEmpty()) {
                mStrokes.remove(mStrokes.size() - 1);
                invalidate();
            }
        }

        void clear() {
            mStrokes.clear();
            invalidate();
        }

        Bitmap exportBitmap() {
            Bitmap bmp = Bitmap.createBitmap(Math.max(1, getWidth()), Math.max(1, getHeight()), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            draw(c);
            return bmp;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            for (int y = 72; y < getHeight(); y += 64) {
                canvas.drawLine(24, y, getWidth() - 24, y, mRulePaint);
            }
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
                    float pressure = Math.max(0.4f, Math.min(1.6f, event.getPressure() * 1.4f));
                    p.setStrokeWidth(5.5f * pressure);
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
