package com.qsardor.aircommand;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class PenWindowActivity extends Activity {
    private List<ResolveInfo> mApps = new ArrayList<ResolveInfo>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#FAFAFA"));
        root.setPadding(24, 20, 24, 20);

        TextView header = new TextView(this);
        header.setText(R.string.pen_window);
        header.setTextSize(19f);
        header.setTextColor(Color.parseColor("#1E242B"));
        header.setPadding(8, 0, 8, 16);
        root.addView(header);

        final PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN, null);
        query.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(query, 0);
        for (ResolveInfo ri : found) {
            if (!getPackageName().equals(ri.activityInfo.packageName)) {
                mApps.add(ri);
            }
        }
        Collections.sort(mApps, new Comparator<ResolveInfo>() {
            @Override
            public int compare(ResolveInfo a, ResolveInfo b) {
                return a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString());
            }
        });

        GridView grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setHorizontalSpacing(16);
        grid.setVerticalSpacing(20);
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return mApps.size(); }
            @Override public Object getItem(int pos) { return mApps.get(pos); }
            @Override public long getItemId(int pos) { return pos; }
            @Override
            public View getView(int pos, View convertView, ViewGroup parent) {
                ResolveInfo ri = mApps.get(pos);
                LinearLayout item = new LinearLayout(PenWindowActivity.this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setGravity(Gravity.CENTER_HORIZONTAL);
                item.setPadding(8, 12, 8, 12);

                ImageView iv = new ImageView(PenWindowActivity.this);
                iv.setImageDrawable(ri.loadIcon(pm));
                item.addView(iv, new LinearLayout.LayoutParams(96, 96));

                TextView tv = new TextView(PenWindowActivity.this);
                tv.setText(ri.loadLabel(pm));
                tv.setTextColor(Color.parseColor("#222222"));
                tv.setTextSize(13f);
                tv.setMaxLines(1);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(0, 8, 0, 0);
                item.addView(tv);
                return item;
            }
        });
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                launchFloating(mApps.get(pos));
            }
        });

        root.addView(grid, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 680));
        setContentView(root);
    }

    private void launchFloating(ResolveInfo ri) {
        try {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int w = Math.round(dm.widthPixels * 0.55f);
            int h = Math.round(dm.heightPixels * 0.65f);
            int left = (dm.widthPixels - w) / 2;
            int top = (dm.heightPixels - h) / 2;

            Intent launch = new Intent(Intent.ACTION_MAIN);
            launch.addCategory(Intent.CATEGORY_LAUNCHER);
            launch.setClassName(ri.activityInfo.packageName, ri.activityInfo.name);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);

            ActivityOptions opts = ActivityOptions.makeBasic();
            opts.setLaunchBounds(new Rect(left, top, left + w, top + h));
            startActivity(launch, opts.toBundle());
            finish();
        } catch (Throwable t) {
            Toast.makeText(this, "Could not open window: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
