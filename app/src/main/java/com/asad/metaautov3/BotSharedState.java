package com.asad.metaautov3;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BotSharedState {
    public static volatile boolean running = false;
    public static volatile boolean paused = false;
    public static volatile boolean skipRequested = false;

    // Configuration matching Asad_Meta_Auto_Creator_V3_NoReload
    public static volatile String targetMetaPackage = "com.facebook.stella";
    public static volatile boolean fullClearStorageAndCache = true;
    public static volatile boolean swapToDownloaderBaba = true;
    public static volatile String babaDomain = "downloaderbaba.com";
    public static volatile int targetAccountsGoal = 5;
    public static volatile int createdAccountsCount = 0;
    public static volatile int cardSkippedCount = 0;
    public static volatile int cooldownMinutes = 11;

    // Current One-by-One Round Live Info
    public static volatile int currentRound = 0;
    public static volatile String currentStage = "IDLE";
    public static volatile String currentStepText = "تیار ہے — Accessibility آن کریں اور START دبائیں۔";
    public static volatile String currentFirstEmail = "-";
    public static volatile String currentSecondBabaEmail = "-";
    public static volatile String currentPassword = "-";
    public static volatile String currentFullName = "-";
    public static volatile String currentDobDay = "14";
    public static volatile String currentDobMonth = "May";
    public static volatile String currentDobYear = "1995";
    public static volatile String manualOtpOverride = "";

    private static final List<String> logs = new ArrayList<>();

    public static synchronized void log(String msg) {
        String ts = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        String line = "[" + ts + "] " + msg;
        currentStepText = msg;
        logs.add(line);
        if (logs.size() > 140) {
            logs.remove(0);
        }
    }

    public static synchronized JSONArray getLogsJson() {
        JSONArray arr = new JSONArray();
        for (String s : logs) arr.put(s);
        return arr;
    }

    public static synchronized void saveCompletedAccount(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences("asad_meta_v3_vault", Context.MODE_PRIVATE);
            JSONArray arr = new JSONArray(sp.getString("saved_accounts", "[]"));
            JSONObject obj = new JSONObject();
            obj.put("saved_at", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
            obj.put("final_email", swapToDownloaderBaba ? currentSecondBabaEmail : currentFirstEmail);
            obj.put("password", currentPassword);
            obj.put("full_name", currentFullName);
            obj.put("dob", currentDobDay + " " + currentDobMonth + " " + currentDobYear);
            obj.put("first_ruby_mail", currentFirstEmail);
            obj.put("package_used", targetMetaPackage);
            arr.put(obj);
            sp.edit().putString("saved_accounts", arr.toString()).apply();
            createdAccountsCount++;
        } catch (Exception ignored) {}
    }

    public static synchronized String getSavedAccountsJson(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences("asad_meta_v3_vault", Context.MODE_PRIVATE);
        return sp.getString("saved_accounts", "[]");
    }
}
