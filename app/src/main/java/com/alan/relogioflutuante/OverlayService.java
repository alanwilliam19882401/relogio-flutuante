package com.alan.relogioflutuante;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public class OverlayService extends Service {
    private static class Entry {
        long id;
        int result;
        long targetMinuteMillis;
        long beepMillis;
    }

    private WindowManager wm;
    private LinearLayout box;
    private TextView clockView;
    private TextView queueView;
    private final SimpleDateFormat clockFormat = new SimpleDateFormat("HH:mm:ss", Locale.US);
    private EditText input;
    private final List<Entry> queue = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wakeLock;
    private float alpha = 0.92f;
    private boolean destroyed = false;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (destroyed) return;
            long now = System.currentTimeMillis();
            if (clockView != null) clockView.setText(clockFormat.format(new Date(now)));
            boolean changed = false;
            Iterator<Entry> it = queue.iterator();
            while (it.hasNext()) {
                Entry e = it.next();
                if (now >= e.beepMillis) {
                    // Reserva pelo alarme exato; este é o reforço caso o Android atrase o alarme.
                    BeepReceiver.beepNow(OverlayService.this, e.id);
                }
                if (now >= e.beepMillis + 1500L) {
                    it.remove();
                    changed = true;
                }
            }
            if (changed) {
                saveQueue();
                refreshQueue();
                updateWakeLock();
            }
            handler.postDelayed(this, 200L);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, notification);
        }

        restoreQueue();
        for (Entry e : queue) scheduleAlarm(e);
        buildOverlay();
        refreshQueue();
        updateWakeLock();
        handler.post(tick);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    private void createNotificationChannel() {
        NotificationChannel ch = new NotificationChannel("relogio", "Relógio Flutuante", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "relogio")
                .setContentTitle("Relógio Flutuante ativo")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentIntent(pending)
                .setOngoing(true)
                .build();
    }

    private void buildOverlay() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(18, 14, 18, 14);
        box.setBackgroundColor(Color.argb(225, 18, 18, 18));
        box.setAlpha(alpha);

        clockView = new TextView(this);
        clockView.setText(clockFormat.format(new Date()));
        clockView.setTextColor(Color.WHITE);
        clockView.setTextSize(24);
        clockView.setGravity(Gravity.CENTER);
        box.addView(clockView);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        input = new EditText(this);
        input.setHint("89");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);
        input.setTextSize(20);
        input.setGravity(Gravity.CENTER);
        row.addView(input, new LinearLayout.LayoutParams(150, LinearLayout.LayoutParams.WRAP_CONTENT));

        Button submit = new Button(this);
        submit.setText("OK");
        submit.setOnClickListener(v -> submit());
        row.addView(submit);
        box.addView(row);

        queueView = new TextView(this);
        queueView.setTextColor(Color.YELLOW);
        queueView.setTextSize(18);
        queueView.setMinHeight(42);
        queueView.setGravity(Gravity.CENTER);
        box.addView(queueView);

        int width = Math.max(260, getResources().getDisplayMetrics().widthPixels / 3);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                width, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL |
                        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 20;
        params.y = 120;
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;

        View.OnTouchListener drag = new View.OnTouchListener() {
            int startX, startY;
            float touchX, touchY;
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = params.x;
                        startY = params.y;
                        touchX = e.getRawX();
                        touchY = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.x = startX + (int) (e.getRawX() - touchX);
                        params.y = startY + (int) (e.getRawY() - touchY);
                        wm.updateViewLayout(box, params);
                        return true;
                }
                return false;
            }
        };
        clockView.setOnTouchListener(drag);
        queueView.setOnTouchListener(drag);

        wm.addView(box, params);
    }

    private void submit() {
        String text = input.getText().toString().trim();
        if (text.length() < 2) return;
        int d1 = Character.getNumericValue(text.charAt(0));
        int d2 = Character.getNumericValue(text.charAt(1));
        if (d1 < 0 || d1 > 9 || d2 < 0 || d2 > 9) return;

        long now = System.currentTimeMillis();
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        int lastDigit = c.get(Calendar.SECOND) % 10;

        addEntry(d1 + lastDigit, now);
        addEntry(d2 + lastDigit, now);
        input.setText("");
        saveQueue();
        refreshQueue();
        updateWakeLock();
    }

    private void addEntry(int result, long now) {
        Entry e = new Entry();
        e.id = nextId();
        e.result = result;
        e.beepMillis = nextBeepMillis(result, now);
        e.targetMinuteMillis = e.beepMillis;
        queue.add(e);
        scheduleAlarm(e);
    }

    // Bip no próximo minuto terminado no último dígito do resultado,
    // independente da hora e da dezena do minuto, exatamente no mesmo
    // segundo em que Alan apertou OK.
    // Ex.: inseriu no segundo 23 os dígitos 45: 4 + 3 = 7 e 5 + 3 = 8;
    // bipa nos próximos minutos terminados em 7 e 8, sempre no segundo 23.
    // Ex.: minuto 35, segundo 42, resultado 7 -> bip no minuto 37, segundo 42.
    // Ex.: minuto 35, resultado 4 -> próximo minuto 44, no mesmo segundo da inserção.
    // Ex.: minuto 35, resultado 6 -> próximo minuto 36, no mesmo segundo da inserção.
    // Ex.: minuto 36, resultado 3 -> próximo minuto 43, no mesmo segundo da inserção.
    static long nextBeepMillis(int result, long now) {
        int wantedDigit = Math.abs(result) % 10;
        Calendar insertion = Calendar.getInstance();
        insertion.setTimeInMillis(now);
        int insertionSecond = insertion.get(Calendar.SECOND);

        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.SECOND, insertionSecond);
        c.set(Calendar.MILLISECOND, 0);
        for (int i = 0; i < 30; i++) {
            long candidate = c.getTimeInMillis();
            if (candidate > now && c.get(Calendar.MINUTE) % 10 == wantedDigit) {
                return candidate;
            }
            c.add(Calendar.MINUTE, 1);
        }
        return c.getTimeInMillis();
    }

    private void scheduleAlarm(Entry e) {
        AlarmManager am = getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pending = alarmPendingIntent(e);
        long when = Math.max(e.beepMillis, System.currentTimeMillis() + 100L);
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
            }
        } catch (SecurityException ignored) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
        }
    }

    private PendingIntent alarmPendingIntent(Entry e) {
        Intent intent = new Intent(this, BeepReceiver.class);
        intent.putExtra(BeepReceiver.EXTRA_ID, e.id);
        int requestCode = (int) (e.id & 0x7fffffff);
        return PendingIntent.getBroadcast(this, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void cancelAlarm(Entry e) {
        AlarmManager am = getSystemService(AlarmManager.class);
        if (am != null) am.cancel(alarmPendingIntent(e));
    }

    private long nextId() {
        SharedPreferences prefs = getSharedPreferences("relogio_flutuante", MODE_PRIVATE);
        long id = prefs.getLong("next_id", 1L);
        prefs.edit().putLong("next_id", id + 1L).apply();
        return id;
    }

    private void saveQueue() {
        StringBuilder sb = new StringBuilder();
        for (Entry e : queue) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.id).append(',').append(e.result).append(',')
                    .append(e.targetMinuteMillis).append(',').append(e.beepMillis);
        }
        getSharedPreferences("relogio_flutuante", MODE_PRIVATE)
                .edit().putString("queue", sb.toString()).apply();
    }

    private void restoreQueue() {
        queue.clear();
        String raw = getSharedPreferences("relogio_flutuante", MODE_PRIVATE).getString("queue", "");
        if (raw == null || raw.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (String part : raw.split(";")) {
            try {
                String[] f = part.split(",");
                Entry e = new Entry();
                e.id = Long.parseLong(f[0]);
                e.result = Integer.parseInt(f[1]);
                e.targetMinuteMillis = Long.parseLong(f[2]);
                e.beepMillis = Long.parseLong(f[3]);
                if (e.targetMinuteMillis > now) queue.add(e);
            } catch (Exception ignored) {
            }
        }
    }

    private void refreshQueue() {
        if (queueView == null) return;
        if (queue.isEmpty()) {
            queueView.setText("");
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss", Locale.US);
        StringBuilder sb = new StringBuilder();
        for (Entry e : queue) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(fmt.format(new Date(e.beepMillis)));
        }
        queueView.setText(sb.toString());
    }

    private void updateWakeLock() {
        PowerManager pm = getSystemService(PowerManager.class);
        if (pm == null) return;
        if (!queue.isEmpty()) {
            if (wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RelogioFlutuante:Fila");
                wakeLock.setReferenceCounted(false);
            }
            if (!wakeLock.isHeld()) wakeLock.acquire(15L * 60L * 1000L);
        } else if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
    }

    @Override public void onDestroy() {
        destroyed = true;
        handler.removeCallbacks(tick);
        for (Entry e : queue) cancelAlarm(e);
        queue.clear();
        saveQueue();
        updateWakeLock();
        if (box != null && wm != null) {
            try { wm.removeView(box); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
