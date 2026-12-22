package com.asad.metaautov3;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class MainActivity extends Activity {

    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestStoragePermissions();
        autoDetectInstalledMetaAiPackage();

        webView = new WebView(this);
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(true);
        webView.setBackgroundColor(0xFF000000);
        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new AndroidBridge(), "AsadAndroid");
        webView.loadUrl("file:///android_asset/index.html");
        setContentView(webView);
    }

    private void requestStoragePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES}, 101);
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE}, 102);
        }
    }

    private void autoDetectInstalledMetaAiPackage() {
        try {
            PackageManager pm = getPackageManager();
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            String[] known = {"com.facebook.stella", "com.meta.ai", "com.facebook.metaai", "ai.meta.app"};
            for (String k : known) {
                for (ApplicationInfo ai : apps) {
                    if (k.equalsIgnoreCase(ai.packageName)) {
                        BotSharedState.targetMetaPackage = ai.packageName;
                        return;
                    }
                }
            }
            for (ApplicationInfo ai : apps) {
                String label = pm.getApplicationLabel(ai).toString().toLowerCase();
                if (label.contains("meta ai") && !ai.packageName.equals(getPackageName())) {
                    BotSharedState.targetMetaPackage = ai.packageName;
                    return;
                }
            }
        } catch (Exception ignored) {}
    }

    public class AndroidBridge {

        @JavascriptInterface
        public String getLiveState() {
            try {
                JSONObject j = new JSONObject();
                j.put("acc_enabled", AsadMetaAccessibilityService.instance != null);
                j.put("overlay_enabled", Settings.canDrawOverlays(MainActivity.this));
                j.put("running", BotSharedState.running);
                j.put("paused", BotSharedState.paused);
                j.put("meta_pkg", BotSharedState.targetMetaPackage);
                j.put("full_clear", BotSharedState.fullClearStorageAndCache);
                j.put("swap_baba", BotSharedState.swapToDownloaderBaba);
                j.put("goal", BotSharedState.targetAccountsGoal);
                j.put("created", BotSharedState.createdAccountsCount);
                j.put("card_skipped", BotSharedState.cardSkippedCount);
                j.put("round", BotSharedState.currentRound);
                j.put("mail1", BotSharedState.currentFirstEmail);
                j.put("mail2", BotSharedState.currentSecondBabaEmail);
                j.put("pass", BotSharedState.currentPassword);
                j.put("name", BotSharedState.currentFullName);
                j.put("dob", BotSharedState.currentDobDay + " " + BotSharedState.currentDobMonth + " " + BotSharedState.currentDobYear);
                j.put("step", BotSharedState.currentStepText);
                j.put("logs", BotSharedState.getLogsJson());
                j.put("vault", new JSONArray(BotSharedState.getSavedAccountsJson(MainActivity.this)));
                return j.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public String listMetaPackages() {
            JSONArray arr = new JSONArray();
            try {
                PackageManager pm = getPackageManager();
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    String lbl = pm.getApplicationLabel(ai).toString();
                    String p = ai.packageName.toLowerCase();
                    if (lbl.toLowerCase().contains("meta") || p.contains("stella") || p.contains("meta")) {
                        if (!ai.packageName.equals(getPackageName())) {
                            JSONObject o = new JSONObject();
                            o.put("pkg", ai.packageName);
                            o.put("label", lbl);
                            arr.put(o);
                        }
                    }
                }
            } catch (Exception ignored) {}
            return arr.toString();
        }

        @JavascriptInterface
        public void openAccessibilitySettings() {
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }

        @JavascriptInterface
        public void openOverlayPermission() {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }

        @JavascriptInterface
        public void startOneByOne(String pkg, int goal, boolean fullClear, boolean swapBaba) {
            if (pkg != null && !pkg.trim().isEmpty()) BotSharedState.targetMetaPackage = pkg.trim();
            BotSharedState.targetAccountsGoal = Math.max(1, goal);
            BotSharedState.fullClearStorageAndCache = fullClear;
            BotSharedState.swapToDownloaderBaba = swapBaba;

            if (AsadMetaAccessibilityService.instance == null) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "پہلے Accessibility Service آن کریں!", Toast.LENGTH_LONG).show());
                openAccessibilitySettings();
                return;
            }
            if (Settings.canDrawOverlays(MainActivity.this)) {
                startService(new Intent(MainActivity.this, FloatingOverlayService.class));
            }
            AsadMetaAccessibilityService.instance.startOneByOneLoop();
        }

        @JavascriptInterface
        public void stopBot() {
            BotSharedState.running = false;
            BotSharedState.paused = false;
            stopService(new Intent(MainActivity.this, FloatingOverlayService.class));
            BotSharedState.log("🛑 آٹو سسٹم روک دیا گیا۔");
        }

        @JavascriptInterface
        public void submitManualOtp(String code) {
            if (code != null && !code.trim().isEmpty()) {
                BotSharedState.manualOtpOverride = code.trim();
                BotSharedState.log("🔑 مینوئل OTP کوڈ بھیج دیا گیا: " + code.trim());
            }
        }

        @JavascriptInterface
        public void copyToClipboard(String text) {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("asad_v3", text));
        }

        @JavascriptInterface
        public String exportVaultToDownloads() {
            try {
                JSONArray arr = new JSONArray(BotSharedState.getSavedAccountsJson(MainActivity.this));
                StringBuilder csv = new StringBuilder("Saved_At,Final_Email,Capital_Password,Full_Name,DOB,First_Ruby_Mail\n");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    csv.append(o.optString("saved_at")).append(",")
                       .append(o.optString("final_email")).append(",")
                       .append(o.optString("password")).append(",")
                       .append(o.optString("full_name")).append(",")
                       .append(o.optString("dob")).append(",")
                       .append(o.optString("first_ruby_mail")).append("\n");
                }
                File out = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Asad_Meta_Android_Vault_V3.csv");
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(csv.toString().getBytes(StandardCharsets.UTF_8));
                }
                return out.getAbsolutePath();
            } catch (Exception e) {
                return "Error: " + e.getMessage();
            }
        }
    }
}
