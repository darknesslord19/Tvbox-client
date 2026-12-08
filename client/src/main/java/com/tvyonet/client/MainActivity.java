package com.tvyonet.client;

import android.app.Activity;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.EditText;
import com.tvyonet.ui.Config;
import com.tvyonet.ui.Ui;

public class MainActivity extends Activity {
    @Override protected void onResume() {
        super.onResume();
        draw();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { draw(); }

    private void draw() {
        SharedPreferences p = getSharedPreferences("cfg", MODE_PRIVATE);
        boolean connected = !p.getString("url", "").isEmpty();
        Ui ui = new Ui(this, "TV Yonetim Client");

        ui.section(connected ? "Baglanti: ayarli" : "Baglanti");
        EditText url = ui.field("Sunucu adresi", p.getString("url", Config.DEFAULT_URL));
        EditText key = ui.field("Cihaz anahtari", p.getString("key", Config.DEFAULT_DEVICE_KEY));
        EditText name = ui.field("Bu TV'nin adi (orn: Ev1-Salon)", p.getString("name", Build.MODEL));
        ui.button(connected ? "Yeniden kaydet" : "Kaydet ve baglan", () -> {
            String u = url.getText().toString().trim().replaceAll("/+$", "");
            if (!u.isEmpty() && !u.startsWith("http")) u = "https://" + u;
            p.edit().putString("url", u)
                    .putString("key", key.getText().toString().trim())
                    .putString("name", name.getText().toString().trim()).apply();
            if (Build.VERSION.SDK_INT >= 33)
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
            AgentService.start(this);
            ui.toast("Servis baslatildi");
        });

        ui.section("Izinler");
        if (Build.VERSION.SDK_INT >= 33)
            ui.permission("Bildirim",
                    getSystemService(NotificationManager.class).areNotificationsEnabled(),
                    () -> requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1));
        ui.permission("Kumanda (Erisilebilirlik)", RemoteService.instance != null,
                () -> open(ui, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        if (Build.VERSION.SDK_INT >= 26)
            ui.permission("APK kurma", getPackageManager().canRequestPackageInstalls(),
                    () -> open(ui, new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, self())));
        ui.permission("Diger uygulamalarin ustunde gosterme", Settings.canDrawOverlays(this),
                () -> open(ui, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, self())));
        ui.permission("Pil kisitlamasi kapali",
                getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()),
                () -> open(ui, new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, self())));

        ui.section("Sessiz kurulum / silme");
        boolean owner = getSystemService(DevicePolicyManager.class).isDeviceOwnerApp(getPackageName());
        ui.text(owner ? "Etkin" : "Uygulama icinden verilemez. Bir kez ADB ile:\n"
                + "adb shell dpm set-device-owner com.tvyonet.client/.AdminReceiver", 14, Color.LTGRAY);
    }

    private Uri self() { return Uri.parse("package:" + getPackageName()); }

    private void open(Ui ui, Intent i) {
        try { startActivity(i); }
        catch (Exception e) { ui.toast("Bu cihazda bu ayar ekrani yok"); }
    }
}
