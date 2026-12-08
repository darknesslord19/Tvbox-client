package com.tvyonet.server;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;

public class PanelActivity extends Activity {
    private ValueCallback<Uri[]> picker;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.setWebViewClient(new WebViewClient());
        w.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (picker != null) picker.onReceiveValue(null);
                picker = cb;
                try {
                    startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1);
                } catch (Exception e) {
                    picker = null;
                    return false;
                }
                return true;
            }
        });
        setContentView(w);
        w.loadUrl("http://127.0.0.1:" + ServerService.PORT + "/");
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (picker == null) return;
        picker.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
        picker = null;
    }
}
