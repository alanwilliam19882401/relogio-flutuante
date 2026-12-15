package com.alan.relogioflutuante;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
public class OverlayService extends Service {
    private WindowManager wm;
    private LinearLayout box;
    private TextView clock;
    private TextView queueView;
    private EditText input;
    private final List<Integer> queue = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int lastMinute = -1;
    private float alpha = 0.85f;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Calendar c = Calendar.getInstance();
            int h = c.get(Calendar.HOUR_OF_DAY);
            int m = c.get(Calendar.MINUTE);
            int s = c.get(Calendar.SECOND);
            clock.setText(String.format(Locale.US, "%02d:%02d:%02d", h, m, s));
            if (m != lastMinute) {
                lastMinute = m;
                int lastDigit = m % 10;
                boolean beep = false;
                List<Integer> remaining = new ArrayList<>();
                for (int target : queue) {
                    if (target % 10 == lastDigit) beep = true;
                    else remaining.add(target);
                }
                if (beep) {
                    queue.clear();
                    queue.addAll(remaining);
                    beep();
                    refreshQueue();
                }
            }
            handler.postDelayed(this, 200);
        }
    };
    private void beep() {
        ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
        tg.startTone(ToneGenerator.TONE_PROP_BEEP, 600);
        handler.postDelayed(tg::release, 800);
    }
    private void refreshQueue() {
        if (queue.isEmpty()) queueView.setText("Fila: vazia");
        else queueView.setText("Fila: " + queue.toString());
    }
    @Override public void onCreate() {
        super.onCreate();
        NotificationChannel ch = new NotificationChannel("relogio", "Relógio Flutuante", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        startForeground(1, new Notification.Builder(this, "relogio").setContentTitle("Relógio Flutuante ativo").setSmallIcon(android.R.drawable.ic_dialog_info).build());
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(16, 12, 16, 12);
        box.setBackgroundColor(Color.argb(200, 20, 20, 20));
        box.setAlpha(alpha);
        clock = new TextView(this);
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(22);
        clock.setGravity(Gravity.CENTER);
        box.addView(clock);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        input = new EditText(this);
        input.setHint("89");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);
        row.addView(input, new LinearLayout.LayoutParams(140, LinearLayout.LayoutParams.WRAP_CONTENT));
        Button submit = new Button(this);
        submit.setText("OK");
        submit.setOnClickListener(v -> submit());
        row.addView(submit);
        box.addView(row);
        queueView = new TextView(this);
        queueView.setTextColor(Color.YELLOW);
        queueView.setTextSize(13);
        box.addView(queueView);
        refreshQueue();
        SeekBar transparency = new SeekBar(this);
        transparency.setMax(80);
        transparency.setProgress(65);
        transparency.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) { alpha = 0.2f + (p / 100f); box.setAlpha(alpha); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(transparency);
        int width = getResources().getDisplayMetrics().widthPixels / 3;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(width, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 20; params.y = 120;
        clock.setOnTouchListener(new android.view.View.OnTouchListener() {
            int startX, startY; float touchX, touchY;
            public boolean onTouch(android.view.View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN: startX = params.x; startY = params.y; touchX = e.getRawX(); touchY = e.getRawY(); return true;
                    case MotionEvent.ACTION_MOVE: params.x = startX + (int) (e.getRawX() - touchX); params.y = startY + (int) (e.getRawY() - touchY); wm.updateViewLayout(box, params); return true;
                }
                return false;
            }
        });
        wm.addView(box, params);
        handler.post(tick);
    }
    private void submit() {
        String text = input.getText().toString().trim();
        if (text.length() < 2) return;
        int second = Calendar.getInstance().get(Calendar.SECOND);
        int lastDigit = second % 10;
        int d1 = Character.getNumericValue(text.charAt(0));
        int d2 = Character.getNumericValue(text.charAt(1));
        queue.add(d1 + lastDigit);
        queue.add(d2 + lastDigit);
        input.setText("");
        refreshQueue();
    }
    @Override public void onDestroy() { handler.removeCallbacks(tick); if (box != null) wm.removeView(box); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}
