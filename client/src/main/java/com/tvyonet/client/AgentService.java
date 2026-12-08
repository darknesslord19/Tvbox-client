package com.tvyonet.client;

import android.app.*;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class AgentService extends Service {
    private static final java.util.List<String> results = new java.util.ArrayList<>();
    private volatile boolean running;
    private volatile boolean sendApps = true;
    private Thread worker;

    static void start(Context c) {
        Intent i = new Intent(c, AgentService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    static synchronized void report(String s) { results.add(s); }
    private static synchronized java.util.List<String> pending() { return new java.util.ArrayList<>(results); }
    private static synchronized void sent(int n) { results.subList(0, n).clear(); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        Notification.Builder n;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel("agent", "TV Yonetim", NotificationManager.IMPORTANCE_LOW));
            n = new Notification.Builder(this, "agent");
        } else n = new Notification.Builder(this);
        startForeground(1, n.setContentTitle("Bu cihaz uzaktan yonetiliyor")
                .setSmallIcon(android.R.drawable.stat_notify_sync).build());
        sendApps = true;
        if (!running) {
            running = true;
            worker = new Thread(this::loop);
            worker.start();
        }
        return START_STICKY;
    }

    @Override public void onDestroy() { running = false; worker.interrupt(); }

    private HttpURLConnection connect(String path) throws IOException {
        SharedPreferences p = getSharedPreferences("cfg", MODE_PRIVATE);
        HttpURLConnection c = (HttpURLConnection) new URL(p.getString("url", "") + path).openConnection();
        c.setRequestProperty("X-Device-Key", p.getString("key", ""));
        c.setConnectTimeout(10000);
        c.setReadTimeout(40000);
        return c;
    }

    private void loop() {
        while (running) {
            try {
                SharedPreferences p = getSharedPreferences("cfg", MODE_PRIVATE);
                JSONObject o = new JSONObject();
                o.put("id", Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID));
                o.put("name", p.getString("name", Build.MODEL));
                o.put("model", Build.MANUFACTURER + " " + Build.MODEL);
                o.put("sdk", Build.VERSION.SDK_INT);
                o.put("owner", getSystemService(DevicePolicyManager.class).isDeviceOwnerApp(getPackageName()));
                o.put("accessibility", RemoteService.instance != null);
                boolean withApps = sendApps;
                if (withApps) o.put("apps", apps());
                java.util.List<String> out = pending();
                o.put("results", new JSONArray(out));

                HttpURLConnection c = connect("/api/device/poll");
                c.setDoOutput(true);
                try (OutputStream os = c.getOutputStream()) {
                    os.write(o.toString().getBytes(StandardCharsets.UTF_8));
                }
                if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) { copy(in, buf); }
                if (withApps) sendApps = false;
                sent(out.size());

                JSONArray cmds = new JSONObject(buf.toString("UTF-8")).getJSONArray("commands");
                for (int i = 0; i < cmds.length(); i++) run(cmds.getJSONObject(i));
                // Sunucu artik beklemeden hemen cevap veriyor (PythonAnywhere tek worker
                // kullanir), bu yuzden bekleme burada, client tarafinda yapilir.
                Thread.sleep(15000);
            } catch (InterruptedException x) {
                return;
            } catch (Exception e) {
                try { Thread.sleep(5000); } catch (InterruptedException x) { return; }
            }
        }
    }

    static void refresh(Context c) { start(c); }

    private JSONArray apps() throws JSONException {
        PackageManager pm = getPackageManager();
        JSONArray a = new JSONArray();
        for (PackageInfo i : pm.getInstalledPackages(0)) {
            boolean system = (i.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (system && launcher(i.packageName) == null) continue;
            a.put(new JSONObject().put("pkg", i.packageName)
                    .put("label", i.applicationInfo.loadLabel(pm).toString())
                    .put("version", String.valueOf(i.versionName)));
        }
        return a;
    }

    private Intent launcher(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        return i != null ? i : pm.getLaunchIntentForPackage(pkg);
    }

    private PendingIntent status() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
        return PendingIntent.getBroadcast(this, (int) System.nanoTime(),
                new Intent(this, InstallReceiver.class), flags);
    }

    private void run(JSONObject cmd) {
        String type = cmd.optString("type"), arg = cmd.optString("arg");
        try {
            switch (type) {
                case "apps":
                    sendApps = true;
                    break;
                case "open": {
                    Intent i = launcher(arg);
                    if (i == null) throw new Exception("acilabilir ekrani yok");
                    Context c = RemoteService.instance != null ? RemoteService.instance : this;
                    c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    report("Acma istegi gonderildi: " + arg);
                    break;
                }
                case "uninstall":
                    getPackageManager().getPackageInstaller().uninstall(arg, status().getIntentSender());
                    report("Silme istegi: " + arg);
                    break;
                case "install":
                    install(arg);
                    break;
                case "key":
                    if (!RemoteService.press(this, arg)) report("Tus calismadi: " + arg + " (izni kontrol edin)");
                    break;
            }
        } catch (Exception e) {
            report("HATA " + type + " " + arg + ": " + e.getMessage());
        }
    }

    private void install(String file) throws Exception {
        report("Indiriliyor: " + file);
        PackageInstaller pi = getPackageManager().getPackageInstaller();
        HttpURLConnection c = connect("/apk/" + Uri.encode(file));
        if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
        int id = pi.createSession(new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL));
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = c.getInputStream(); OutputStream out = s.openWrite("base.apk", 0, -1)) {
                copy(in, out);
                s.fsync(out);
            }
            s.commit(status().getIntentSender());
        } catch (Exception e) {
            try { pi.abandonSession(id); } catch (Exception ignored) { }
            throw e;
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] b = new byte[65536];
        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
    }
}
