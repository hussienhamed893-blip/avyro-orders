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
import android.text.InputType;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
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

    static int BG = 0xFF080B12;
    static int CARD = 0xFF121826;
    static int PANEL = 0xFF1A2234;
    static int FIELD = 0xFF1A2234;
    static int INK = 0xFFF8FAFC;
    static int MUTED = 0xFF94A3B8;
    static int LINE = 0xFF232E45;
    static int ACCENT = 0xFF6366F1;
    static int ACCENT_SOFT = 0xFF1E2248;
    static int GREEN = 0xFF34D399;
    static int GREEN_SOFT = 0xFF0F2922;
    static int PURPLE = 0xFFA78BFA;
    static int PURPLE_SOFT = 0xFF221C3A;
    static int DANGER = 0xFFF87171;
    static int DANGER_SOFT = 0xFF2D1A20;
    static int WARN = 0xFFFBBF24;
    static int WARN_SOFT = 0xFF2B2314;
    static int INFO = 0xFF60A5FA;
    static int VISA = 0xFF60A5FA;
    static int VISA_SOFT = 0xFF15253B;
    static int CASH = 0xFFF5B971;
    static int CASH_SOFT = 0xFF2C2216;
    static int ON_ACCENT = 0xFFFFFFFF;
    static int RIPPLE = 0x24FFFFFF;
    static float CARD_STROKE = 1f;

    private static String activeTheme = "indigo";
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
        activeTheme = Prefs.theme(c);
        light = "light".equals(activeTheme);
        if ("light".equals(activeTheme)) {
            // 4. Crisp Porcelain Teal (Sunlight clarity)
            BG = 0xFFF3F5F8;
            CARD = 0xFFFFFFFF;
            PANEL = 0xFFEEF1F5;
            FIELD = 0xFFEEF1F5;
            INK = 0xFF0F172A;
            MUTED = 0xFF64748B;
            LINE = 0xFFE2E8F0;
            ACCENT = 0xFF0D9488;
            ACCENT_SOFT = 0xFFE2F5F2;
            GREEN = 0xFF059669;
            GREEN_SOFT = 0xFFE3F6EF;
            PURPLE = 0xFF6D28D9;
            PURPLE_SOFT = 0xFFEFE9FD;
            DANGER = 0xFFDC2626;
            DANGER_SOFT = 0xFFFEE2E2;
            WARN = 0xFF9A6700;
            WARN_SOFT = 0xFFFEF3C7;
            INFO = 0xFF0284C7;
            VISA = 0xFF0369A1;
            VISA_SOFT = 0xFFE0F2FE;
            CASH = 0xFFB45309;
            CASH_SOFT = 0xFFFEF3C7;
            ON_ACCENT = 0xFFFFFFFF;
            RIPPLE = 0x1A000000;
            CARD_STROKE = 1f;
        } else if ("oled".equals(activeTheme)) {
            // 2. Pure OLED Obsidian + Emerald (Tonal borderless)
            BG = 0xFF000000;
            CARD = 0xFF0F1417;
            PANEL = 0xFF182024;
            FIELD = 0xFF182024;
            INK = 0xFFF0FDF4;
            MUTED = 0xFF8FA3A8;
            LINE = 0xFF1E282D;
            ACCENT = 0xFF10B981;
            ACCENT_SOFT = 0xFF0D2920;
            GREEN = 0xFF34D399;
            GREEN_SOFT = 0xFF0D2920;
            PURPLE = 0xFFA78BFA;
            PURPLE_SOFT = 0xFF1E1636;
            DANGER = 0xFFEF6F6F;
            DANGER_SOFT = 0xFF291518;
            WARN = 0xFFF5B971;
            WARN_SOFT = 0xFF292014;
            INFO = 0xFF56B4E9;
            VISA = 0xFF56B4E9;
            VISA_SOFT = 0xFF112430;
            CASH = 0xFFF0B86A;
            CASH_SOFT = 0xFF292014;
            ON_ACCENT = 0xFF042217;
            RIPPLE = 0x24FFFFFF;
            CARD_STROKE = 0f;
        } else if ("amber".equals(activeTheme)) {
            // 3. Warm Graphite + Amber (Lowest blue light for night shifts)
            BG = 0xFF0F0D0B;
            CARD = 0xFF1A1714;
            PANEL = 0xFF25211C;
            FIELD = 0xFF25211C;
            INK = 0xFFFDF8EE;
            MUTED = 0xFFACA193;
            LINE = 0xFF322C25;
            ACCENT = 0xFFF59E0B;
            ACCENT_SOFT = 0xFF2E220E;
            GREEN = 0xFF4ADE80;
            GREEN_SOFT = 0xFF15291C;
            PURPLE = 0xFFFB923C;
            PURPLE_SOFT = 0xFF2E1C10;
            DANGER = 0xFFFB7185;
            DANGER_SOFT = 0xFF2F181E;
            WARN = 0xFFFBBF24;
            WARN_SOFT = 0xFF2E220E;
            INFO = 0xFF7DD3FC;
            VISA = 0xFF7DD3FC;
            VISA_SOFT = 0xFF142630;
            CASH = 0xFFF59E0B;
            CASH_SOFT = 0xFF2E220E;
            ON_ACCENT = 0xFF1A1102;
            RIPPLE = 0x24FFFFFF;
            CARD_STROKE = 1f;
        } else {
            // 1. Midnight Indigo (Default — Modern Fintech Dark)
            BG = 0xFF080B12;
            CARD = 0xFF121826;
            PANEL = 0xFF1A2234;
            FIELD = 0xFF1A2234;
            INK = 0xFFF8FAFC;
            MUTED = 0xFF94A3B8;
            LINE = 0xFF232E45;
            ACCENT = 0xFF6366F1;
            ACCENT_SOFT = 0xFF1E2248;
            GREEN = 0xFF34D399;
            GREEN_SOFT = 0xFF0F2922;
            PURPLE = 0xFFA78BFA;
            PURPLE_SOFT = 0xFF221C3A;
            DANGER = 0xFFF87171;
            DANGER_SOFT = 0xFF2D1A20;
            WARN = 0xFFFBBF24;
            WARN_SOFT = 0xFF2B2314;
            INFO = 0xFF60A5FA;
            VISA = 0xFF60A5FA;
            VISA_SOFT = 0xFF15253B;
            CASH = 0xFFF5B971;
            CASH_SOFT = 0xFF2C2216;
            ON_ACCENT = 0xFFFFFFFF;
            RIPPLE = 0x24FFFFFF;
            CARD_STROKE = 1f;
        }
    }

    static String currentTheme() {
        return activeTheme;
    }

    static int themePreviewBg(String mode) {
        if ("oled".equals(mode)) return 0xFF000000;
        if ("amber".equals(mode)) return 0xFF0F0D0B;
        if ("light".equals(mode)) return 0xFFF3F5F8;
        return 0xFF080B12;
    }

    static int themePreviewAccent(String mode) {
        if ("oled".equals(mode)) return 0xFF10B981;
        if ("amber".equals(mode)) return 0xFFF59E0B;
        if ("light".equals(mode)) return 0xFF0D9488;
        return 0xFF6366F1;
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
        requestHighRefreshRate(a, w);
    }

    /** Asks Android for the highest supported refresh rate (e.g. 90Hz/120Hz) at the current resolution. */
    @SuppressWarnings("deprecation")
    private static void requestHighRefreshRate(Activity a, Window w) {
        if (Build.VERSION.SDK_INT < 23) {
            return;
        }
        try {
            Display display = Build.VERSION.SDK_INT >= 30
                    ? a.getDisplay()
                    : a.getWindowManager().getDefaultDisplay();
            if (display == null) {
                return;
            }
            Display.Mode current = display.getMode();
            Display.Mode[] modes = display.getSupportedModes();
            if (current == null || modes == null || modes.length == 0) {
                return;
            }
            Display.Mode best = current;
            int cw = current.getPhysicalWidth();
            int ch = current.getPhysicalHeight();
            for (Display.Mode m : modes) {
                if (m.getPhysicalWidth() == cw && m.getPhysicalHeight() == ch
                        && m.getRefreshRate() > best.getRefreshRate() + 0.5f) {
                    best = m;
                }
            }
            if (best.getRefreshRate() > 60.5f) {
                WindowManager.LayoutParams lp = w.getAttributes();
                if (lp.preferredDisplayModeId != best.getModeId()
                        || lp.preferredRefreshRate < best.getRefreshRate() - 0.5f) {
                    lp.preferredDisplayModeId = best.getModeId();
                    lp.preferredRefreshRate = best.getRefreshRate();
                    w.setAttributes(lp);
                }
            }
        } catch (Throwable ignored) {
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
        l.setBackground(box(CARD, 22, LINE, CARD_STROKE));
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
        wrap.setBackground(ripple(CARD, 18, LINE, CARD_STROKE));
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
            sub.append(" • ").append(Db.zoneDisplay(o.shop, o.zone));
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
        String payLabel = o.isSplit() ? "مقسّم" : (o.payMode == Db.PAY_VISA || o.visa ? "فيزا" : "كاش");
        int payFg = o.isSplit() ? INFO : (o.payMode == Db.PAY_VISA || o.visa ? VISA : CASH);
        int payBg = o.isSplit() ? (light ? 0xFFE0ECFF : 0xFF17273E) : (o.payMode == Db.PAY_VISA || o.visa ? VISA_SOFT : CASH_SOFT);
        TextView badge = tv(c, payLabel, 11.5f, payFg, true);
        badge.setBackground(box(payBg, 8, 0, 0));
        badge.setPadding(dp(10), dp(3), dp(10), dp(3));
        bottom.addView(badge);
        inner.addView(bottom);
        if (o.isSplit()) {
            inner.addView(gap(c, 4));
            inner.addView(tv(c, "فيزا " + money(o.visaPart()) + " • كاش " + money(o.cashPart()),
                    11.2f, INFO, true));
        }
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
        head.addView(dot, new LinearLayout.LayoutParams(dp(9), dp(9)));
        head.addView(hgap(c, 8));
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

    /** GPU-accelerated progress bar animation using scaleX instead of layout weight changes. */
    static void animateProgress(final View fill, float from, float to, final boolean animate) {
        final float start = Math.max(0f, Math.min(1f, from));
        final float end = Math.max(0f, Math.min(1f, to));
        fill.animate().cancel();
        fill.setScaleX(animate ? start : end);
        final Runnable apply = new Runnable() {
            @Override
            public void run() {
                int w = fill.getWidth();
                boolean rtl = fill.getLayoutDirection() != View.LAYOUT_DIRECTION_LTR;
                fill.setPivotX(rtl ? w : 0f);
                if (!animate || Math.abs(end - start) < 0.005f) {
                    fill.setScaleX(end);
                    return;
                }
                fill.setScaleX(start);
                fill.animate().scaleX(end).setDuration(420L)
                        .setInterpolator(new DecelerateInterpolator(2f)).withLayer().start();
            }
        };
        if (fill.getWidth() > 0) {
            apply.run();
        } else {
            fill.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int left, int top, int right, int bottom,
                        int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    if (right - left > 0) {
                        v.removeOnLayoutChangeListener(this);
                        apply.run();
                    }
                }
            });
        }
    }

    /** Subtle scale pulse when a card or pill updates. */
    static void pulse(View v) {
        v.setScaleX(0.95f);
        v.setScaleY(0.95f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(220L)
                .setInterpolator(new DecelerateInterpolator()).withLayer().start();
    }

    /** Gentle entrance animation for newly drawn cards. */
    static void slideIn(View v, int delayMs) {
        v.setAlpha(0f);
        v.setTranslationY(dp(10));
        v.animate().alpha(1f).translationY(0f).setStartDelay(delayMs).setDuration(240L)
                .setInterpolator(new DecelerateInterpolator(1.8f)).withLayer().start();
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
                } else if ("share".equals(kind)) {
                    canvas.drawCircle(18f * s, 5.5f * s, 2.3f * s, paint);
                    canvas.drawCircle(6f * s, 12f * s, 2.3f * s, paint);
                    canvas.drawCircle(18f * s, 18.5f * s, 2.3f * s, paint);
                    p.moveTo(8.1f * s, 10.8f * s);
                    p.lineTo(15.9f * s, 6.7f * s);
                    p.moveTo(8.1f * s, 13.2f * s);
                    p.lineTo(15.9f * s, 17.3f * s);
                    canvas.drawPath(p, paint);
                } else if ("cash".equals(kind)) {
                    canvas.drawRoundRect(new RectF(3f * s, 8f * s, 19f * s, 18.5f * s),
                            2f * s, 2f * s, paint);
                    p.moveTo(6.5f * s, 8f * s);
                    p.lineTo(6.5f * s, 5.5f * s);
                    p.lineTo(21f * s, 5.5f * s);
                    p.lineTo(21f * s, 15f * s);
                    p.lineTo(19f * s, 15f * s);
                    canvas.drawPath(p, paint);
                    canvas.drawCircle(11f * s, 13.25f * s, 2.2f * s, paint);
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

    /** Converts Arabic-Indic and Persian digits to ASCII digits while preserving letters and symbols. */
    static String normalizeDigits(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch >= '٠' && ch <= '٩') {
                sb.append((char) ('0' + (ch - '٠')));
            } else if (ch >= '۰' && ch <= '۹') {
                sb.append((char) ('0' + (ch - '۰')));
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    static boolean isNegative(String raw) {
        if (raw == null) {
            return false;
        }
        String t = raw.trim();
        return t.startsWith("-") || t.startsWith("−");
    }

    static double parseNumber(String raw) {
        try {
            String c = cleanNumber(raw);
            if (c.length() == 0) {
                return 0;
            }
            double v = Double.parseDouble(c);
            return (Double.isNaN(v) || Double.isInfinite(v)) ? 0 : v;
        } catch (Exception e) {
            return 0;
        }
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

    static EditText input(Context c, String hint, int type, float textSp) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(INK);
        e.setTypeface(font(false));
        e.setFontFeatureSettings("tnum");
        e.setTextSize(textSp);
        e.setInputType(type);
        e.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        e.setTextDirection(View.TEXT_DIRECTION_RTL);
        e.setBackground(box(FIELD, 12, LINE, 1));
        e.setPadding(dp(12), dp(9), dp(12), dp(9));
        if ((type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0) {
            e.setSingleLine(true);
        }
        return e;
    }

    static FrameLayout iconBtn(Context c, String kind, int bg, int fg, int stroke,
                               int sizeDp, int iconDp, String desc) {
        FrameLayout btn = new FrameLayout(c);
        btn.setBackground(stroke > 0 ? ripple(bg, 11, stroke, 1) : ripple(bg, 11, 0, 0));
        btn.setClickable(true);
        if (desc != null) {
            btn.setContentDescription(desc);
        }
        View ic = icon(c, kind, fg, iconDp);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(iconDp), dp(iconDp));
        ip.gravity = Gravity.CENTER;
        btn.addView(ic, ip);
        btn.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return btn;
    }

    static LinearLayout metricPair(Context c, String l1, String v1, int c1,
                                   String l2, String v2, int c2) {
        LinearLayout r = row(c);
        r.addView(tile(c, l1, v1, c1), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(hgap(c, 6));
        r.addView(tile(c, l2, v2, c2), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return r;
    }

    static void addMetricGrid(Context c, LinearLayout parent, Db.Totals t) {
        parent.addView(metricPair(c, "كاش", money(t.cash), CASH, "فيزا", money(t.visa), VISA));
        parent.addView(gap(c, 6));
        parent.addView(metricPair(c, "المبيعات", money(t.sales), INK, "التوصيل", money(t.fee), GREEN));
    }

    static final int F_ALL = 0;
    static final int F_CASH = 1;
    static final int F_VISA = 2;
    static final int F_SPLIT = 3;
    static final int F_DISC = 4;
    static final int F_SHOP_BASE = 100;

    interface FilterListener {
        void onSelect(int filterId);
    }

    static boolean matchesFilter(Db.Order o, int filter) {
        if (filter == F_ALL) return true;
        if (filter >= F_SHOP_BASE) return o.shop == (filter - F_SHOP_BASE);
        if (filter == F_CASH) return o.payMode == Db.PAY_CASH || (!o.visa && o.payMode != Db.PAY_SPLIT);
        if (filter == F_VISA) return o.payMode == Db.PAY_VISA || o.visa;
        if (filter == F_SPLIT) return o.isSplit();
        if (filter == F_DISC) return o.discount > 0;
        return true;
    }

    static String filterLabel(int f) {
        if (f >= F_SHOP_BASE) return Db.name(f - F_SHOP_BASE);
        if (f == F_CASH) return "كاش";
        if (f == F_VISA) return "فيزا";
        if (f == F_SPLIT) return "مقسّم";
        if (f == F_DISC) return "بخصم";
        return "الكل";
    }

    static HorizontalScrollView buildFilterChips(Context c, Db db, List<Db.Order> orders,
                                                 int activeFilter, final FilterListener listener) {
        HorizontalScrollView hsv = new HorizontalScrollView(c);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = row(c);
        Set<Integer> shopIds = new LinkedHashSet<>();
        for (Db.Shop s : db.activeShops()) {
            shopIds.add(s.id);
        }
        for (Db.Order o : orders) {
            shopIds.add(o.shop);
        }
        List<Integer> ids = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        ids.add(F_ALL); labels.add("الكل"); colors.add(ACCENT);
        for (int sid : shopIds) {
            ids.add(F_SHOP_BASE + sid);
            labels.add(Db.name(sid));
            colors.add(shopColor(sid));
        }
        ids.add(F_CASH); labels.add("كاش"); colors.add(CASH);
        ids.add(F_VISA); labels.add("فيزا"); colors.add(VISA);
        ids.add(F_SPLIT); labels.add("مقسّم"); colors.add(INFO);
        ids.add(F_DISC); labels.add("بخصم"); colors.add(CASH);

        for (int i = 0; i < ids.size(); i++) {
            final int fid = ids.get(i);
            boolean on = activeFilter == fid;
            TextView ch = pill(c, labels.get(i), on ? colors.get(i) : PANEL, on ? ON_ACCENT : INK, 12f);
            if (!on) {
                ch.setBackground(ripple(CARD, 12, LINE, 1));
            }
            ch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (listener != null) {
                        listener.onSelect(fid);
                    }
                }
            });
            if (i > 0) {
                chipRow.addView(hgap(c, 6));
            }
            chipRow.addView(ch);
        }
        hsv.addView(chipRow);
        return hsv;
    }

    static final class OrderDraft {
        String invoice = "";
        double total;
        double discount;
        double fee;
        int payMode;
        double visaAmount;
        String note = "";
    }

    /** Validates an order form in one place so Quick-Add and FormActivity always stay identical. */
    static String validateOrder(String rawInv, String rawTotal, String rawDisc, String rawFee,
                                int payMode, String rawVisaPart, String rawNote, OrderDraft out) {
        String inv = normalizeDigits(rawInv == null ? "" : rawInv.trim());
        if (inv.length() == 0) {
            return "اكتب رقم الأوردر";
        }
        double amount = parseNumber(rawTotal);
        if (amount <= 0) {
            return "اكتب إجمالي الأوردر";
        }
        if (isNegative(rawDisc)) {
            return "قيمة الخصم مش ينفع تكون سالبة";
        }
        double disc = parseNumber(rawDisc);
        if (disc > amount) {
            return "الخصم مش ينفع يكون أكبر من إجمالي الأوردر";
        }
        if (isNegative(rawFee)) {
            return "قيمة التوصيل مش ينفع تكون سالبة";
        }
        double delivery = parseNumber(rawFee);
        double payable = Db.r2(Math.max(0, amount - disc));
        double visaAmt = 0;
        if (payMode == Db.PAY_SPLIT) {
            if (isNegative(rawVisaPart)) {
                return "قيمة الفيزا مش ينفع تكون سالبة";
            }
            visaAmt = Db.r2(parseNumber(rawVisaPart));
            if (visaAmt <= 0 || visaAmt >= payable) {
                return "في الدفع المقسّم لازم جزء الفيزا يكون أكبر من 0 وأقل من " + eg(payable);
            }
        }
        out.invoice = inv;
        out.total = amount;
        out.discount = disc;
        out.fee = delivery;
        out.payMode = payMode;
        out.visaAmount = visaAmt;
        out.note = rawNote == null ? "" : rawNote.trim();
        return null;
    }

    static String savedOrderToast(OrderDraft d, boolean dup) {
        if (dup) {
            return "نفس رقم الأوردر متسجل اليوم — راح لـ«المراجعة»";
        }
        double payable = Db.r2(d.total - d.discount);
        if (d.payMode == Db.PAY_SPLIT) {
            return "اتحفظ ✓ • مقسّم: فيزا " + money(d.visaAmount) + " + كاش " + money(payable - d.visaAmount);
        }
        if (d.discount > 0) {
            return "اتحفظ ✓ • العميل يدفع " + eg(payable) + " • بروموكود " + money(d.discount) + " يتسوّى بليل";
        }
        return "اتحفظ ✓";
    }

    /** Opens Android's share sheet (WhatsApp / any app) with zero extra permissions. */
    static void shareText(Context c, String chooserTitle, String text) {
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, text);
            c.startActivity(Intent.createChooser(send, chooserTitle));
        } catch (Throwable e) {
            toast(c, "مفيش تطبيق مشاركة متاح");
        }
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
                pill.setBackground(box(ACCENT_SOFT, 99, 0, 0));
            }
            View ic = icon(a, icons[i], active ? ACCENT : MUTED, 19);
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(19), dp(19));
            ip.gravity = Gravity.CENTER;
            pill.addView(ic, ip);
            item.addView(pill, new LinearLayout.LayoutParams(dp(48), dp(28)));

            item.addView(gap(a, 3));
            TextView tv = tv(a, labels[i], 11f, active ? ACCENT : MUTED, active);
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
