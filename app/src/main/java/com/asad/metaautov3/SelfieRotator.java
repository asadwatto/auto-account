package com.asad.metaautov3;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import java.io.File;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class SelfieRotator {
    private static final Set<String> usedPaths = new HashSet<>();
    private static final Random RNG = new Random();

    public static boolean stageFreshSelfieAsNewestPhoto(Context ctx) {
        try {
            File[] roots = {
                new File("/sdcard/Download/men_selfies_pool"),
                new File("/sdcard/Download"),
                new File("/sdcard/Pictures/MetaSelfies")
            };
            List<File> pool = new ArrayList<>();
            for (File dir : roots) {
                if (dir.exists() && dir.isDirectory()) {
                    File[] files = dir.listFiles();
                    if (files != null) {
                        for (File f : files) {
                            String n = f.getName().toLowerCase();
                            if (f.isFile() && f.length() > 7000 && !n.startsWith("asad_staged_")
                                && (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png"))) {
                                pool.add(f);
                            }
                        }
                    }
                }
            }
            if (pool.isEmpty()) return false;

            List<File> unused = new ArrayList<>();
            for (File f : pool) {
                if (!usedPaths.contains(f.getAbsolutePath())) unused.add(f);
            }
            if (unused.isEmpty()) {
                usedPaths.clear();
                unused.addAll(pool);
            }
            File chosen = unused.get(RNG.nextInt(unused.size()));
            usedPaths.add(chosen.getAbsolutePath());

            Bitmap src = BitmapFactory.decodeFile(chosen.getAbsolutePath());
            if (src == null) return false;

            int mx = Math.max(2, (int) (src.getWidth() * (0.01 + RNG.nextDouble() * 0.02)));
            int my = Math.max(2, (int) (src.getHeight() * (0.01 + RNG.nextDouble() * 0.02)));
            Bitmap cropped = Bitmap.createBitmap(src, mx, my, src.getWidth() - mx * 2, src.getHeight() - my * 2);

            long now = System.currentTimeMillis();
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "asad_staged_" + now + ".jpg");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            cv.put(MediaStore.Images.Media.DATE_ADDED, now / 1000);
            cv.put(MediaStore.Images.Media.DATE_MODIFIED, now / 1000);
            cv.put(MediaStore.Images.Media.DATE_TAKEN, now);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/Camera");
            }

            Uri uri = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri != null) {
                try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) {
                    cropped.compress(Bitmap.CompressFormat.JPEG, 92, os);
                }
                BotSharedState.log("📸 تازہ یونیک سیلفی گیلری کے نمبر #1 پر تیار کر دی گئی: " + chosen.getName());
                return true;
            }
        } catch (Exception e) {
            BotSharedState.log("⚠️ سیلفی سٹیجنگ نوٹ: " + e.getMessage());
        }
        return false;
    }
}
