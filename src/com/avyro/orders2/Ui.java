package com.avyro.orders2;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DecimalFormat;
import java.util.List;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * One palette, one corner radius, one way to make a row. The screen is dark; the two restaurant
 * colours stay bright enough to read on it in daylight. Screen density is resolved once from the
 * application context, so sizes never depend on a Context being passed around.
 */
final class Ui {

    static final int BG = 0xFF0B0D12;
    static final int CARD = 0xFF151A22;
    static final int PANEL = 0xFF1B2130;
    static final int FIELD = 0xFF1B2130;
    static final int INK = 0xFFF2F4F7;
    static final int MUTED = 0xFF9AA3AF;
    static final int LINE = 0xFF232A35;
    static final int GREEN = 0xFF34D399;
    static final int PURPLE = 0xFFA78BFA;
    static final int GREEN_SOFT = 0xFF102A21;
    static final int DANGER = 0xFFF87171;
    static final int DANGER_SOFT = 0xFF2B1618;
    static final int WARN = 0xFFFBBF24;
    static final int WARN_SOFT = 0xFF2A2113;
    static final int INFO = 0xFF60A5FA;
    /** Visa only: a colour nothing else in the app uses. */
    static final int VISA = 0xFF22D3EE;
    static final int VISA_SOFT = 0xFF0E2E36;
    /** Cash only, the counterpart of VISA. */
    static final int CASH = 0xFFFB923C;
    static final int CASH_SOFT = 0xFF2A1A0E;
    /** Text drawn on top of a bright accent fill. */
    static final int ON_ACCENT = 0xFF08130E;

    private static float density = 3f;
    private static Ringtone playing;
    private static MediaPlayer tone;

    private Ui() {
    }

    /** Called once, from the Application, before any screen is built. */
    static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
    }

    static int dp(float v) {
        return Math.round(v * density);
    }

    /** Benino and The Bun each have one colour, used everywhere they appear. */
    static int shopColor(int shop) {
        return shop == Db.SHOP_Z ? PURPLE : GREEN;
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

    static TextView tv(Context c, String text, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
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
        l.setBackground(box(CARD, 18, LINE, 1));
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        return l;
    }

    static TextView button(Context c, String text, int bg, int fg, float sp) {
        TextView t = tv(c, text, sp, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(box(bg, 14, 0, 0));
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        t.setClickable(true);
        return t;
    }

    static TextView pill(Context c, String text, int bg, int fg, float sp) {
        TextView t = tv(c, text, sp, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(box(bg, 12, 0, 0));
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
        LinearLayout card = card(c);
        LinearLayout head = row(c);
        head.addView(tv(c, Db.name(o.shop) + " • " + o.invoice, 14f, shopColor(o.shop), true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(tv(c, eg(o.total), 14f, INK, true));
        card.addView(head);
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
        bottom.addView(tv(c, sub.toString(), 11f, MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (o.visa) {
            TextView badge = tv(c, "فيزا", 13f, VISA, true);
            badge.setBackground(box(VISA_SOFT, 8, 0, 0));
            badge.setPadding(dp(10), dp(3), dp(10), dp(3));
            bottom.addView(badge);
        } else {
            TextView cash = tv(c, "كاش", 12f, CASH, true);
            cash.setBackground(box(CASH_SOFT, 8, 0, 0));
            cash.setPadding(dp(10), dp(3), dp(10), dp(3));
            bottom.addView(cash);
        }
        card.addView(bottom);
        return card;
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
        View dot = new View(c);
        dot.setBackground(box(shopColor(shop), 6, 0, 0));
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(10), dp(10));
        dotParams.setMargins(0, 0, dp(8), 0);
        head.addView(dot, dotParams);
        head.addView(tv(c, Db.name(shop), 15f, shopColor(shop), true),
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
        AlertDialog.Builder b = new AlertDialog.Builder(c);
        b.setTitle(title);
        return b;
    }

    static void toast(Context c, String s) {
        android.widget.Toast.makeText(c, s, android.widget.Toast.LENGTH_SHORT).show();
    }
}
