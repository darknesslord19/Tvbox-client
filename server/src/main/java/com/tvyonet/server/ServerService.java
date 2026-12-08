package com.tvyonet.server;

import android.app.*;
import android.content.*;
import android.net.wifi.WifiManager;
import android.os.*;
import java.io.*;
import java.security.SecureRandom;

public class ServerService extends Service {
    static final int PORT = 8080;
    static volatile boolean running;
    private Hub hub;
    private PowerManager.WakeLock wake;
    private WifiManager.WifiLock wifi;

    static String secret(Context c, String name) {
        SharedPreferences p = c.getSharedPreferences("cfg", MODE_PRIVATE);
        String v = p.getString(name, null);
        if (v == null) {
            String chars = "abcdefghjkmnpqrstuvwxyz23456789";
            SecureRandom r = new SecureRandom();
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 12; i++) s.append(chars.charAt(r.nextInt(chars.length())));
            p.edit().putString(name, v = s.toString()).apply();
        }
        return v;
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        Notification.Builder n;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel("server", "TV Sunucu", NotificationManager.IMPORTANCE_LOW));
            n = new Notification.Builder(this, "server");
        } else n = new Notification.Builder(this);
        startForeground(1, n.setContentTitle("TV sunucusu calisiyor")
                .setSmallIcon(android.R.drawable.stat_sys_upload_done).build());
        if (hub == null) {
            try (InputStream in = getAssets().open("panel.html")) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                for (int k; (k = in.read(buf)) > 0; ) b.write(buf, 0, k);
                hub = new Hub(secret(this, "admin"), secret(this, "device"), b.toByteArray(),
                        new File(getFilesDir(), "apks"));
                hub.start(PORT);
                running = true;
                wake = getSystemService(PowerManager.class)
                        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tvyonet:server");
                wake.acquire();
                wifi = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE))
                        .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "tvyonet:server");
                wifi.acquire();
            } catch (IOException e) {
                running = false;
                stopSelf();
            }
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        if (hub != null) hub.stop();
        if (wake != null) wake.release();
        if (wifi != null) wifi.release();
    }
}
