package com.tvyonet.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Telefon ve TV kumandasi icin ortak, kart tabanli koyu arayuz. */
public final class Ui {
    private static final int BG = Color.rgb(13, 15, 20);
    private static final int CARD = Color.rgb(24, 27, 35);
    private static final int CARD_ALT = Color.rgb(30, 34, 44);
    private static final int ACCENT = Color.rgb(90, 140, 255);
    private static final int GOOD = Color.rgb(70, 200, 140);
    private static final int BAD = Color.rgb(235, 95, 95);
    private static final int TEXT = Color.rgb(235, 238, 245);
    private static final int MUTED = Color.rgb(150, 158, 175);

    public final Activity a;
    public final LinearLayout root;
    private LinearLayout card;

    public Ui(Activity a, String title) {
        this.a = a;
        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(28));

        ScrollView scroll = new ScrollView(a);
        scroll.setBackgroundColor(BG);
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        a.setContentView(scroll);

        TextView t = new TextView(a);
        t.setText(title);
        t.setTextSize(22);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(TEXT);
        t.setPadding(dp(4), 0, dp(4), dp(18));
        root.addView(t);
    }

    private int dp(int v) { return (int) (v * a.getResources().getDisplayMetrics().density); }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    /** Yeni bir kart (bolum) baslatir; sonraki field/button/text/permission cagrilari bu kartin icine girer. */
    public void section(String label) {
        TextView t = new TextView(a);
        t.setText(label.toUpperCase());
        t.setTextSize(12.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ACCENT);
        t.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(22);
        lp.bottomMargin = dp(8);
        lp.leftMargin = dp(4);
        root.addView(t, lp);

        card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(shape(CARD, 16));
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        root.addView(card, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout target() { return card != null ? card : root; }

    private void addToTarget(View v, int topMargin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = topMargin;
        target().addView(v, p);
    }

    public TextView text(String s, int size, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setLineSpacing(dp(2), 1f);
        addToTarget(t, target() == card && card.getChildCount() > 0 ? dp(8) : 0);
        return t;
    }

    public EditText field(String hint, String value) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView label = new TextView(a);
        label.setText(hint);
        label.setTextSize(12.5f);
        label.setTextColor(MUTED);
        label.setPadding(dp(2), 0, 0, dp(4));
        box.addView(label);

        EditText e = new EditText(a);
        e.setText(value);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setBackground(shape(CARD_ALT, 10));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));

        addToTarget(box, target() == card && card.getChildCount() > 0 ? dp(12) : 0);
        return e;
    }

    public Button button(String s, Runnable r) { return button(s, false, r); }

    public Button button(String s, boolean primary, Runnable r) {
        Button b = new Button(a);
        b.setText(s);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(primary ? Color.rgb(10, 14, 20) : TEXT);
        b.setMinHeight(dp(46));
        b.setPadding(dp(16), dp(10), dp(16), dp(10));

        StateListDrawable d = new StateListDrawable();
        int base = primary ? ACCENT : CARD_ALT;
        d.addState(new int[]{android.R.attr.state_focused}, shape(lighten(base), 12));
        d.addState(new int[]{android.R.attr.state_pressed}, shape(lighten(base), 12));
        d.addState(new int[]{}, shape(base, 12));
        b.setBackground(d);
        b.setOnClickListener(v -> r.run());
        addToTarget(b, target() == card && card.getChildCount() > 0 ? dp(12) : 0);
        return b;
    }

    private int lighten(int color) {
        int r = Math.min(255, Color.red(color) + 24);
        int g = Math.min(255, Color.green(color) + 24);
        int b = Math.min(255, Color.blue(color) + 24);
        return Color.rgb(r, g, b);
    }

    /** Izin satiri: durum rozeti + aciklama, saga hizali kucuk "Ver" dugmesi. Metin hicbir zaman kesilip sarmaz. */
    public void permission(String name, boolean granted, Runnable grant) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(shape(CARD_ALT, 12));
        row.setPadding(dp(12), dp(12), dp(10), dp(12));

        View dot = new View(a);
        GradientDrawable dotShape = new GradientDrawable();
        dotShape.setShape(GradientDrawable.OVAL);
        dotShape.setColor(granted ? GOOD : BAD);
        dot.setBackground(dotShape);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(10), dp(10));
        dotLp.rightMargin = dp(12);
        row.addView(dot, dotLp);

        TextView label = new TextView(a);
        label.setText(name);
        label.setTextSize(14.5f);
        label.setTextColor(TEXT);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, -2, 1f);
        row.addView(label, labelLp);

        if (granted) {
            TextView ok = new TextView(a);
            ok.setText("Acik");
            ok.setTextSize(12.5f);
            ok.setTextColor(GOOD);
            row.addView(ok);
        } else {
            TextView b = new TextView(a);
            b.setText("VER");
            b.setTextSize(12.5f);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setTextColor(Color.rgb(10, 14, 20));
            b.setBackground(shape(ACCENT, 10));
            b.setPadding(dp(14), dp(7), dp(14), dp(7));
            b.setOnClickListener(v -> grant.run());
            row.addView(b);
        }

        addToTarget(row, target() == card && card.getChildCount() > 0 ? dp(10) : 0);
    }

    /** Etiket + deger + saginda "KOPYALA" dugmesi olan satir. Baska bir cihaza elle yazmak
     * yerine kopyala-yapistir icin kullanilir. */
    public void copyable(String label, String value) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(shape(CARD_ALT, 12));
        box.setPadding(dp(12), dp(10), dp(12), dp(10));

        TextView l = new TextView(a);
        l.setText(label);
        l.setTextSize(12.5f);
        l.setTextColor(MUTED);
        box.addView(l);

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = dp(4);
        row.setLayoutParams(rowLp);

        TextView v = new TextView(a);
        v.setText(value);
        v.setTextSize(16.5f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(TEXT);
        v.setTextIsSelectable(true);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(0, -2, 1f);
        row.addView(v, vLp);

        TextView copy = new TextView(a);
        copy.setText("KOPYALA");
        copy.setTextSize(12.5f);
        copy.setTypeface(Typeface.DEFAULT_BOLD);
        copy.setTextColor(Color.rgb(10, 14, 20));
        copy.setBackground(shape(ACCENT, 10));
        copy.setPadding(dp(14), dp(8), dp(14), dp(8));
        copy.setOnClickListener(view -> {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) a.getSystemService(Activity.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText(label, value));
            toast("Kopyalandi: " + label);
        });
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(-2, -2);
        copyLp.leftMargin = dp(10);
        row.addView(copy, copyLp);

        box.addView(row);
        addToTarget(box, target() == card && card.getChildCount() > 0 ? dp(10) : 0);
    }

    public void toast(String s) { Toast.makeText(a, s, Toast.LENGTH_LONG).show(); }
}
