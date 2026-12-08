package com.tvyonet.client;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.media.AudioManager;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;

public class RemoteService extends AccessibilityService {
    static volatile RemoteService instance;

    @Override protected void onServiceConnected() { instance = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
    @Override public void onDestroy() { instance = null; super.onDestroy(); }

    static boolean press(Context c, String key) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        switch (key) {
            case "volup": return volume(am, AudioManager.ADJUST_RAISE);
            case "voldown": return volume(am, AudioManager.ADJUST_LOWER);
            case "mute": return volume(am, AudioManager.ADJUST_TOGGLE_MUTE);
        }
        RemoteService s = instance;
        if (s != null) {
            if (key.equals("back")) return s.performGlobalAction(GLOBAL_ACTION_BACK);
            if (key.equals("home")) return s.performGlobalAction(GLOBAL_ACTION_HOME);
            if (key.equals("recents")) return s.performGlobalAction(GLOBAL_ACTION_RECENTS);
        }
        // Yon tuslari: Android 13+ erisilebilirlik (DPAD_UP=16 ... CENTER=20)
        int action = 0, code = 0;
        switch (key) {
            case "up": action = 16; code = 19; break;
            case "down": action = 17; code = 20; break;
            case "left": action = 18; code = 21; break;
            case "right": action = 19; code = 22; break;
            case "ok": action = 20; code = 23; break;
            case "back": code = 4; break;
            case "home": code = 3; break;
            case "recents": code = 187; break;
            default: return false;
        }
        if (s != null && action != 0 && Build.VERSION.SDK_INT >= 33) return s.performGlobalAction(action);
        // Eski surumler: yalnizca root'lu kutularda
        try {
            return new ProcessBuilder("su", "-c", "input keyevent " + code).start().waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean volume(AudioManager am, int dir) {
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI);
        return true;
    }
}
