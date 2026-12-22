package com.asad.metaautov3;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingOverlayService extends Service {
    private WindowManager wm;
    private LinearLayout rootBar;
    private TextView statusTv;
    private Button pauseBtn;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable uiTicker = new Runnable() {
        @Override
        public void run() {
            if (statusTv != null) {
                String tag = "⚡ R#" + BotSharedState.currentRound + " [" + BotSharedState.createdAccountsCount + "/" + BotSharedState.targetAccountsGoal + "] ";
                statusTv.setText(tag + BotSharedState.currentStepText);
                pauseBtn.setText(BotSharedState.paused ? "▶" : "⏸");
            }
            handler.postDelayed(this, 600);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundCompat();
        if (!Settings.canDrawOverlays(this)) return;

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        rootBar = new LinearLayout(this);
        rootBar.setOrientation(LinearLayout.HORIZONTAL);
        rootBar.setGravity(Gravity.CENTER_VERTICAL);
        rootBar.setPadding(22, 12, 22, 12);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#EE04080E"));
        bg.setCornerRadius(42f);
        bg.setStroke(3, Color.parseColor("#00FF99"));
        rootBar.setBackground(bg);

        statusTv = new TextView(this);
        statusTv.setTextColor(Color.parseColor("#00FF99"));
        statusTv.setTextSize(11.5f);
        statusTv.setMaxLines(2);
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tvLp.rightMargin = 14;
        rootBar.addView(statusTv, tvLp);

        pauseBtn = makeMiniBtn("⏸", "#3B2600", "#FFBE0B");
        pauseBtn.setOnClickListener(v -> {
            BotSharedState.paused = !BotSharedState.paused;
            BotSharedState.log(BotSharedState.paused ? "⏸ آٹو پاز کر دیا گیا۔" : "▶ آٹو دوبارہ شروع!");
        });
        rootBar.addView(pauseBtn);

        Button skipBtn = makeMiniBtn("⏭", "#082F49", "#38BDF8");
        skipBtn.setOnClickListener(v -> {
            BotSharedState.skipRequested = true;
            BotSharedState.log("⏭ موجودہ راؤنڈ سکپ — Meta AI کا کیشے صاف کر کے اگلا شروع ہو رہا ہے!");
        });
        rootBar.addView(skipBtn);

        Button stopBtn = makeMiniBtn("✖", "#4C0519", "#FDA4AF");
        stopBtn.setOnClickListener(v -> {
            BotSharedState.running = false;
            BotSharedState.paused = false;
            stopSelf();
        });
        rootBar.addView(stopBtn);

        final WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = 75;

        rootBar.setOnTouchListener(new View.OnTouchListener() {
            int initY;
            float touchY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    initY = params.y;
                    touchY = event.getRawY();
                } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    params.y = initY + (int) (event.getRawY() - touchY);
                    wm.updateViewLayout(rootBar, params);
                }
                return false;
            }
        });

        wm.addView(rootBar, params);
        handler.post(uiTicker);
    }

    private Button makeMiniBtn(String txt, String bgHex, String fgHex) {
        Button b = new Button(this);
        b.setText(txt);
        b.setTextSize(11f);
        b.setTextColor(Color.parseColor(fgHex));
        b.setAllCaps(false);
        b.setMinimumWidth(82);
        b.setMinimumHeight(68);
        b.setPadding(14, 4, 14, 4);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgHex));
        gd.setCornerRadius(24f);
        gd.setStroke(2, Color.parseColor(fgHex));
        b.setBackground(gd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = 8;
        b.setLayoutParams(lp);
        return b;
    }

    private void startForegroundCompat() {
        String cid = "asad_meta_v3_overlay";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(cid, "Asad Meta Auto V3", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
            Notification n = new Notification.Builder(this, cid)
                .setContentTitle("Asad Meta Auto Creator V3")
                .setContentText("One-by-One Clear Cache & Auto Creation Active")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .build();
            startForeground(301, n);
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(uiTicker);
        if (wm != null && rootBar != null) {
            try { wm.removeView(rootBar); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
