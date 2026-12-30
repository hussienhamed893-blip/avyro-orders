package com.avyro.orders2;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Shared design system: two harmonious themes (Obsidian Calm dark default and Daylight high-contrast),
 * bundled IBM Plex Sans Arabic typography, ripple feedback, tabular numerals, animations,
 * rounded modal bottom sheets, and lightweight vector-drawn icons.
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
    private static Typeface regularFont = Typeface.DEFAULT;
    private static Typeface boldFont = Typeface.DEFAULT_BOLD;

    private Ui() {
    }

    /** Called once from Application and whenever the user switches theme. */
    static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        try {
            regularFont = c.getResources().getFont(R.font.plex_arabic_regular);
            boldFont = c.getResources().getFont(R.font.plex_arabic_bold);
        } catch (Throwable ignored) {
            regularFont = Typeface.DEFAULT;
            boldFont = Typeface.DEFAULT_BOLD;
        }
        applyTheme(c);
    }

    static Typeface font(boolean bold) {
        return bold ? boldFont : regularFont;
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

    static final int SHOP_COLOR_COUNT = 8;

    static int shopPaletteColor(int idx) {
        int i = ((idx % SHOP_COLOR_COUNT) + SHOP_COLOR_COUNT) % SHOP_COLOR_COUNT;
        if (light) {
            int[] c = {GREEN, PURPLE, 0xFF0284C7, 0xFFB45309, 0xFFE11D48, 0xFF0D9488, 0xFF4F46E5, 0xFFDB2777};
            return c[i];
        }
        int[] c = {GREEN, PURPLE, 0xFF38BDF8, 0xFFF59E0B, 0xFFFB7185, 0xFF2DD4BF, 0xFF818CF8, 0xFFF472B6};
        return c[i];
    }

    static int shopPaletteSoft(int idx) {
        int i = ((idx % SHOP_COLOR_COUNT) + SHOP_COLOR_COUNT) % SHOP_COLOR_COUNT;
        if (light) {
            int[] c = {GREEN_SOFT, PURPLE_SOFT, 0xFFE0F2FE, 0xFFFEF3C7, 0xFFFFE4E6, 0xFFCCFBF1, 0xFFE0E7FF, 0xFFFCE7F3};
            return c[i];
        }
        int[] c = {GREEN_SOFT, PURPLE_SOFT, 0xFF142938, 0xFF2E2414, 0xFF311B24, 0xFF142D2B, 0xFF1E223A, 0xFF311B2C};
        return c[i];
    }

    /** Each restaurant has its own configurable colour, used everywhere it appears. */
    static int shopColor(int shop) {
        return shopPaletteColor(Db.colorIdx(shop));
    }

    static int shopSoft(int shop) {
        return shopPaletteSoft(Db.colorIdx(shop));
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

    static GradientDrawable topRounded(int fill, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        float r = dp(radius);
        d.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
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
        t.setTypeface(font(bold));
        t.setFontFeatureSettings("tnum");
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setLineSpacing(dp(2), 1.05f);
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
        t.setPadding(dp(12), dp(7), dp(12), dp(7));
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
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(tv(c, Db.name(o.shop) + " • " + o.invoice, 14f, shopColor(o.shop), true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (o.discount > 0) {
            TextView orig = tv(c, money(o.total), 11.5f, MUTED, false);
            orig.setPaintFlags(orig.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            head.addView(orig);
            head.addView(hgap(c, 6));
            head.addView(tv(c, eg(o.payable()), 14.5f, INK, true));
        } else {
            head.addView(tv(c, eg(o.total), 14.5f, INK, true));
        }
        inner.addView(head);
        inner.addView(gap(c, 5));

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
        if (o.discount > 0) {
            TextView dBadge = tv(c, "خصم " + money(o.discount), 10.5f, CASH, true);
            dBadge.setBackground(box(CASH_SOFT, 8, 0, 0));
            dBadge.setPadding(dp(7), dp(3), dp(7), dp(3));
            bottom.addView(dBadge);
            bottom.addView(hgap(c, 5));
        }
        TextView badge = tv(c, o.visa ? "فيزا" : "كاش", 11.5f, o.visa ? VISA : CASH, true);
        badge.setBackground(box(o.visa ? VISA_SOFT : CASH_SOFT, 8, 0, 0));
        badge.setPadding(dp(10), dp(3), dp(10), dp(3));
        bottom.addView(badge);
        inner.addView(bottom);
        if (o.note != null && o.note.trim().length() > 0) {
            inner.addView(gap(c, 4));
            inner.addView(tv(c, "ملاحظة: " + o.note.trim(), 11.2f, CASH, false));
        }

        wrap.addView(inner, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return wrap;
    }

    /** Lets each screen attach its own taps to a card without repeating the list code. */
    interface OrderRow {
        void bind(LinearLayout card, Db.Order order);
    }

    /** Groups orders by restaurant in configured display order, keeping time order inside each group. */
    static void groupedOrders(Context c, LinearLayout parent, List<Db.Order> orders,
                              boolean withDate, OrderRow row) {
        Set<Integer> seen = new LinkedHashSet<>();
        for (Db.Order o : orders) {
            seen.add(o.shop);
        }
        List<Integer> shopIds = new ArrayList<>(seen);
        Collections.sort(shopIds, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                int oa = Db.shopOrder(a);
                int ob = Db.shopOrder(b);
                if (oa != ob) {
                    return oa < ob ? -1 : 1;
                }
                return a < b ? -1 : (a > b ? 1 : 0);
            }
        });
        for (int shop : shopIds) {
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

    /** Creates a clean modal bottom sheet dialog with handle bar and slide-up entrance. */
    static Dialog sheet(Activity a, final View content, boolean adjustResize) {
        Dialog d = new Dialog(a, light
                ? android.R.style.Theme_Material_Light_Dialog_NoActionBar
                : android.R.style.Theme_Material_Dialog_NoActionBar);
        LinearLayout wrap = column(a);
        wrap.setBackground(topRounded(CARD, 24));
        wrap.setPadding(dp(16), dp(10), dp(16), dp(18));

        View handle = new View(a);
        handle.setBackground(box(LINE, 99, 0, 0));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(42), dp(4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = dp(12);
        wrap.addView(handle, hp);
        wrap.addView(content);

        d.setContentView(wrap);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(light ? 0.35f : 0.6f);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);
            if (adjustResize) {
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
        }
        return d;
    }

    /** Smoothly counts a money label up from its previous value. */
    static void animateMoney(final TextView tv, double from, double to) {
        if (Math.abs(to - from) < 0.01) {
            tv.setText(eg(to));
            return;
        }
        ValueAnimator anim = ValueAnimator.ofFloat((float) from, (float) to);
        anim.setDuration(420L);
        anim.setInterpolator(new DecelerateInterpolator(2f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float v = (Float) a.getAnimatedValue();
                tv.setText(eg(v));
            }
        });
        anim.start();
    }

    /** Smoothly animates a horizontal progress bar segment's weight. */
    static void animateBar(final View fill, final View empty, float from, float to) {
        if (Math.abs(to - from) < 0.005f) {
            applyBar(fill, empty, to);
            return;
        }
        ValueAnimator anim = ValueAnimator.ofFloat(from, to);
        anim.setDuration(480L);
        anim.setInterpolator(new DecelerateInterpolator(2f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                applyBar(fill, empty, (Float) a.getAnimatedValue());
            }
        });
        anim.start();
    }

    private static void applyBar(View fill, View empty, float val) {
        float clamped = Math.max(0f, Math.min(1f, val));
        LinearLayout.LayoutParams fp = (LinearLayout.LayoutParams) fill.getLayoutParams();
        fp.weight = clamped;
        fill.setLayoutParams(fp);
        if (empty != null) {
            LinearLayout.LayoutParams ep = (LinearLayout.LayoutParams) empty.getLayoutParams();
            ep.weight = Math.max(0f, 1f - clamped);
            empty.setLayoutParams(ep);
        }
    }

    /** Subtle scale pulse when a card or pill updates. */
    static void pulse(View v) {
        v.setScaleX(0.95f);
        v.setScaleY(0.95f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(220L)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    /** Gentle entrance animation for newly drawn cards. */
    static void slideIn(View v, int delayMs) {
        v.setAlpha(0f);
        v.setTranslationY(dp(10));
        v.animate().alpha(1f).translationY(0f).setStartDelay(delayMs).setDuration(240L)
                .setInterpolator(new DecelerateInterpolator(1.8f)).start();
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
                } else if ("close".equals(kind)) {
                    p.moveTo(6f * s, 6f * s);
                    p.lineTo(18f * s, 18f * s);
                    p.moveTo(18f * s, 6f * s);
                    p.lineTo(6f * s, 18f * s);
                    canvas.drawPath(p, paint);
                } else if ("expand".equals(kind)) {
                    p.moveTo(14f * s, 4f * s);
                    p.lineTo(20f * s, 4f * s);
                    p.lineTo(20f * s, 10f * s);
                    p.moveTo(10f * s, 20f * s);
                    p.lineTo(4f * s, 20f * s);
                    p.lineTo(4f * s, 14f * s);
                    p.moveTo(20f * s, 4f * s);
                    p.lineTo(13.5f * s, 10.5f * s);
                    p.moveTo(4f * s, 20f * s);
                    p.lineTo(10.5f * s, 13.5f * s);
                    canvas.drawPath(p, paint);
                } else if ("list".equals(kind)) {
                    p.moveTo(8f * s, 6f * s);
                    p.lineTo(20f * s, 6f * s);
                    p.moveTo(8f * s, 12f * s);
                    p.lineTo(20f * s, 12f * s);
                    p.moveTo(8f * s, 18f * s);
                    p.lineTo(20f * s, 18f * s);
                    canvas.drawPath(p, paint);
                    canvas.drawCircle(4.5f * s, 6f * s, 0.8f * s, paint);
                    canvas.drawCircle(4.5f * s, 12f * s, 0.8f * s, paint);
                    canvas.drawCircle(4.5f * s, 18f * s, 0.8f * s, paint);
                } else if ("edit".equals(kind)) {
                    p.moveTo(4f * s, 20f * s);
                    p.lineTo(8f * s, 19f * s);
                    p.lineTo(19f * s, 8f * s);
                    p.lineTo(16f * s, 5f * s);
                    p.lineTo(5f * s, 16f * s);
                    p.close();
                    canvas.drawPath(p, paint);
                } else if ("store".equals(kind)) {
                    p.moveTo(4f * s, 9f * s);
                    p.lineTo(5.5f * s, 4f * s);
                    p.lineTo(18.5f * s, 4f * s);
                    p.lineTo(20f * s, 9f * s);
                    p.moveTo(5f * s, 9f * s);
                    p.lineTo(5f * s, 20f * s);
                    p.lineTo(19f * s, 20f * s);
                    p.lineTo(19f * s, 9f * s);
                    p.moveTo(3.5f * s, 9f * s);
                    p.lineTo(20.5f * s, 9f * s);
                    p.moveTo(9.5f * s, 20f * s);
                    p.lineTo(9.5f * s, 14f * s);
                    p.lineTo(14.5f * s, 14f * s);
                    p.lineTo(14.5f * s, 20f * s);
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
            @SuppressWarnings("deprecation")
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        });
        v.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return v;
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
        double r = Db.r2(v);
        if (r < 0) {
            return "\u200E−" + money(-r) + "\u200E ج.م";
        }
        return money(r) + " ج.م";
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

    static final int TAB_HOME = 0;
    static final int TAB_DAYS = 1;
    static final int TAB_STATS = 2;
    static final int TAB_SEARCH = 3;
    static final int TAB_SETTINGS = 4;

    /** Shared modern bottom navigation bar used across all 5 main screens. */
    static LinearLayout bottomNav(final Activity a, final int activeTab) {
        LinearLayout bar = column(a);
        bar.setBackgroundColor(CARD);
        bar.addView(divider(a));

        LinearLayout nav = row(a);
        nav.setPadding(dp(6), dp(6), dp(6), dp(7));
        nav.setGravity(Gravity.CENTER_VERTICAL);

        String[] icons = {"home", "calendar", "stats", "search", "settings"};
        String[] labels = {"الشفت", "الأيام", "الإحصائيات", "البحث", "الإعدادات"};
        final Class<?>[] targets = {
                MainActivity.class,
                CalendarActivity.class,
                StatsActivity.class,
                SearchActivity.class,
                SettingsActivity.class
        };

        for (int i = 0; i < targets.length; i++) {
            final int idx = i;
            boolean active = i == activeTab;

            LinearLayout item = column(a);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(2), dp(2), dp(2), dp(2));
            item.setBackground(ripple(0x00000000, 14, 0, 0));

            FrameLayout pill = new FrameLayout(a);
            if (active) {
                pill.setBackground(box(GREEN_SOFT, 99, 0, 0));
            }
            View ic = icon(a, icons[i], active ? GREEN : MUTED, 19);
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(19), dp(19));
            ip.gravity = Gravity.CENTER;
            pill.addView(ic, ip);
            item.addView(pill, new LinearLayout.LayoutParams(dp(48), dp(28)));

            item.addView(gap(a, 3));
            TextView tv = tv(a, labels[i], 11f, active ? GREEN : MUTED, active);
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            item.addView(tv);

            if (!active) {
                item.setClickable(true);
                item.setOnClickListener(new View.OnClickListener() {
                    @Override
                    @SuppressWarnings("deprecation")
                    public void onClick(View v) {
                        Intent intent = new Intent(a, targets[idx]);
                        if (idx == TAB_HOME) {
                            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        } else {
                            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                        }
                        a.startActivity(intent);
                        a.overridePendingTransition(0, 0);
                        if (activeTab != TAB_HOME && idx != activeTab) {
                            a.finish();
                            a.overridePendingTransition(0, 0);
                        }
                    }
                });
            }
            nav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        bar.addView(nav);
        return bar;
    }
}
