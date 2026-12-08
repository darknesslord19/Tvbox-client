package com.tvyonet.client;

import android.content.*;
import android.content.pm.PackageInstaller;

public class InstallReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, -999);
        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
            Context from = RemoteService.instance != null ? RemoteService.instance : c;
            from.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            AgentService.report("TV ekraninda onay bekleniyor");
            return;
        }
        AgentService.report(st == PackageInstaller.STATUS_SUCCESS ? "Islem basarili"
                : "Islem basarisiz: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        AgentService.refresh(c);
    }
}
