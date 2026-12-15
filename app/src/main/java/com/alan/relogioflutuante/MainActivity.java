package com.alan.relogioflutuante;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);
        TextView title = new TextView(this);
        title.setText("Relógio Flutuante");
        title.setTextSize(24);
        root.addView(title);
        TextView info = new TextView(this);
        info.setText("1. Autorize sobrepor a outros aplicativos.\n2. Toque em Iniciar relógio.\n3. Arraste a janelinha para onde quiser.");
        root.addView(info);
        Button perm = new Button(this);
        perm.setText("Autorizar sobreposição");
        perm.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        root.addView(perm);
        Button start = new Button(this);
        start.setText("Iniciar relógio flutuante");
        start.setOnClickListener(v -> {
            if (Settings.canDrawOverlays(this)) {
                startForegroundService(new Intent(this, OverlayService.class));
                moveTaskToBack(true);
            } else {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            }
        });
        root.addView(start);
        Button stop = new Button(this);
        stop.setText("Parar relógio");
        stop.setOnClickListener(v -> stopService(new Intent(this, OverlayService.class)));
        root.addView(stop);
        setContentView(root);
    }
}
