package com.asad.metaautov3;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.List;

public class AsadMetaAccessibilityService extends AccessibilityService {

    public static volatile AsadMetaAccessibilityService instance;
    private Thread workerThread;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        BotSharedState.log("✅ Android Accessibility انجن کنیکٹ ہو گیا!");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        return super.onUnbind(intent);
    }

    public synchronized void startOneByOneLoop() {
        if (workerThread != null && workerThread.isAlive()) return;
        BotSharedState.running = true;
        BotSharedState.paused = false;

        workerThread = new Thread(() -> {
            while (BotSharedState.running && BotSharedState.createdAccountsCount < BotSharedState.targetAccountsGoal) {
                BotSharedState.skipRequested = false;
                BotSharedState.currentRound++;
                runSingleAccountAtoZ();
                sleepSafe(1200);
            }
            BotSharedState.running = false;
            BotSharedState.log("🏁 One-by-One ہدف مکمل! بننے والے اکاؤنٹس: " + BotSharedState.createdAccountsCount);
        });
        workerThread.start();
    }

    private void runSingleAccountAtoZ() {
        String pkg = BotSharedState.targetMetaPackage;

        BotSharedState.currentStage = "CLEAR_CACHE";
        BotSharedState.log("Step 1/9: Meta AI (" + pkg + ") کا Clear Cache کیا جا رہا ہے...");

        if (!tryRootClearIfAvailable(pkg)) {
            clearAppCacheViaSettingsUI(pkg);
        }
        if (!checkActive()) return;

        MailEnginesAndroid.MailSession mail1 = MailEnginesAndroid.acquireFirstEmail();
        MailEnginesAndroid.prepareNextRoundIdentity(mail1);
        BotSharedState.log("Step 2/9: تیار — میل: " + mail1.email + " | پاس ورڈ: " + BotSharedState.currentPassword);

        if (!launchTargetMetaApp(pkg)) {
            BotSharedState.log("❌ Meta AI ایپ فون میں انسٹال نہیں ملی! پیکیج چیک کریں: " + pkg);
            BotSharedState.running = false;
            return;
        }
        sleepSafe(2600);

        boolean reachedEmail = false;
        for (int i = 0; i < 38 && checkActive(); i++) {
            AccessibilityNodeInfo emailField = findEditableFieldExcludingChat();
            if (emailField != null && screenHasAny("email", "mobile number", "continue")) {
                reachedEmail = true;
                break;
            }
            if (clickFirstMatchingText("Use mobile number or email address", "Use mobile number or email",
                    "Continue with email", "Use another account", "Create new account", "Log in", "Sign in")) {
                sleepSafe(1100);
                continue;
            }
            sleepSafe(500);
        }
        if (!reachedEmail || !checkActive()) return;

        BotSharedState.log("Step 3/9: پہلی میل (" + mail1.email + ") لگائی جا رہی ہے...");
        AccessibilityNodeInfo eBox = findEditableFieldExcludingChat();
        if (eBox != null) {
            fillNodeText(eBox, mail1.email);
            sleepSafe(450);
            clickFirstMatchingText("Continue", "Next");
            sleepSafe(1600);
        }

        boolean dobDone = false;
        int deniedCount = 0;
        for (int step = 0; step < 42 && checkActive(); step++) {
            sleepSafe(650);
            if (screenHasAny("confirm your account", "we sent a code", "enter the code", "6-digit")) {
                break;
            }
            if (screenHasAny("access denied", "not allowed to access")) {
                deniedCount++;
                if (deniedCount <= 4) {
                    BotSharedState.log("⏳ Access Denied — OK دبا کر 3 سیکنڈ بعد دوبارہ Confirm (" + deniedCount + "/4)...");
                    clickFirstMatchingText("OK", "Dismiss");
                    sleepSafe(3100);
                    clickFirstMatchingText("Confirm", "Continue");
                    continue;
                } else {
                    BotSharedState.log("♻️ 4 بار Access Denied — دوبارہ Clear Cache کر کے نیا راؤنڈ شروع!");
                    return;
                }
            }

            clickFirstMatchingText("No thanks", "Never", "Not now");

            if (screenHasAny("get started on meta ai", "date of birth", "birthday") && !dobDone) {
                BotSharedState.log("Step 4/9: DOB (" + BotSharedState.currentDobDay + " " + BotSharedState.currentDobMonth + " " + BotSharedState.currentDobYear + ") اور پاس ورڈ لگ رہا ہے...");
                selectDobDropdowns();
                dobDone = true;
            }

            AccessibilityNodeInfo pwNode = findPasswordNode();
            if (pwNode != null) {
                fillNodeText(pwNode, BotSharedState.currentPassword);
                sleepSafe(350);
            }

            if (screenHasAny("edit your meta ai details")) {
                BotSharedState.log("Step 5/9: نام (" + BotSharedState.currentFullName + ") کنفرم کیا جا رہا ہے...");
                AccessibilityNodeInfo nameNode = findEditableByHint("name");
                if (nameNode != null) fillNodeText(nameNode, BotSharedState.currentFullName);
                clickFirstMatchingText("Confirm", "Continue");
                sleepSafe(1600);
                continue;
            }

            clickFirstMatchingText("Continue", "Confirm", "Next");
        }
        if (!checkActive()) return;

        BotSharedState.log("Step 6/9: Ruby Mail (" + mail1.email + ") سے 6 ہندسوں کا OTP نکالا جا رہا ہے...");
        String otp1 = MailEnginesAndroid.pollFirstEmailOtp(mail1, 85);
        if (otp1.isEmpty() || !checkActive()) {
            BotSharedState.log("⚠️ OTP ٹائم آؤٹ — Clear Cache کر کے اگلا راؤنڈ شروع ہو رہا ہے!");
            return;
        }
        BotSharedState.log("Step 6/9: OTP (" + otp1 + ") مل گیا — پیسٹ ہو رہا ہے!");
        AccessibilityNodeInfo otpBox = findEditableFieldExcludingChat();
        if (otpBox != null) {
            fillNodeText(otpBox, otp1);
            sleepSafe(450);
            clickFirstMatchingText("Continue", "Confirm", "Next");
            sleepSafe(2200);
        }

        boolean chatReady = false;
        long lastSelfieStageMs = 0;

        for (int w = 0; w < 190 && checkActive(); w++) {
            sleepSafe(850);
            if (screenHasAny("confirm that it's you with a card", "add a credit or debit card", "add card")) {
                BotSharedState.cardSkippedCount++;
                BotSharedState.log("💳 Add Card مانگا گیا — یہ راؤنڈ چھوڑ کر Meta AI کا Clear Cache کیا جا رہا ہے!");
                return;
            }
            if (screenHasAny("where should we start", "what can i do for you", "ask meta ai", "no conversations yet")) {
                chatReady = true;
                break;
            }

            clickFirstMatchingText("No thanks", "Not now");

            if (screenHasAny("confirm that you're human to use your account")) {
                clickFirstMatchingText("Continue");
                continue;
            }

            if (screenHasAny("i'm not a robot")) {
                clickFirstMatchingText("I'm not a robot");
                sleepSafe(2200);
                clickFirstMatchingText("Continue");
                continue;
            }

            if (screenHasAny("can't read this text", "hear this code")) {
                BotSharedState.log("⌨️ Captcha سامنے ہے — کوڈ لکھ کر Continue کرتے ہی سیلفی خود اپلوڈ ہو گی!");
                continue;
            }

            if (screenHasAny("upload a verification selfie", "upload image")) {
                if (System.currentTimeMillis() - lastSelfieStageMs > 7000) {
                    SelfieRotator.stageFreshSelfieAsNewestPhoto(this);
                    lastSelfieStageMs = System.currentTimeMillis();
                    if (clickFirstMatchingText("Upload image", "Upload", "Choose photo")) {
                        sleepSafe(2200);
                        pickFirstRecentPhotoFromAndroidPicker();
                        sleepSafe(2000);
                        clickFirstMatchingText("Continue", "Submit", "Next");
                        sleepSafe(4000);
                    }
                }
            }
        }

        if (!chatReady || !checkActive()) return;

        if (BotSharedState.swapToDownloaderBaba) {
            String babaMail = BotSharedState.currentSecondBabaEmail;
            BotSharedState.log("Step 8/9: Accounts Center کھول کر " + babaMail + " لگائی جا رہی ہے...");
            openUrlInSameOrBrowser("https://accountscenter.meta.com/personal_info/contact_points/");
            sleepSafe(3200);

            clickFirstMatchingText("Add new contact info", "Add contact info", "Add email");
            sleepSafe(1100);
            clickFirstMatchingText("Add email address", "Add email");
            sleepSafe(1100);

            AccessibilityNodeInfo bInp = findEditableFieldExcludingChat();
            if (bInp != null) {
                fillNodeText(bInp, babaMail);
                sleepSafe(400);
                clickFirstCheckableAccountBox();
                sleepSafe(350);
                clickFirstMatchingText("Next", "Continue");
                sleepSafe(1800);
            }

            String otp2 = MailEnginesAndroid.pollDownloaderBabaOtp(babaMail, 80);
            if (!otp2.isEmpty() && checkActive()) {
                AccessibilityNodeInfo c2 = findEditableFieldExcludingChat();
                if (c2 != null) {
                    fillNodeText(c2, otp2);
                    sleepSafe(400);
                    clickFirstMatchingText("Next", "Continue", "Confirm");
                    sleepSafe(2600);
                }

                BotSharedState.log("Step 9/9: پہلی میل (" + mail1.email + ") ڈیلیٹ کر کے والٹ میں سیو ہو رہا ہے...");
                openUrlInSameOrBrowser("https://accountscenter.meta.com/personal_info/contact_points/");
                sleepSafe(2500);
                if (clickFirstMatchingText(mail1.email)) {
                    sleepSafe(1100);
                    clickFirstMatchingText("Delete email address", "Delete email", "Delete");
                    sleepSafe(900);
                    clickFirstMatchingText("Delete", "Confirm");
                    sleepSafe(1500);
                    AccessibilityNodeInfo pwRe = findPasswordNode();
                    if (pwRe != null) {
                        fillNodeText(pwRe, BotSharedState.currentPassword);
                        sleepSafe(350);
                        clickFirstMatchingText("Continue", "Confirm", "Submit");
                        sleepSafe(2500);
                    }
                }
                MailEnginesAndroid.markFirstMailDeletedAndStartCooldown(mail1);
            } else {
                BotSharedState.log("⚠️ DownloaderBaba OTP ٹائم آؤٹ — نا مکمل اکاؤنٹ سیو نہیں کیا گیا۔");
                return;
            }
        }

        BotSharedState.saveCompletedAccount(this);
        BotSharedState.log("✅ اکاؤنٹ #" + BotSharedState.createdAccountsCount + " مکمل اور والٹ میں سیو ہو گیا!");
    }

    private boolean tryRootClearIfAvailable(String pkg) {
        try {
            String cmd = BotSharedState.fullClearStorageAndCache
                ? ("pm clear " + pkg)
                : ("rm -rf /data/data/" + pkg + "/cache/* /data/data/" + pkg + "/code_cache/*");
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            int code = p.waitFor();
            if (code == 0) {
                BotSharedState.log("⚡ Root کے ذریعے Meta AI کا Cache/Data صاف ہو گیا!");
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void clearAppCacheViaSettingsUI(String pkg) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            sleepSafe(1600);

            if (clickFirstMatchingText("Force stop", "Force Stop")) {
                sleepSafe(700);
                clickFirstMatchingText("OK", "Force stop", "Confirm");
                sleepSafe(700);
            }

            if (clickFirstMatchingText("Storage & cache", "Storage usage", "Storage")) {
                sleepSafe(1200);
            }

            if (clickFirstMatchingText("Clear cache", "Clear Cache")) {
                BotSharedState.log("🧹 Meta AI کا Cache کلین ہو گیا!");
                sleepSafe(800);
            }

            if (BotSharedState.fullClearStorageAndCache) {
                if (clickFirstMatchingText("Clear storage", "Clear data", "Clear Data", "Manage space")) {
                    sleepSafe(800);
                    clickFirstMatchingText("Delete", "OK", "Clear", "Clear all data");
                    sleepSafe(1100);
                    BotSharedState.log("🧼 Meta AI کا پرانا سیشن ڈیٹا بھی صاف — فریش ایپ تیار!");
                }
            }

            performGlobalAction(GLOBAL_ACTION_BACK);
            sleepSafe(450);
            performGlobalAction(GLOBAL_ACTION_BACK);
            sleepSafe(450);
        } catch (Exception e) {
            BotSharedState.log("⚠️ Settings Clear Cache نوٹ: " + e.getMessage());
        }
    }

    private boolean launchTargetMetaApp(String pkg) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch == null) return false;
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(launch);
        return true;
    }

    private void openUrlInSameOrBrowser(String url) {
        Intent bi = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        bi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(bi);
    }

    private void pickFirstRecentPhotoFromAndroidPicker() {
        if (!clickFirstMatchingText("asad_staged_")) {
            int w = getResources().getDisplayMetrics().widthPixels;
            int h = getResources().getDisplayMetrics().heightPixels;
            dispatchTapGesture(w / 4f, h * 0.36f);
            sleepSafe(700);
        }
        clickFirstMatchingText("Done", "Select", "Add", "Open", "Allow");
    }

    private void selectDobDropdowns() {
        String[][] pairs = {
            {"Day", BotSharedState.currentDobDay},
            {"Month", BotSharedState.currentDobMonth},
            {"Year", BotSharedState.currentDobYear}
        };
        for (String[] kv : pairs) {
            if (clickFirstMatchingText(kv[0])) {
                sleepSafe(650);
                for (int s = 0; s < 5; s++) {
                    if (clickFirstMatchingText(kv[1])) break;
                    scrollListDown();
                    sleepSafe(350);
                }
                sleepSafe(350);
            }
        }
    }

    private boolean checkActive() {
        while (BotSharedState.paused && BotSharedState.running && !BotSharedState.skipRequested) {
            sleepSafe(350);
        }
        return BotSharedState.running && !BotSharedState.skipRequested;
    }

    private void sleepSafe(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }

    private List<AccessibilityNodeInfo> allNodes() {
        List<AccessibilityNodeInfo> list = new ArrayList<>();
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null) collectNodes(root, list);
        return list;
    }

    private void collectNodes(AccessibilityNodeInfo node, List<AccessibilityNodeInfo> out) {
        if (node == null) return;
        out.add(node);
        for (int i = 0; i < node.getChildCount(); i++) {
            collectNodes(node.getChild(i), out);
        }
    }

    private boolean screenHasAny(String... phrases) {
        for (AccessibilityNodeInfo n : allNodes()) {
            String t = ((n.getText() != null ? n.getText().toString() : "") + " " +
                        (n.getContentDescription() != null ? n.getContentDescription().toString() : "")).toLowerCase();
            for (String p : phrases) {
                if (t.contains(p.toLowerCase())) return true;
            }
        }
        return false;
    }

    private boolean clickFirstMatchingText(String... labels) {
        List<AccessibilityNodeInfo> nodes = allNodes();
        for (String lbl : labels) {
            String target = lbl.toLowerCase();
            for (AccessibilityNodeInfo n : nodes) {
                String txt = n.getText() != null ? n.getText().toString().trim().toLowerCase() : "";
                String desc = n.getContentDescription() != null ? n.getContentDescription().toString().trim().toLowerCase() : "";
                if (txt.equals(target) || desc.equals(target) || txt.contains(target) || desc.contains(target)) {
                    if (performClickUpTree(n)) return true;
                }
            }
        }
        return false;
    }

    private boolean performClickUpTree(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo curr = node;
        for (int depth = 0; depth < 5 && curr != null; depth++) {
            if (curr.isClickable() && curr.isEnabled()) {
                return curr.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            }
            curr = curr.getParent();
        }
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        if (r.width() > 0 && r.height() > 0) {
            dispatchTapGesture(r.exactCenterX(), r.exactCenterY());
            return true;
        }
        return false;
    }

    private AccessibilityNodeInfo findEditableFieldExcludingChat() {
        for (AccessibilityNodeInfo n : allNodes()) {
            if (n.isEditable() || "android.widget.EditText".contentEquals(n.getClassName() != null ? n.getClassName() : "")) {
                if (!n.isPassword()) {
                    String hint = n.getText() != null ? n.getText().toString().toLowerCase() : "";
                    if (!hint.contains("ask meta")) return n;
                }
            }
        }
        return null;
    }

    private AccessibilityNodeInfo findPasswordNode() {
        for (AccessibilityNodeInfo n : allNodes()) {
            if (n.isPassword()) return n;
        }
        return null;
    }

    private AccessibilityNodeInfo findEditableByHint(String kw) {
        for (AccessibilityNodeInfo n : allNodes()) {
            if (n.isEditable()) {
                String t = (n.getText() != null ? n.getText().toString() : "").toLowerCase();
                if (t.contains(kw.toLowerCase())) return n;
            }
        }
        return findEditableFieldExcludingChat();
    }

    private void clickFirstCheckableAccountBox() {
        for (AccessibilityNodeInfo n : allNodes()) {
            if (n.isCheckable() && !n.isChecked()) {
                performClickUpTree(n);
                return;
            }
        }
    }

    private void fillNodeText(AccessibilityNodeInfo node, String value) {
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        performClickUpTree(node);
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value);
        if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("asad_fill", value));
                node.performAction(AccessibilityNodeInfo.ACTION_PASTE);
            }
        }
    }

    private void scrollListDown() {
        for (AccessibilityNodeInfo n : allNodes()) {
            if (n.isScrollable()) {
                n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
                return;
            }
        }
    }

    private void dispatchTapGesture(float x, float y) {
        Path p = new Path();
        p.moveTo(Math.max(1f, x), Math.max(1f, y));
        GestureDescription.StrokeDescription sd = new GestureDescription.StrokeDescription(p, 0, 75);
        dispatchGesture(new GestureDescription.Builder().addStroke(sd).build(), null, null);
    }
}
