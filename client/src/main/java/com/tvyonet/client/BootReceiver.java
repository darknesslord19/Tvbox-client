package com.tvyonet.client;

import android.content.*;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())
                && !c.getSharedPreferences("cfg", Context.MODE_PRIVATE).getString("url", "").isEmpty())
            AgentService.start(c);
    }
}
