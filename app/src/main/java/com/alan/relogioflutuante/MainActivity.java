package com.alan.relogioflutuante;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView clockView;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat clockFormat = new SimpleDateFormat("HH:mm:ss", Locale.US);
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            if (clockView != null) clockView.setText(clockFormat.format(new Date()));
            clockHandler.postDelayed(this, 200L);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);

        TextView title = new TextView(this);
        title.setText("Relógio Flutuante");
        title.setTextSize(26);
        root.addView(title);

        clockView = new TextView(this);
        clockView.setText(clockFormat.format(new Date()));
        clockView.setTextSize(32);
        root.addView(clockView);

        Button overlay = new Button(this);
        overlay.setText("Sobreposição");
        overlay.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        root.addView(overlay);

        Button exact = new Button(this);
        exact.setText("Alarmes exatos");
        exact.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 31) {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
            } else {
                
            }
        });
        root.addView(exact);

        Button battery = new Button(this);
        battery.setText("Bateria");
        battery.setOnClickListener(v -> {
            PowerManager pm = getSystemService(PowerManager.class);
            if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
                
            } else {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
            }
        });
        root.addView(battery);

        Button start = new Button(this);
        start.setText("Iniciar");
        start.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                return;
            }
            startForegroundService(new Intent(this, OverlayService.class));
            moveTaskToBack(true);
        });
        root.addView(start);

        Button stop = new Button(this);
        stop.setText("Parar");
        stop.setOnClickListener(v -> stopService(new Intent(this, OverlayService.class)));
        root.addView(stop);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        refreshStatus();
    }

    @Override protected void onResume() {
        super.onResume();
        clockHandler.removeCallbacks(clockTick);
        clockHandler.post(clockTick);
        refreshStatus();
    }

    @Override protected void onPause() {
        clockHandler.removeCallbacks(clockTick);
        super.onPause();
    }

    private void refreshStatus() {}

}
