package com.tvyonet.server;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import com.tvyonet.ui.Ui;
import java.net.*;
import java.util.Collections;

public class MainActivity extends Activity {
    @Override protected void onResume() {
        super.onResume();
        draw();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { draw(); }

    private void draw() {
        Ui ui = new Ui(this, "TV Yonetim Sunucu");
        ui.section("Durum");
        ui.permission(ServerService.running ? "Calisiyor" : "Kapali", ServerService.running, () -> { });
        ui.button(ServerService.running ? "Sunucuyu durdur" : "Sunucuyu baslat", true, () -> {
            Intent i = new Intent(this, ServerService.class);
            if (ServerService.running) stopService(i);
            else if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
            else startService(i);
            new Handler(Looper.getMainLooper()).postDelayed(this::draw, 700);
        });
        ui.button("Yonetim panelini ac", () -> {
            if (ServerService.running) startActivity(new Intent(this, PanelActivity.class));
            else ui.toast("Once sunucuyu baslatin");
        });

        ui.section("Client'a girilecek bilgiler");
        ui.text("Adres:\n" + addresses(), 15, Color.rgb(235, 238, 245)).setTextIsSelectable(true);
        ui.text("Cihaz anahtari: " + ServerService.secret(this, "device"), 15, Color.rgb(235, 238, 245))
                .setTextIsSelectable(true);
        ui.text("Panel sifresi: " + ServerService.secret(this, "admin"), 15, Color.rgb(235, 238, 245))
                .setTextIsSelectable(true);

        ui.section("Izinler");
        if (Build.VERSION.SDK_INT >= 33)
            ui.permission("Bildirim",
                    getSystemService(NotificationManager.class).areNotificationsEnabled(),
                    () -> requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1));
        ui.permission("Pil kisitlamasi kapali",
                getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()),
                () -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception e) { ui.toast("Bu cihazda bu ayar ekrani yok"); }
                });
        ui.text("Yalnizca yerel ag veya VPN uzerinden kullanin.", 13, Color.GRAY);
    }

    private String addresses() {
        StringBuilder s = new StringBuilder();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && !a.isLoopbackAddress())
                        s.append("http://").append(a.getHostAddress()).append(':')
                                .append(ServerService.PORT).append('\n');
        } catch (SocketException ignored) { }
        return s.length() == 0 ? "Ag baglantisi yok" : s.toString().trim();
    }
}
