package com.tvyonet.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.widget.*;

/** Telefon ve TV kumandasi icin ortak, sade koyu arayuz. */
public final class Ui {
    public final Activity a;
    public final LinearLayout root;

    public Ui(Activity a, String title) {
        this.a = a;
        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(20));
        ScrollView s = new ScrollView(a);
        s.setBackgroundColor(Color.rgb(15, 17, 21));
        s.addView(root);
        a.setContentView(s);
        text(title, 24, Color.WHITE);
    }

    private int dp(int v) { return (int) (v * a.getResources().getDisplayMetrics().density); }

    private void add(View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        root.addView(v, p);
    }

    public TextView text(String s, int size, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        add(t);
        return t;
    }

    public void section(String s) { text(s, 15, Color.rgb(120, 170, 255)); }

    public EditText field(String hint, String value) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setText(value);
        e.setSingleLine();
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.GRAY);
        add(e);
        return e;
    }

    private GradientDrawable shape(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(10));
        return g;
    }

    public Button button(String s, Runnable r) {
        Button b = new Button(a);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused}, shape(Color.rgb(47, 111, 237)));
        d.addState(new int[]{android.R.attr.state_pressed}, shape(Color.rgb(47, 111, 237)));
        d.addState(new int[]{}, shape(Color.rgb(35, 40, 50)));
        b.setBackground(d);
        b.setOnClickListener(v -> r.run());
        add(b);
        return b;
    }

    /** Izin satiri: durum isareti ve ayar ekranini acan dugme. */
    public void permission(String name, boolean granted, Runnable grant) {
        button((granted ? "✅  " : "❌  ") + name + (granted ? "" : "  —  izin ver"), grant);
    }

    public void toast(String s) { Toast.makeText(a, s, Toast.LENGTH_LONG).show(); }
}
