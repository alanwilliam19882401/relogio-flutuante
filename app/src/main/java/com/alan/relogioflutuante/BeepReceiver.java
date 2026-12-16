package com.alan.relogioflutuante;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.PowerManager;

public class BeepReceiver extends BroadcastReceiver {
    public static final String EXTRA_ID = "beep_id";

    @Override public void onReceive(Context context, Intent intent) {
        long id = intent.getLongExtra(EXTRA_ID, -1L);
        if (!claim(context, id)) return;

        PendingResult pending = goAsync();
        new Thread(() -> {
            PowerManager.WakeLock wakeLock = null;
            ToneGenerator tone = null;
            try {
                PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RelogioFlutuante:Bip");
                    wakeLock.acquire(4000L);
                }
                tone = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 450);
                Thread.sleep(650L);
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 450);
                Thread.sleep(650L);
            } catch (Exception ignored) {
            } finally {
                if (tone != null) tone.release();
                if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
                pending.finish();
            }
        }).start();
    }

    static boolean claim(Context context, long id) {
        if (id < 0) return true;
        SharedPreferences prefs = context.getSharedPreferences("relogio_flutuante", Context.MODE_PRIVATE);
        String key = "beeped_" + id;
        synchronized (BeepReceiver.class) {
            if (prefs.getBoolean(key, false)) return false;
            prefs.edit().putBoolean(key, true).apply();
            return true;
        }
    }

    static void beepNow(Context context, long id) {
        Intent intent = new Intent(context, BeepReceiver.class);
        intent.putExtra(EXTRA_ID, id);
        new BeepReceiver().onReceive(context, intent);
    }
}
