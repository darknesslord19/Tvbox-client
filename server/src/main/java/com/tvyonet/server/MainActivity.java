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

        ui.section("TV'ye kopyalanacak bilgiler");
        ui.text("Her birinin yanindaki KOPYALA'ya bas, TV'deki TV-Client uygulamasinda ayni isimli kutuya yapistir.",
                13, Color.rgb(150, 158, 175));
        java.util.List<String> addrs = addresses();
        if (addrs.isEmpty()) {
            ui.text("Ag baglantisi yok", 14, Color.rgb(235, 95, 95));
        } else {
            for (int i = 0; i < addrs.size(); i++) {
                boolean tailscale = addrs.get(i).contains("://100.");
                ui.copyable(tailscale ? "Sunucu adresi (Tailscale - bunu kullan)"
                        : "Sunucu adresi (yerel ag)", addrs.get(i));
            }
        }
        ui.copyable("Cihaz anahtari", ServerService.secret(this, "device"));
        ui.copyable("Panel sifresi (bu telefonda kalir, TV'ye yazilmaz)", ServerService.secret(this, "admin"));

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

    private java.util.List<String> addresses() {
        java.util.List<String> out = new java.util.ArrayList<>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && !a.isLoopbackAddress())
                        out.add("http://" + a.getHostAddress() + ":" + ServerService.PORT);
        } catch (SocketException ignored) { }
        // Tailscale adresi (100.64.0.0/10) varsa en basta gostersin.
        out.sort((x, y) -> Boolean.compare(!x.contains("://100."), !y.contains("://100.")));
        return out;
    }
}
