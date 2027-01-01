package com.qsardor.aircommand;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaScannerConnection;
import android.os.Environment;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class ScreenCaptureUtil {
    private static Bitmap sPendingCapture;

    public static void setPendingCapture(Bitmap bmp) {
        sPendingCapture = bmp;
    }

    public static Bitmap consumePendingCapture() {
        Bitmap b = sPendingCapture;
        sPendingCapture = null;
        return b;
    }

    public static Bitmap captureScreen(Context ctx) {
        WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        int w = dm.widthPixels;
        int h = dm.heightPixels;

        // 1. Primary: SurfaceControl.screenshot(int, int) via reflection (fast, works for platform priv-app)
        try {
            Class<?> sc = Class.forName("android.view.SurfaceControl");
            Method m = sc.getMethod("screenshot", int.class, int.class);
            Bitmap bmp = (Bitmap) m.invoke(null, w, h);
            if (bmp != null && bmp.getWidth() > 0 && bmp.getHeight() > 0) {
                return bmp.copy(Bitmap.Config.ARGB_8888, true);
            }
        } catch (Throwable ignored) {
        }

        // 2. Fallback: screencap -p to app cache
        File tmp = new File(ctx.getCacheDir(), "aircmd_cap.png");
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"screencap", "-p", tmp.getAbsolutePath()});
            p.waitFor();
            if (tmp.exists() && tmp.length() > 1000) {
                Bitmap bmp = BitmapFactory.decodeFile(tmp.getAbsolutePath());
                tmp.delete();
                if (bmp != null) {
                    return bmp.copy(Bitmap.Config.ARGB_8888, true);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static File saveBitmap(Context ctx, Bitmap bmp, String subFolder, String prefix) throws Exception {
        File pictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
        File dir = new File(pictures, subFolder);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File out = new File(dir, prefix + "_" + ts + ".png");
        FileOutputStream fos = new FileOutputStream(out);
        try {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.flush();
        } finally {
            fos.close();
        }
        MediaScannerConnection.scanFile(ctx, new String[]{out.getAbsolutePath()}, new String[]{"image/png"}, null);
        return out;
    }
}
