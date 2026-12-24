package com.avyro.orders2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/**
 * Shared design system: two harmonious themes (Obsidian Calm dark default and Daylight high-contrast),
 * crisp corner radii, ripple feedback, tabular numerals, and lightweight vector-drawn icons.
 */
final class Ui {

    static int BG = 0xFF0E1217;
    static int CARD = 0xFF161C24;
    static int PANEL = 0xFF1D2530;
    static int FIELD = 0xFF1D2530;
    static int INK = 0xFFEEF2F6;
    static int MUTED = 0xFF94A3B8;
    static int LINE = 0xFF26303D;
    static int GREEN = 0xFF56B89A;
    static int GREEN_SOFT = 0xFF162B28;
    static int PURPLE = 0xFF9E8CFA;
    static int PURPLE_SOFT = 0xFF211E36;
    static int DANGER = 0xFFE07A7A;
    static int DANGER_SOFT = 0xFF2D1C20;
    static int WARN = 0xFFE5BD67;
    static int WARN_SOFT = 0xFF2B2418;
    static int INFO = 0xFF79A8E8;
    static int VISA = 0xFF5CC8E0;
    static int VISA_SOFT = 0xFF142B35;
    static int CASH = 0xFFE8A86B;
    static int CASH_SOFT = 0xFF2C221A;
    static int ON_ACCENT = 0xFF071712;
    static int RIPPLE = 0x26FFFFFF;

    private static boolean light;
    private static float density = 3f;
    private static Ringtone playing;
    private static MediaPlayer tone;

    private Ui() {
    }

    /** Called once from Application and whenever the user switches theme. */
    static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        applyTheme(c);
    }

    static void applyTheme(Context c) {
        light = "light".equals(Prefs.theme(c));
        if (light) {
            BG = 0xFFF4F6F8;
            CARD = 0xFFFFFFFF;
            PANEL = 0xFFEDF1F5;
            FIELD = 0xFFEDF1F5;
            INK = 0xFF13202C;
            MUTED = 0xFF5D6C7C;
            LINE = 0xFFDCE3EB;
            GREEN = 0xFF0F766E;
            GREEN_SOFT = 0xFFE3F2F0;
            PURPLE = 0xFF6D48D7;
            PURPLE_SOFT = 0xFFEEE9FC;
            DANGER = 0xFFB91C1C;
            DANGER_SOFT = 0xFFFBE7E7;
            WARN = 0xFF9A6700;
            WARN_SOFT = 0xFFFAF1DC;
            INFO = 0xFF1D4ED8;
            VISA = 0xFF0369A1;
            VISA_SOFT = 0xFFE2F1FA;
            CASH = 0xFFB45309;
            CASH_SOFT = 0xFFFBEEE0;
            ON_ACCENT = 0xFFFFFFFF;
            RIPPLE = 0x1A000000;
        } else {
            BG = 0xFF0E1217;
            CARD = 0xFF161C24;
            PANEL = 0xFF1D2530;
            FIELD = 0xFF1D2530;
            INK = 0xFFEEF2F6;
            MUTED = 0xFF94A3B8;
            LINE = 0xFF26303D;
            GREEN = 0xFF56B89A;
            GREEN_SOFT = 0xFF162B28;
            PURPLE = 0xFF9E8CFA;
            PURPLE_SOFT = 0xFF211E36;
            DANGER = 0xFFE07A7A;
            DANGER_SOFT = 0xFF2D1C20;
            WARN = 0xFFE5BD67;
            WARN_SOFT = 0xFF2B2418;
            INFO = 0xFF79A8E8;
            VISA = 0xFF5CC8E0;
            VISA_SOFT = 0xFF142B35;
            CASH = 0xFFE8A86B;
            CASH_SOFT = 0xFF2C221A;
            ON_ACCENT = 0xFF071712;
            RIPPLE = 0x22FFFFFF;
        }
    }

    static boolean isLight() {
        return light;
    }

    /** Keeps window background, status bar, and navigation bar aligned with the active theme. */
    @SuppressWarnings("deprecation")
    static void styleActivity(Activity a) {
        applyTheme(a);
        Window w = a.getWindow();
        if (w == null) {
            return;
        }
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(CARD);
        w.getDecorView().setBackgroundColor(BG);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                c.setSystemBarsAppearance(light ? mask : 0, mask);
            }
        } else {
            int flags = w.getDecorView().getSystemUiVisibility();
            int mask = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            w.getDecorView().setSystemUiVisibility(light ? (flags | mask) : (flags & ~mask));
        }
    }

    static int dp(float v) {
        return Math.round(v * density);
    }

    /** Benino and The Bun each have one colour, used everywhere they appear. */
    static int shopColor(int shop) {
        return shop == Db.SHOP_Z ? PURPLE : GREEN;
    }

    static int shopSoft(int shop) {
        return shop == Db.SHOP_Z ? PURPLE_SOFT : GREEN_SOFT;
    }

    static GradientDrawable box(int fill, float radius, int stroke, float w) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        if (w > 0) {
            d.setStroke(dp(w), stroke);
        }
        return d;
    }

    static Drawable ripple(int fill, float radius, int stroke, float w) {
        GradientDrawable content = box(fill, radius, stroke, w);
        GradientDrawable mask = box(0xFFFFFFFF, radius, 0, 0);
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE), content, mask);
    }

    static TextView tv(Context c, String text, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setFontFeatureSettings("tnum");
        if (bold) {
            t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setLineSpacing(dp(2), 1f);
        return t;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(box(CARD, 20, LINE, 1));
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        return l;
    }

    static LinearLayout tile(Context c, String label, String value, int valueColor) {
        LinearLayout t = row(c);
        t.setBackground(box(PANEL, 12, 0, 0));
        t.setPadding(dp(10), dp(8), dp(10), dp(8));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.addView(tv(c, label, 12f, MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        t.addView(tv(c, value, 12.5f, valueColor, true));
        return t;
    }

    static TextView button(Context c, String text, int bg, int fg, float sp) {
        TextView t = tv(c, text, sp, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(ripple(bg, 14, 0, 0));
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        t.setClickable(true);
        return t;
    }

    static TextView pill(Context c, String text, int bg, int fg, float sp) {
        TextView t = tv(c, text, sp, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(ripple(bg, 12, 0, 0));
        t.setPadding(dp(12), dp(6), dp(12), dp(6));
        t.setClickable(true);
        return t;
    }

    /** A labelled amount line: name on the right, value on the left. */
    static LinearLayout line(Context c, String name, String value, int valueColor, boolean bold) {
        return line(c, name, value, MUTED, valueColor, bold);
    }

    static LinearLayout line(Context c, String name, String value, int labelColor, int valueColor,
                             boolean bold) {
        LinearLayout r = row(c);
        r.setPadding(0, dp(5), 0, dp(5));
        r.addView(tv(c, name, 13f, labelColor, false), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(tv(c, value, bold ? 14f : 13f, valueColor, bold));
        return r;
    }

    /** One saved order, drawn the same way on every screen that lists orders. */
    static LinearLayout orderCard(Context c, Db.Order o, boolean withDate) {
        LinearLayout wrap = row(c);
        wrap.setBackground(ripple(CARD, 18, LINE, 1));
        wrap.setClipToOutline(true);

        View stripe = new View(c);
        stripe.setBackgroundColor(shopColor(o.shop));
        wrap.addView(stripe, new LinearLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout inner = column(c);
        inner.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout head = row(c);
        head.addView(tv(c, Db.name(o.shop) + " • " + o.invoice, 14f, shopColor(o.shop), true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(tv(c, eg(o.total), 14.5f, INK, true));
        inner.addView(head);
        inner.addView(gap(c, 4));

        StringBuilder sub = new StringBuilder();
        if (withDate) {
            sub.append(Shift.label(o.day)).append(" • ");
        }
        sub.append(Shift.time(o.ts));
        if (o.zone > 0) {
            sub.append(" • منطقة ").append(o.zone);
        }
        sub.append(" • توصيل ").append(eg(o.fee));
        LinearLayout bottom = row(c);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(tv(c, sub.toString(), 11.5f, MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = tv(c, o.visa ? "فيزا" : "كاش", 11.5f, o.visa ? VISA : CASH, true);
        badge.setBackground(box(o.visa ? VISA_SOFT : CASH_SOFT, 8, 0, 0));
        badge.setPadding(dp(10), dp(3), dp(10), dp(3));
        bottom.addView(badge);
        inner.addView(bottom);

        wrap.addView(inner, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return wrap;
    }

    /** Lets each screen attach its own taps to a card without repeating the list code. */
    interface OrderRow {
        void bind(LinearLayout card, Db.Order order);
    }

    /** All of one restaurant together, then the other, time order kept inside each group. */
    static void groupedOrders(Context c, LinearLayout parent, List<Db.Order> orders,
                              boolean withDate, OrderRow row) {
        for (int shop = Db.SHOP_B; shop <= Db.SHOP_Z; shop++) {
            int count = 0;
            for (Db.Order o : orders) {
                if (o.shop == shop) {
                    count++;
                }
            }
            if (count == 0) {
                continue;
            }
            parent.addView(groupHeader(c, shop, count));
            parent.addView(gap(c, 8));
            for (Db.Order o : orders) {
                if (o.shop != shop) {
                    continue;
                }
                LinearLayout card = orderCard(c, o, withDate);
                if (row != null) {
                    row.bind(card, o);
                }
                parent.addView(card);
                parent.addView(gap(c, 8));
            }
        }
    }

    private static LinearLayout groupHeader(Context c, int shop, int count) {
        LinearLayout head = row(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(c);
        dot.setBackground(box(shopColor(shop), 6, 0, 0));
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(9), dp(9));
        dotParams.setMargins(0, 0, dp(8), 0);
        head.addView(dot, dotParams);
        head.addView(tv(c, Db.name(shop), 14.5f, shopColor(shop), true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(tv(c, count + " أوردر", 12f, MUTED, false));
        return head;
    }

    static View gap(Context c, int h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h)));
        return v;
    }

    static View hgap(Context c, int w) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(w), 1));
        return v;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    /** Tiny Canvas-drawn stroke icon so the app stays sharp and library-free. */
    static View icon(Context c, final String kind, final int color, final int sizeDp) {
        final int px = dp(sizeDp);
        View v = new View(c);
        v.setBackground(new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
            }

            @Override
            public void draw(Canvas canvas) {
                int w = getBounds().width();
                int h = getBounds().height();
                float s = Math.min(w, h) / 24f;
                paint.setColor(color);
                paint.setStrokeWidth(Math.max(1.5f, 1.9f * s));
                Path p = new Path();
                if ("home".equals(kind)) {
                    p.moveTo(3.5f * s, 10.5f * s);
                    p.lineTo(12f * s, 3.5f * s);
                    p.lineTo(20.5f * s, 10.5f * s);
                    p.moveTo(6f * s, 9.5f * s);
                    p.lineTo(6f * s, 20f * s);
                    p.lineTo(18f * s, 20f * s);
                    p.lineTo(18f * s, 9.5f * s);
                    canvas.drawPath(p, paint);
                } else if ("calendar".equals(kind)) {
                    canvas.drawRoundRect(new RectF(3.5f * s, 5f * s, 20.5f * s, 20.5f * s),
                            3f * s, 3f * s, paint);
                    p.moveTo(8f * s, 2.8f * s);
                    p.lineTo(8f * s, 6.8f * s);
                    p.moveTo(16f * s, 2.8f * s);
                    p.lineTo(16f * s, 6.8f * s);
                    p.moveTo(3.5f * s, 10.2f * s);
                    p.lineTo(20.5f * s, 10.2f * s);
                    canvas.drawPath(p, paint);
                } else if ("search".equals(kind)) {
                    canvas.drawCircle(11f * s, 11f * s, 6.8f * s, paint);
                    p.moveTo(16f * s, 16f * s);
                    p.lineTo(20.5f * s, 20.5f * s);
                    canvas.drawPath(p, paint);
                } else if ("review".equals(kind)) {
                    p.moveTo(9f * s, 11.5f * s);
                    p.lineTo(11.5f * s, 14f * s);
                    p.lineTo(19f * s, 6.5f * s);
                    canvas.drawPath(p, paint);
                    Path box = new Path();
                    box.moveTo(20f * s, 12f * s);
                    box.lineTo(20f * s, 19f * s);
                    box.lineTo(4f * s, 19f * s);
                    box.lineTo(4f * s, 5f * s);
                    box.lineTo(14f * s, 5f * s);
                    canvas.drawPath(box, paint);
                } else if ("stats".equals(kind)) {
                    p.moveTo(3f * s, 20f * s);
                    p.lineTo(21f * s, 20f * s);
                    p.moveTo(6.5f * s, 20f * s);
                    p.lineTo(6.5f * s, 12f * s);
                    p.moveTo(12f * s, 20f * s);
                    p.lineTo(12f * s, 6f * s);
                    p.moveTo(17.5f * s, 20f * s);
                    p.lineTo(17.5f * s, 10f * s);
                    canvas.drawPath(p, paint);
                } else if ("settings".equals(kind)) {
                    canvas.drawCircle(12f * s, 12f * s, 3.2f * s, paint);
                    canvas.drawCircle(12f * s, 12f * s, 6.8f * s, paint);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4.0;
                        float x1 = (float) (12f + Math.cos(a) * 6.8f) * s;
                        float y1 = (float) (12f + Math.sin(a) * 6.8f) * s;
                        float x2 = (float) (12f + Math.cos(a) * 9.5f) * s;
                        float y2 = (float) (12f + Math.sin(a) * 9.5f) * s;
                        canvas.drawLine(x1, y1, x2, y2, paint);
                    }
                } else if ("plus".equals(kind)) {
                    paint.setStrokeWidth(Math.max(2f, 2.4f * s));
                    p.moveTo(12f * s, 5f * s);
                    p.lineTo(12f * s, 19f * s);
                    p.moveTo(5f * s, 12f * s);
                    p.lineTo(19f * s, 12f * s);
                    canvas.drawPath(p, paint);
                }
            }

            @Override
            public void setAlpha(int alpha) {
                paint.setAlpha(alpha);
            }

            @Override
            public void setColorFilter(ColorFilter colorFilter) {
                paint.setColorFilter(colorFilter);
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        });
        v.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return v;
    }

    /** Each restaurant has its own short beep inside the app, quiet and on the notification channel. */
    static void playSound(Context c, int shop) {
        stopSounds();
        try {
            if (!"system".equals(Prefs.tone(c, shop))) {
                tone = new MediaPlayer();
                tone.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
                AssetFileDescriptor afd = c.getResources()
                        .openRawResourceFd(shop == Db.SHOP_Z ? R.raw.thebun : R.raw.benino);
                tone.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
                tone.setVolume(0.8f, 0.8f);
                tone.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                    @Override
                    public void onCompletion(MediaPlayer mp) {
                        try {
                            mp.release();
                        } catch (Throwable ignored) {
                            // Already gone.
                        }
                        if (tone == mp) {
                            tone = null;
                        }
                    }
                });
                tone.prepare();
                tone.start();
                return;
            }
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            if (uri == null) {
                return;
            }
            playing = RingtoneManager.getRingtone(c.getApplicationContext(), uri);
            if (playing != null) {
                playing.play();
            }
        } catch (Throwable ignored) {
            // A silent phone stays silent; nothing to do.
        }
    }

    private static void stopSounds() {
        try {
            if (tone != null) {
                tone.stop();
                tone.release();
            }
        } catch (Throwable ignored) {
            // Not playing.
        }
        tone = null;
        try {
            if (playing != null) {
                playing.stop();
            }
        } catch (Throwable ignored) {
            // Not playing.
        }
        playing = null;
    }

    /** A message that leaves on its own, with one action that undoes what just happened. */
    static void snack(FrameLayout host, Context c, String text, String action, final Runnable run) {
        if (host == null) {
            return;
        }
        for (int i = host.getChildCount() - 1; i >= 0; i--) {
            if ("snack".equals(host.getChildAt(i).getTag())) {
                host.removeViewAt(i);
            }
        }
        LinearLayout bar = row(c);
        bar.setTag("snack");
        bar.setBackground(box(PANEL, 14, LINE, 1));
        bar.setPadding(dp(14), dp(12), dp(14), dp(12));
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(tv(c, text, 13f, INK, false), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView act = tv(c, action, 13f, GREEN, true);
        act.setPadding(dp(12), dp(6), dp(12), dp(6));
        bar.addView(act);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        lp.setMargins(dp(14), 0, dp(14), dp(18));
        host.addView(bar, lp);
        final LinearLayout closing = bar;
        host.postDelayed(new Runnable() {
            @Override
            public void run() {
                host.removeView(closing);
            }
        }, 6000L);
        act.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.removeView(closing);
                if (run != null) {
                    run.run();
                }
            }
        });
    }

    static String cleanNumber(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        boolean dot = false;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch >= '٠' && ch <= '٩') {
                sb.append((char) ('0' + (ch - '٠')));
            } else if (ch >= '۰' && ch <= '۹') {
                sb.append((char) ('0' + (ch - '۰')));
            } else if (ch == '٫' || ch == '.') {
                if (!dot) {
                    sb.append('.');
                    dot = true;
                }
            } else if (Character.isDigit(ch)) {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    static String money(double v) {
        DecimalFormat f = new DecimalFormat("#,##0.##", new DecimalFormatSymbols(Locale.US));
        return f.format(Db.r2(v));
    }

    static String eg(double v) {
        return money(v) + " ج.م";
    }

    static AlertDialog.Builder dialog(Context c, String title) {
        int style = light
                ? android.R.style.Theme_Material_Light_Dialog_Alert
                : android.R.style.Theme_Material_Dialog_Alert;
        AlertDialog.Builder b = new AlertDialog.Builder(c, style);
        b.setTitle(title);
        return b;
    }

    static void toast(Context c, String s) {
        android.widget.Toast.makeText(c, s, android.widget.Toast.LENGTH_SHORT).show();
    }
}
