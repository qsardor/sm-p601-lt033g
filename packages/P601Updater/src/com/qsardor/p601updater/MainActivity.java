package com.qsardor.p601updater;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.PowerManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;

public class MainActivity extends Activity {
    private static final String REPO_URL = "https://github.com/qsardor/sm-p601-lt033g";
    private static final String ISSUES_URL = REPO_URL + "/issues/new";
    private static final String DOCS_URL = REPO_URL + "/tree/main/docs";
    private static final String OTA_JSON_URL =
            "https://raw.githubusercontent.com/qsardor/sm-p601-lt033g/main/ota/latest.json";

    private TextView statusView;
    private Button checkBtn;
    private Button downloadBtn;
    private Button installBtn;

    private String pendingZipUrl = null;
    private String pendingSha256 = null;
    private String pendingBuildId = null;
    private String downloadedZipPath = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#FF0084A3"));

        int pad = dp(20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#FFF4F7F9"));

        // TouchWiz Teal-Cyan Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Color.parseColor("#FF00A2C7"));
        header.setPadding(pad, dp(22), pad, dp(18));

        TextView title = new TextView(this);
        title.setText("System Update");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Build " + Build.DISPLAY + "  •  github.com/qsardor/sm-p601-lt033g");
        subtitle.setTextColor(Color.parseColor("#E6FFFFFF"));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        subtitle.setPadding(0, dp(4), 0, 0);
        header.addView(subtitle);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(pad, pad, pad, pad);

        // Device Info Card
        TextView infoCard = makeCard(
                "Device: " + Build.MODEL + " (" + Build.DEVICE + ")\n" +
                "Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n" +
                "Build ID: " + Build.DISPLAY + "\n" +
                "Kernel: " + readKernelVersion() + "\n" +
                "Memory: " + readMemSummary()
        );
        body.addView(infoCard);

        // Status Card
        statusView = makeCard("Tap Check for Updates to see if a newer build is available.");
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sp.topMargin = dp(14);
        statusView.setLayoutParams(sp);
        body.addView(statusView);

        // Action Buttons
        checkBtn = makeButton("Check for Updates", "#FF00A2C7", Color.WHITE);
        checkBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new CheckUpdateTask().execute();
            }
        });
        body.addView(checkBtn);

        downloadBtn = makeButton("Download Update", "#FF007A96", Color.WHITE);
        downloadBtn.setVisibility(View.GONE);
        downloadBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pendingZipUrl != null) {
                    if (pendingZipUrl.endsWith(".zip")) {
                        new DownloadUpdateTask().execute(pendingZipUrl, pendingSha256, pendingBuildId);
                    } else {
                        openUrl(pendingZipUrl);
                    }
                }
            }
        });
        body.addView(downloadBtn);

        installBtn = makeButton("Install & Reboot", "#FF1E7E34", Color.WHITE);
        installBtn.setVisibility(View.GONE);
        installBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmAndInstallTwrp();
            }
        });
        body.addView(installBtn);

        Button bugBtn = makeButton("Report a Bug", "#FF2E3B42", Color.WHITE);
        bugBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPrefilledBugReport();
            }
        });
        body.addView(bugBtn);

        Button docsBtn = makeButton("Source & Guides", "#FFE3ECF0", Color.parseColor("#FF1A2A32"));
        docsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(DOCS_URL);
            }
        });
        body.addView(docsBtn);

        scroll.addView(body);
        root.addView(scroll);
        setContentView(root);
    }

    private TextView makeCard(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#FF1E2A30"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setLineSpacing(dp(3), 1.0f);
        tv.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), Color.parseColor("#FFD8E3E8"));
        tv.setBackground(bg);
        return tv;
    }

    private Button makeButton(String label, String bgHex, int textColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(8));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        b.setLayoutParams(lp);
        return b;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "No browser found: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String readKernelVersion() {
        String ver = System.getProperty("os.version");
        if (ver != null && !ver.trim().isEmpty()) return ver.trim();
        try {
            BufferedReader br = new BufferedReader(new FileReader("/proc/version"));
            String line = br.readLine();
            br.close();
            if (line != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length >= 3 && "Linux".equals(parts[0]) && "version".equals(parts[1])) {
                    return parts[2];
                }
                return line.trim();
            }
            return "unknown";
        } catch (Exception e) {
            return "unknown";
        }
    }

    private String readMemSummary() {
        String mem = "?", swap = "?";
        try {
            BufferedReader br = new BufferedReader(new FileReader("/proc/meminfo"));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("MemTotal:")) mem = kbToMb(line);
                if (line.startsWith("SwapTotal:")) swap = kbToMb(line);
            }
            br.close();
        } catch (Exception ignored) {}
        return mem + " RAM + " + swap + " ZRAM";
    }

    private String kbToMb(String line) {
        try {
            String[] parts = line.trim().split("\\s+");
            long kb = Long.parseLong(parts[1]);
            return (kb / 1024) + " MB";
        } catch (Exception e) {
            return "?";
        }
    }

    private String readRecentCrashLog() {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"logcat", "-b", "crash", "-d", "-t", "20"});
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null && sb.length() < 1200) {
                sb.append(line).append("\n");
            }
            br.close();
            String out = sb.toString().trim();
            return out.isEmpty() ? "(no recent crashes)" : out;
        } catch (Exception e) {
            return "(logcat unavailable)";
        }
    }

    private void openPrefilledBugReport() {
        try {
            String title = "[SM-P601 " + Build.DISPLAY + "] Bug report";
            String body =
                    "### Device Diagnostics (Auto-filled, no personal data)\n" +
                    "- **Device:** " + Build.MODEL + " (`" + Build.DEVICE + "`)\n" +
                    "- **Build ID:** `" + Build.DISPLAY + "`\n" +
                    "- **Android:** " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n" +
                    "- **Kernel:** `" + readKernelVersion() + "`\n" +
                    "- **Memory:** " + readMemSummary() + "\n\n" +
                    "### What happened?\n" +
                    "(Describe the issue here)\n\n" +
                    "### Recent Crash Log\n```\n" + readRecentCrashLog() + "\n```\n";
            String url = ISSUES_URL + "?title=" + URLEncoder.encode(title, "UTF-8")
                    + "&body=" + URLEncoder.encode(body, "UTF-8");
            openUrl(url);
        } catch (Exception e) {
            openUrl(ISSUES_URL);
        }
    }

    private class CheckUpdateTask extends AsyncTask<Void, Void, String> {
        private boolean hasUpdate = false;

        @Override
        protected void onPreExecute() {
            checkBtn.setEnabled(false);
            downloadBtn.setVisibility(View.GONE);
            statusView.setText("Checking for updates...");
        }

        @Override
        protected String doInBackground(Void... voids) {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(OTA_JSON_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                int code = conn.getResponseCode();
                if (code != 200) {
                    return "Could not check for updates (HTTP " + code + ").";
                }
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONObject obj = new JSONObject(sb.toString());
                String remoteId = obj.optString("build_id", "");
                String ver = obj.optString("version", "");
                String date = obj.optString("date", "");
                String changelog = obj.optString("changelog", "");
                pendingZipUrl = obj.optString("zip_url", REPO_URL + "/releases/latest");
                pendingSha256 = obj.optString("sha256", "");
                pendingBuildId = remoteId;

                if (remoteId.equals(Build.DISPLAY)) {
                    return "Up to date! Current build (" + Build.DISPLAY + ") matches latest release v" + ver + " (" + date + ").\n\n" + changelog;
                } else {
                    hasUpdate = true;
                    return "Update available: " + remoteId + " (v" + ver + ", " + date + ")\n\n" + changelog;
                }
            } catch (Exception e) {
                return "Update check failed: " + e.getMessage();
            } finally {
                if (conn != null) conn.disconnect();
            }
        }

        @Override
        protected void onPostExecute(String result) {
            checkBtn.setEnabled(true);
            statusView.setText(result);
            downloadBtn.setVisibility(hasUpdate ? View.VISIBLE : View.GONE);
        }
    }

    private class DownloadUpdateTask extends AsyncTask<String, Integer, String> {
        @Override
        protected void onPreExecute() {
            downloadBtn.setEnabled(false);
            statusView.setText("Downloading update...");
        }

        @Override
        protected String doInBackground(String... args) {
            String zipUrl = args[0];
            String expectedSha = args[1];
            String buildId = args[2];
            HttpURLConnection conn = null;
            try {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                dir.mkdirs();
                File outFile = new File(dir, "SM-P601-" + buildId + ".zip");
                conn = (HttpURLConnection) new URL(zipUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                InputStream in = conn.getInputStream();
                FileOutputStream fos = new FileOutputStream(outFile);
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    fos.write(buf, 0, n);
                    md.update(buf, 0, n);
                }
                fos.close();
                in.close();
                StringBuilder hex = new StringBuilder();
                for (byte b : md.digest()) hex.append(String.format("%02x", b));
                String actualSha = hex.toString();
                if (expectedSha != null && !expectedSha.isEmpty() && !expectedSha.equalsIgnoreCase(actualSha)) {
                    outFile.delete();
                    return "SHA-256 mismatch! File deleted for safety.";
                }
                downloadedZipPath = outFile.getAbsolutePath();
                return "Update downloaded and verified.\nTap 'Install & Reboot' to install in recovery.";
            } catch (Exception e) {
                return "Download failed: " + e.getMessage();
            } finally {
                if (conn != null) conn.disconnect();
            }
        }

        @Override
        protected void onPostExecute(String result) {
            downloadBtn.setEnabled(true);
            statusView.setText(result);
            installBtn.setVisibility(downloadedZipPath != null ? View.VISIBLE : View.GONE);
        }
    }

    private void confirmAndInstallTwrp() {
        if (downloadedZipPath == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Install Update in TWRP?")
                .setMessage("The tablet will reboot into TWRP, flash:\n" + downloadedZipPath + "\nwipe cache, and reboot automatically.")
                .setPositiveButton("Install & Reboot", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        installViaTwrpOpenRecoveryScript(downloadedZipPath);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void installViaTwrpOpenRecoveryScript(String zipPath) {
        String twrpPath = zipPath.replace("/storage/emulated/0/", "/data/media/0/");
        String script = "install " + twrpPath + "\nwipe cache\nreboot system\n";
        try {
            File recDir = new File("/cache/recovery");
            recDir.mkdirs();
            File ors = new File(recDir, "openrecoveryscript");
            FileOutputStream fos = new FileOutputStream(ors);
            fos.write(script.getBytes("UTF-8"));
            fos.close();
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) pm.reboot("recovery");
        } catch (Exception e) {
            // Fallback via built-in LineageOS su if cache write requires root
            try {
                String cmd = "mkdir -p /cache/recovery && printf 'install " + twrpPath
                        + "\\nwipe cache\\nreboot system\\n' > /cache/recovery/openrecoveryscript && reboot recovery";
                Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            } catch (Exception ex) {
                statusView.setText("Auto-flash setup failed: " + ex.getMessage());
            }
        }
    }
}
