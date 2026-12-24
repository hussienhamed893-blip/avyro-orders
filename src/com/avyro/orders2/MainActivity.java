package com.avyro.orders2;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The home screen: calm summary with cash/visa split bar, animated totals, rich empty state,
 * quick-add modal bottom sheet, and open-shift orders sheet with instant filters.
 */
public class MainActivity extends Activity {

    private static final long HOUR = 3600000L;
    private static final long IDLE = 4 * HOUR;
    private static final long LATE = 2 * HOUR;

    private Db db;
    private FrameLayout outer;
    private LinearLayout shell;
    private ScrollView scroll;
    private LinearLayout root;
    private LinearLayout bottomDock;
    private String notice;

    private double lastHeroValue = -1;
    private float lastGoalProgress = -1f;
    private boolean pulseNextShop;
    private int lastToggledShop = -1;

    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable clock = new Runnable() {
        @Override
        public void run() {
            render(false);
            tick.postDelayed(this, 30000L);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String last = Crash.pending(this);
        if (last != null) {
            Crash.clear(this);
            startActivity(new Intent(this, CrashActivity.class).putExtra("text", last));
            finish();
            return;
        }
        try {
            Ui.styleActivity(this);
            db = Db.get(this);
            int released = db.releaseFalseDuplicates();
            if (released > 0) {
                notice = "رجّعت " + released + " أوردر من «المراجعة» — كانوا نفس الرقم بس في يوم تاني.";
            }

            outer = new FrameLayout(this);
            outer.setBackgroundColor(Ui.BG);

            shell = Ui.column(this);
            shell.setBackgroundColor(Ui.BG);

            scroll = new ScrollView(this);
            scroll.setVerticalScrollBarEnabled(false);
            root = Ui.column(this);
            root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(18));
            scroll.addView(root);
            shell.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            bottomDock = Ui.column(this);
            shell.addView(bottomDock, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            outer.addView(shell);
            setContentView(outer);
        } catch (Throwable error) {
            Crash.report(this, error, false);
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            Ui.styleActivity(this);
            if (outer != null) {
                outer.setBackgroundColor(Ui.BG);
            }
            if (shell != null) {
                shell.setBackgroundColor(Ui.BG);
            }
            render(true);
        } catch (Throwable error) {
            Crash.report(this, error, false);
            return;
        }
        tick.removeCallbacks(clock);
        tick.postDelayed(clock, 30000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        tick.removeCallbacks(clock);
    }

    private void render(boolean animate) {
        autoClose();
        Db.ShiftRow shift = db.openShift();
        Db.Totals b = new Db.Totals();
        Db.Totals z = new Db.Totals();
        Db.Totals all = new Db.Totals();
        if (shift != null) {
            for (Db.Order o : db.ordersOfShift(shift.id, Db.NEW)) {
                (o.shop == Db.SHOP_B ? b : z).add(o);
                all.add(o);
            }
        }
        b.finish();
        z.finish();
        all.finish();

        root.removeAllViews();
        header(shift);
        if (notice != null) {
            noticeCard(notice);
        }
        root.addView(Ui.gap(this, 12));
        shiftBar(shift, all);
        root.addView(Ui.gap(this, 10));
        liveTrackCard();
        shiftBanner(shift, all);

        if (shift == null) {
            root.addView(Ui.gap(this, 12));
            emptyShiftState();
            lastHeroValue = 0;
            lastGoalProgress = 0f;
        } else {
            root.addView(Ui.gap(this, 12));
            heroCard(b, z, all, shift, animate);
            root.addView(Ui.gap(this, 14));
            shopsHeader(shift, all.n);
            root.addView(Ui.gap(this, 10));
            shopCard(Db.name(Db.SHOP_B), b, shift, Db.SHOP_B);
            root.addView(Ui.gap(this, 10));
            shopCard(Db.name(Db.SHOP_Z), z, shift, Db.SHOP_Z);
        }

        pulseNextShop = false;
        lastToggledShop = -1;
        renderBottomDock(db.pendingCount());
    }

    private void header(Db.ShiftRow shift) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout col = Ui.column(this);
        col.addView(Ui.tv(this, "الأوردرات", 22f, Ui.INK, true));
        String day = shift != null ? shift.day : Shift.today();
        col.addView(Ui.tv(this, Shift.label(day) + " • محفوظ محلياً", 12f, Ui.MUTED, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout searchBtn = new FrameLayout(this);
        searchBtn.setBackground(Ui.ripple(Ui.CARD, 13, Ui.LINE, 1));
        searchBtn.setClickable(true);
        searchBtn.setContentDescription("بحث");
        View mag = Ui.icon(this, "search", Ui.MUTED, 18);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(Ui.dp(18), Ui.dp(18));
        mp.gravity = Gravity.CENTER;
        searchBtn.addView(mag, mp);
        searchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SearchActivity.class));
            }
        });
        row.addView(searchBtn, new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40)));
        row.addView(Ui.hgap(this, 6));

        FrameLayout settingsBtn = new FrameLayout(this);
        settingsBtn.setBackground(Ui.ripple(Ui.CARD, 13, Ui.LINE, 1));
        settingsBtn.setClickable(true);
        settingsBtn.setContentDescription("الإعدادات");
        View gear = Ui.icon(this, "settings", Ui.MUTED, 19);
        FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(Ui.dp(19), Ui.dp(19));
        gp.gravity = Gravity.CENTER;
        settingsBtn.addView(gear, gp);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        row.addView(settingsBtn, new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40)));
        root.addView(row);
    }

    /** Compact live GPS odometer, speed, and oil reminder card linking straight to TrackActivity. */
    private void liveTrackCard() {
        Db.TripStats st = db.tripStatsOn(Shift.today());
        boolean on = TrackService.running;
        double totalKm = db.totalKmAllTime();
        boolean oilEnabled = Prefs.oilEnabled(this);
        double oilRem = Db.r2(Prefs.oilIntervalKm(this) - Math.max(0, totalKm - Prefs.oilStartTotalKm(this)));
        boolean oilSoon = oilEnabled && oilRem <= 150 && totalKm > 0;

        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.ripple(Ui.CARD, 16, oilSoon ? Ui.WARN : Ui.LINE, 1));
        card.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setClickable(true);

        FrameLayout icBox = new FrameLayout(this);
        icBox.setBackground(Ui.box(on ? Ui.GREEN_SOFT : Ui.PANEL, 10, 0, 0));
        View ic = Ui.icon(this, "map", on ? Ui.GREEN : Ui.MUTED, 18);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(Ui.dp(18), Ui.dp(18));
        ip.gravity = Gravity.CENTER;
        icBox.addView(ic, ip);
        card.addView(icBox, new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(34)));
        card.addView(Ui.hgap(this, 10));

        LinearLayout mid = Ui.column(this);
        String top = Geo.fmtKm(st.km) + " اليوم"
                + (st.maxSpd > 0 ? " • قصوى " + Math.round(st.maxSpd) + " كم/س" : "");
        mid.addView(Ui.tv(this, top, 12.5f, Ui.INK, true));
        String sub = oilSoon
                ? (oilRem <= 0 ? "ميعاد غيار الزيت الآن!" : "باقي " + Geo.fmtKm(oilRem) + " على الزيت")
                : (on ? "التتبع شغال • " + Geo.fmtSpeed(TrackService.liveSpeedKmh)
                : "اضغط لفتح الخريطة وتتبع السرعة");
        mid.addView(Ui.tv(this, sub, 11.5f, oilSoon ? Ui.WARN : (on ? Ui.GREEN : Ui.MUTED), oilSoon));
        card.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pill = Ui.tv(this, on ? "لايف ●" : "الخريطة", 11.5f, on ? Ui.GREEN : Ui.INFO, true);
        pill.setBackground(Ui.box(on ? Ui.GREEN_SOFT : Ui.PANEL, 99, 0, 0));
        pill.setPadding(Ui.dp(9), Ui.dp(4), Ui.dp(9), Ui.dp(4));
        card.addView(pill);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, TrackActivity.class));
            }
        });
        root.addView(card);
    }

    private void noticeCard(String text) {
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.ripple(Ui.GREEN_SOFT, 16, 0, 0));
        card.setPadding(Ui.dp(14), Ui.dp(11), Ui.dp(14), Ui.dp(11));
        card.addView(Ui.tv(this, text, 12.5f, Ui.GREEN, true));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                notice = null;
                render(false);
            }
        });
        root.addView(Ui.gap(this, 10));
        root.addView(card);
        Ui.slideIn(card, 0);
    }

    private void shiftBar(final Db.ShiftRow shift, Db.Totals all) {
        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.box(Ui.CARD, 16, Ui.LINE, 1));
        bar.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        bar.setGravity(Gravity.CENTER_VERTICAL);

        View dot = new View(this);
        dot.setBackground(Ui.box(shift != null ? Ui.GREEN : Ui.MUTED, 99, 0, 0));
        LinearLayout.LayoutParams dpDot = new LinearLayout.LayoutParams(Ui.dp(9), Ui.dp(9));
        dpDot.setMargins(0, 0, Ui.dp(8), 0);
        bar.addView(dot, dpDot);

        String label = shift != null
                ? "شفت مفتوح • من " + Shift.time(shift.started)
                : "لا يوجد شفت مفتوح";
        bar.addView(Ui.tv(this, label, 12.5f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (shift != null) {
            TextView close = Ui.pill(this, "تقفيل الشفت", Ui.DANGER_SOFT, Ui.DANGER, 12f);
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askClose(shift);
                }
            });
            bar.addView(close);
        } else {
            TextView open = Ui.pill(this, "فتح يدوي", Ui.PANEL, Ui.MUTED, 11.5f);
            open.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askOpen();
                }
            });
            bar.addView(open);
        }
        root.addView(bar);
    }

    /** Welcoming empty state without duplicating the primary + أوردر جديد button. */
    private void emptyShiftState() {
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.CARD, 24, Ui.LINE, 1));
        card.setPadding(Ui.dp(20), Ui.dp(22), Ui.dp(20), Ui.dp(20));
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(Ui.box(Ui.GREEN_SOFT, 20, 0, 0));
        View ic = Ui.icon(this, "home", Ui.GREEN, 26);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(Ui.dp(26), Ui.dp(26));
        ip.gravity = Gravity.CENTER;
        badge.addView(ic, ip);
        card.addView(badge, new LinearLayout.LayoutParams(Ui.dp(54), Ui.dp(54)));

        card.addView(Ui.gap(this, 12));
        TextView title = Ui.tv(this, "جاهز لشفت جديد", 19f, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        card.addView(title);
        card.addView(Ui.gap(this, 6));
        TextView sub = Ui.tv(this, "أول ما تضغط «أوردر جديد» بالأسفل، التطبيق هيفتح شفت ويبدأ التتبع لوحده تلقائي.",
                12.5f, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        card.addView(sub);
        root.addView(card);
        Ui.slideIn(card, 0);

        final Db.Closing last = db.lastClosing();
        if (last != null) {
            root.addView(Ui.gap(this, 12));
            LinearLayout prev = Ui.card(this);
            prev.setBackground(Ui.ripple(Ui.CARD, 20, Ui.LINE, 1));
            prev.setClickable(true);
            LinearLayout head = Ui.row(this);
            head.addView(Ui.tv(this, "آخر تقفيلة محفوظة", 12f, Ui.MUTED, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(Ui.tv(this, Shift.label(last.day), 12f, Ui.GREEN, true));
            prev.addView(head);
            prev.addView(Ui.gap(this, 8));
            LinearLayout pair = Ui.row(this);
            pair.addView(Ui.tile(this, "الأوردرات", last.n + " أوردر", Ui.INK),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            pair.addView(Ui.hgap(this, 6));
            pair.addView(Ui.tile(this, "التوصيل", Ui.eg(last.fee), Ui.GREEN),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            prev.addView(pair);
            prev.addView(Ui.gap(this, 6));
            LinearLayout pair2 = Ui.row(this);
            pair2.addView(Ui.tile(this, "كاش", Ui.money(last.cash), Ui.CASH),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            pair2.addView(Ui.hgap(this, 6));
            pair2.addView(Ui.tile(this, "فيزا", Ui.money(last.visa), Ui.VISA),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            prev.addView(pair2);
            prev.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(MainActivity.this, DayActivity.class);
                    i.putExtra("day", last.day);
                    startActivity(i);
                }
            });
            root.addView(prev);
            Ui.slideIn(prev, 60);
        }

        int streak = db.streak(Prefs.target(this));
        if (streak >= 2) {
            root.addView(Ui.gap(this, 12));
            LinearLayout st = Ui.card(this);
            st.setBackground(Ui.box(Ui.GREEN_SOFT, 18, 0, 0));
            TextView stText = Ui.tv(this, streak + " أيام متتالية حققت فيها هدف الشفت", 13f, Ui.GREEN, true);
            stText.setGravity(Gravity.CENTER);
            st.addView(stText);
            root.addView(st);
            Ui.slideIn(st, 100);
        }
    }

    /** Calm in-app reminder after an hour without orders, without requesting notification permission. */
    private void shiftBanner(final Db.ShiftRow shift, Db.Totals all) {
        if (shift == null || all.n == 0) {
            return;
        }
        long base = Math.max(Math.max(db.lastOrderTs(shift.id), shift.started), shift.keep);
        long idle = System.currentTimeMillis() - base;
        if (idle < HOUR) {
            return;
        }
        boolean late = idle >= LATE || !shift.day.equals(Shift.today());
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.WARN_SOFT, 18, 0, 0));
        card.addView(Ui.tv(this, late ? "الشفت لسه مفتوح ومحتاج تقفيلة" : "مفيش أوردر من ساعة", 13f, Ui.WARN, true));
        long hCount = idle / HOUR;
        String hours = hCount <= 1 ? "ساعة"
                : (hCount == 2 ? "ساعتين"
                : (hCount <= 10 ? hCount + " ساعات" : hCount + " ساعة"));
        card.addView(Ui.tv(this, "آخر أوردر كان من " + hours + " — الأرقام لسه متسجلة على الشفت.", 12f, Ui.WARN, false));
        card.addView(Ui.gap(this, 10));
        LinearLayout actions = Ui.row(this);
        if (late) {
            TextView close = Ui.button(this, "تقفيل الشفت", Ui.DANGER, Ui.ON_ACCENT, 13f);
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askClose(shift);
                }
            });
            actions.addView(close, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            actions.addView(Ui.hgap(this, 8));
        }
        TextView keep = Ui.button(this, "لسه في الشفت", Ui.CARD, Ui.INK, 13f);
        keep.setBackground(Ui.ripple(Ui.CARD, 14, Ui.LINE, 1));
        keep.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                db.keepAlive(shift.id);
                render(false);
            }
        });
        actions.addView(keep, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(actions);
        root.addView(Ui.gap(this, 10));
        root.addView(card);
    }

    private void heroCard(Db.Totals b, Db.Totals z, Db.Totals all, final Db.ShiftRow shift, boolean animate) {
        double owed = 0;
        if (!shift.paid(Db.SHOP_B)) {
            owed += b.net;
        }
        if (!shift.paid(Db.SHOP_Z)) {
            owed += z.net;
        }
        double mainValue = Db.r2(owed);

        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.CARD, 22, Ui.LINE, 1));
        card.setPadding(Ui.dp(16), Ui.dp(15), Ui.dp(16), Ui.dp(15));

        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.TOP);
        LinearLayout leftCol = Ui.column(this);
        leftCol.addView(Ui.tv(this, "المتبقي عليك للمطاعم", 12f, Ui.MUTED, true));
        TextView big = Ui.tv(this, Ui.eg(mainValue), 27f, mainValue > 0 ? Ui.INK : Ui.GREEN, true);
        leftCol.addView(big);
        top.addView(leftCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView feeChip = Ui.pill(this, Ui.eg(all.fee) + " توصيل", Ui.GREEN_SOFT, Ui.GREEN, 12f);
        feeChip.setClickable(false);
        top.addView(feeChip);
        card.addView(top);

        if (animate && lastHeroValue >= 0) {
            Ui.animateMoney(big, lastHeroValue, mainValue);
        }
        lastHeroValue = mainValue;

        card.addView(Ui.gap(this, 12));

        LinearLayout pair = Ui.row(this);
        pair.addView(summaryTile("الكاش", Ui.eg(all.cash), Ui.CASH),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pair.addView(Ui.hgap(this, 8));
        pair.addView(summaryTile("الفيزا", Ui.eg(all.visa), Ui.VISA),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(pair);

        // Cash vs Visa visual split bar
        double cashPos = Math.max(0, all.cash);
        double visaPos = Math.max(0, all.visa);
        double mixTotal = cashPos + visaPos;
        if (mixTotal > 0) {
            int cashPct = (int) Math.round((cashPos * 100.0) / mixTotal);
            int visaPct = 100 - cashPct;
            card.addView(Ui.gap(this, 10));
            LinearLayout mixLabels = Ui.row(this);
            mixLabels.addView(Ui.tv(this, "كاش " + cashPct + "%", 11.5f, Ui.CASH, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            mixLabels.addView(Ui.tv(this, "فيزا " + visaPct + "%", 11.5f, Ui.VISA, true));
            card.addView(mixLabels);
            card.addView(Ui.gap(this, 5));

            LinearLayout mixBar = Ui.row(this);
            mixBar.setBackground(Ui.box(Ui.PANEL, 99, 0, 0));
            if (cashPos > 0) {
                View cSeg = new View(this);
                cSeg.setBackground(Ui.box(Ui.CASH, 99, 0, 0));
                mixBar.addView(cSeg, new LinearLayout.LayoutParams(0, Ui.dp(6), (float) cashPos));
            }
            if (cashPos > 0 && visaPos > 0) {
                mixBar.addView(Ui.hgap(this, 3));
            }
            if (visaPos > 0) {
                View vSeg = new View(this);
                vSeg.setBackground(Ui.box(Ui.VISA, 99, 0, 0));
                mixBar.addView(vSeg, new LinearLayout.LayoutParams(0, Ui.dp(6), (float) visaPos));
            }
            card.addView(mixBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(6)));
        }

        if (Prefs.counts(this)) {
            card.addView(Ui.gap(this, 10));
            card.addView(Ui.divider(this));
            card.addView(Ui.gap(this, 4));
            card.addView(Ui.line(this, "إجمالي المبيعات", Ui.eg(all.sales), Ui.MUTED, Ui.INK, false));
            card.addView(Ui.line(this, "صافي الشفت", Ui.eg(all.net), Ui.MUTED, Ui.INK, false));
            card.addView(Ui.line(this, "عدد الأوردرات", String.valueOf(all.n), Ui.MUTED, Ui.INK, true));
        }

        // Integrated shift challenge bar with smooth animation
        int target = Prefs.target(this);
        int pct = Math.min(100, target <= 0 ? 0 : Math.round((all.n * 100f) / target));
        int rem = Math.max(0, target - all.n);
        float done = Math.min(1f, target <= 0 ? 0f : (float) all.n / target);

        card.addView(Ui.gap(this, 12));
        LinearLayout goalHead = Ui.row(this);
        goalHead.addView(Ui.tv(this, "هدف الشفت • " + all.n + " من " + target, 12f, Ui.MUTED, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String rightText = rem == 0 ? pct + "% ✓" : pct + "% (فاضل " + rem + ")";
        goalHead.addView(Ui.tv(this, rightText, 12f, rem == 0 ? Ui.GREEN : Ui.INFO, true));
        card.addView(goalHead);
        card.addView(Ui.gap(this, 6));

        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.box(Ui.PANEL, 99, 0, 0));
        View fill = new View(this);
        fill.setBackground(Ui.box(all.n >= target ? Ui.GREEN : Ui.INFO, 99, 0, 0));
        View empty = new View(this);
        float initial = (animate && lastGoalProgress >= 0f) ? lastGoalProgress : done;
        bar.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(7), Math.max(0f, initial)));
        bar.addView(empty, new LinearLayout.LayoutParams(0, Ui.dp(7), Math.max(0f, 1f - initial)));
        card.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(7)));

        if (animate && lastGoalProgress >= 0f) {
            Ui.animateBar(fill, empty, lastGoalProgress, done);
        }
        lastGoalProgress = done;

        int streak = db.streak(target);
        if (streak >= 2) {
            TextView s = Ui.tv(this, streak + " أيام متتالية حققت الهدف", 12f, Ui.MUTED, false);
            s.setPadding(0, Ui.dp(6), 0, 0);
            card.addView(s);
        }

        root.addView(card);
    }

    private LinearLayout summaryTile(String label, String value, int valueColor) {
        LinearLayout box = Ui.column(this);
        box.setBackground(Ui.box(Ui.PANEL, 14, 0, 0));
        box.setPadding(Ui.dp(12), Ui.dp(9), Ui.dp(12), Ui.dp(9));
        box.addView(Ui.tv(this, label, 12f, Ui.MUTED, false));
        box.addView(Ui.tv(this, value, 16f, valueColor, true));
        return box;
    }

    private void shopsHeader(final Db.ShiftRow shift, int totalCount) {
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(2), 0, Ui.dp(2), 0);
        head.addView(Ui.tv(this, "المطاعم", 13.5f, Ui.MUTED, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (totalCount > 0) {
            LinearLayout allOrdersBtn = Ui.row(this);
            allOrdersBtn.setBackground(Ui.ripple(Ui.PANEL, 12, 0, 0));
            allOrdersBtn.setPadding(Ui.dp(10), Ui.dp(6), Ui.dp(10), Ui.dp(6));
            allOrdersBtn.setGravity(Gravity.CENTER_VERTICAL);
            allOrdersBtn.setClickable(true);
            allOrdersBtn.addView(Ui.icon(this, "list", Ui.INK, 14));
            allOrdersBtn.addView(Ui.hgap(this, 5));
            allOrdersBtn.addView(Ui.tv(this, "أوردرات الشفت (" + totalCount + ")", 11.5f, Ui.INK, true));
            allOrdersBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showShiftOrdersSheet(shift, -1);
                }
            });
            head.addView(allOrdersBtn);
            head.addView(Ui.hgap(this, 6));
        }

        boolean expanded = Prefs.counts(this);
        TextView toggle = Ui.pill(this, expanded ? "ملخص" : "تفاصيل", Ui.PANEL, Ui.INK, 11.5f);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setCounts(MainActivity.this, !Prefs.counts(MainActivity.this));
                render(false);
            }
        });
        head.addView(toggle);
        root.addView(head);
    }

    private void shopCard(String name, Db.Totals t, final Db.ShiftRow shift, final int shop) {
        boolean paid = shift.paid(shop);
        int accent = Ui.shopColor(shop);
        int soft = Ui.shopSoft(shop);

        LinearLayout wrap = Ui.row(this);
        wrap.setBackground(Ui.box(Ui.CARD, 20, Ui.LINE, 1));
        wrap.setClipToOutline(true);

        View stripe = new View(this);
        stripe.setBackgroundColor(paid ? Ui.GREEN : accent);
        wrap.addView(stripe, new LinearLayout.LayoutParams(Ui.dp(5), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout inner = Ui.column(this);
        inner.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));

        // Header (clickable to open this shop's orders bottom sheet)
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(Ui.ripple(0x00000000, 12, 0, 0));
        head.setClickable(t.n > 0);

        LinearLayout nameCol = Ui.column(this);
        LinearLayout titleRow = Ui.row(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(Ui.tv(this, name, 15.5f, Ui.INK, true));
        titleRow.addView(Ui.hgap(this, 6));
        TextView countChip = Ui.tv(this, t.n + (t.n > 0 ? " ▾" : ""), 12f,
                t.n > 0 ? accent : Ui.MUTED, true);
        countChip.setBackground(Ui.box(t.n > 0 ? soft : Ui.PANEL, 99, 0, 0));
        countChip.setPadding(Ui.dp(9), Ui.dp(2), Ui.dp(9), Ui.dp(2));
        titleRow.addView(countChip);
        nameCol.addView(titleRow);
        nameCol.addView(Ui.tv(this, t.n > 0 ? "اضغط لعرض أوردرات المطعم" : "المستحق للمطعم",
                11.5f, Ui.MUTED, false));
        head.addView(nameCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout moneyCol = Ui.column(this);
        moneyCol.setGravity(Gravity.LEFT);
        TextView amt = Ui.tv(this, Ui.eg(t.net), 19f, paid ? Ui.MUTED : (t.net > 0 ? accent : Ui.MUTED), true);
        amt.setGravity(Gravity.LEFT);
        if (paid) {
            amt.setPaintFlags(amt.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }
        moneyCol.addView(amt);
        if (paid) {
            TextView pBadge = Ui.tv(this, "مدفوع ✓", 12f, Ui.GREEN, true);
            pBadge.setGravity(Gravity.LEFT);
            moneyCol.addView(pBadge);
        }
        head.addView(moneyCol);

        if (t.n > 0) {
            head.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showShiftOrdersSheet(shift, shop);
                }
            });
        }
        inner.addView(head);

        inner.addView(Ui.gap(this, 10));

        // 2x2 metric grid
        LinearLayout r1 = Ui.row(this);
        r1.addView(Ui.tile(this, "كاش", Ui.money(t.cash), Ui.CASH),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r1.addView(Ui.hgap(this, 6));
        r1.addView(Ui.tile(this, "فيزا", Ui.money(t.visa), Ui.VISA),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        inner.addView(r1);
        inner.addView(Ui.gap(this, 6));

        LinearLayout r2 = Ui.row(this);
        r2.addView(Ui.tile(this, "المبيعات", Ui.money(t.sales), Ui.INK),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r2.addView(Ui.hgap(this, 6));
        r2.addView(Ui.tile(this, "التوصيل", Ui.money(t.fee), Ui.GREEN),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        inner.addView(r2);

        inner.addView(Ui.gap(this, 10));
        LinearLayout foot = Ui.row(this);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.addView(Ui.tv(this, paid ? "تمت التسوية بالكامل" : "جاهز للتسليم", 12f, Ui.MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pay = Ui.pill(this,
                paid ? "إلغاء الدفع" : "تسجيل الدفع",
                paid ? Ui.PANEL : soft,
                paid ? Ui.MUTED : accent,
                12f);
        pay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                db.setPaid(shift.id, shop, !shift.paid(shop));
                pulseNextShop = true;
                lastToggledShop = shop;
                render(true);
            }
        });
        foot.addView(pay);
        inner.addView(foot);

        wrap.addView(inner, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(wrap);

        if (pulseNextShop && lastToggledShop == shop) {
            Ui.pulse(wrap);
        }
    }

    /** Bottom sheet showing orders in the currently open shift with quick filter chips. */
    private void showShiftOrdersSheet(final Db.ShiftRow shift, final int initialShop) {
        final LinearLayout content = Ui.column(this);
        final Dialog[] ref = new Dialog[1];
        final int[] filter = {initialShop == Db.SHOP_B ? 1 : (initialShop == Db.SHOP_Z ? 2 : 0)};

        final Runnable[] redraw = new Runnable[1];
        redraw[0] = new Runnable() {
            @Override
            public void run() {
                content.removeAllViews();
                List<Db.Order> raw = db.ordersOfShift(shift.id, Db.NEW);
                List<Db.Order> shown = new ArrayList<>();
                for (Db.Order o : raw) {
                    if (filter[0] == 0) shown.add(o);
                    else if (filter[0] == 1 && o.shop == Db.SHOP_B) shown.add(o);
                    else if (filter[0] == 2 && o.shop == Db.SHOP_Z) shown.add(o);
                    else if (filter[0] == 3 && !o.visa) shown.add(o);
                    else if (filter[0] == 4 && o.visa) shown.add(o);
                }

                LinearLayout head = Ui.row(MainActivity.this);
                head.setGravity(Gravity.CENTER_VERTICAL);
                head.addView(Ui.tv(MainActivity.this,
                        "أوردرات الشفت (" + shown.size() + ")", 17f, Ui.INK, true),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                FrameLayout closeBtn = new FrameLayout(MainActivity.this);
                closeBtn.setBackground(Ui.ripple(Ui.PANEL, 12, 0, 0));
                closeBtn.setClickable(true);
                View xIc = Ui.icon(MainActivity.this, "close", Ui.MUTED, 16);
                FrameLayout.LayoutParams xp = new FrameLayout.LayoutParams(Ui.dp(16), Ui.dp(16));
                xp.gravity = Gravity.CENTER;
                closeBtn.addView(xIc, xp);
                closeBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (ref[0] != null) ref[0].dismiss();
                    }
                });
                head.addView(closeBtn, new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(34)));
                content.addView(head);
                content.addView(Ui.gap(MainActivity.this, 10));

                // Quick filter chips
                HorizontalScrollView hsv = new HorizontalScrollView(MainActivity.this);
                hsv.setHorizontalScrollBarEnabled(false);
                LinearLayout chipRow = Ui.row(MainActivity.this);
                String[] labels = {"الكل", Db.name(Db.SHOP_B), Db.name(Db.SHOP_Z), "كاش", "فيزا"};
                int[] colors = {Ui.GREEN, Ui.GREEN, Ui.PURPLE, Ui.CASH, Ui.VISA};
                for (int i = 0; i < labels.length; i++) {
                    final int idx = i;
                    boolean on = filter[0] == idx;
                    TextView ch = Ui.pill(MainActivity.this, labels[i],
                            on ? colors[i] : Ui.PANEL, on ? Ui.ON_ACCENT : Ui.INK, 12f);
                    ch.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            filter[0] = idx;
                            redraw[0].run();
                        }
                    });
                    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (i > 0) cp.setMargins(0, 0, Ui.dp(6), 0);
                    chipRow.addView(ch, cp);
                }
                hsv.addView(chipRow);
                content.addView(hsv);
                content.addView(Ui.gap(MainActivity.this, 10));

                ScrollView listScroll = new ScrollView(MainActivity.this);
                listScroll.setVerticalScrollBarEnabled(false);
                LinearLayout list = Ui.column(MainActivity.this);
                if (shown.isEmpty()) {
                    list.addView(Ui.tv(MainActivity.this, "مفيش أوردرات في الفلتر ده", 13f, Ui.MUTED, false));
                } else {
                    for (final Db.Order o : shown) {
                        LinearLayout oc = Ui.orderCard(MainActivity.this, o, false);
                        oc.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                if (ref[0] != null) ref[0].dismiss();
                                Intent i = new Intent(MainActivity.this, FormActivity.class);
                                i.putExtra("orderId", o.id);
                                startActivity(i);
                            }
                        });
                        oc.setOnLongClickListener(new View.OnLongClickListener() {
                            @Override
                            public boolean onLongClick(View v) {
                                askDeleteFromSheet(o, redraw[0]);
                                return true;
                            }
                        });
                        list.addView(oc);
                        list.addView(Ui.gap(MainActivity.this, 8));
                    }
                }
                listScroll.addView(list);
                int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.56f);
                content.addView(listScroll, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Math.min(maxH, Ui.dp(shown.size() * 88 + 40))));
            }
        };

        redraw[0].run();
        ref[0] = Ui.sheet(this, content, false);
        ref[0].show();
    }

    private void askDeleteFromSheet(final Db.Order o, final Runnable onDone) {
        AlertDialog.Builder b = Ui.dialog(this, "تمسح الأوردر " + o.invoice + "؟");
        b.setMessage(Db.name(o.shop) + " • " + Ui.eg(o.total));
        b.setPositiveButton("امسح", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                db.deleteOrder(o.id);
                onDone.run();
                render(true);
                Ui.snack(outer, MainActivity.this, "اتمسح أوردر " + o.invoice, "تراجع", new Runnable() {
                    @Override
                    public void run() {
                        db.restoreOrder(o);
                        render(true);
                    }
                });
            }
        });
        b.setNegativeButton("لأ", null);
        b.show();
    }

    /** Fast 1-handed modal bottom sheet to add an order in seconds right over Home. */
    private void showQuickAddSheet() {
        final int[] shop = {Prefs.shop(this)};
        final int[] zone = {-1};
        final boolean[] visa = {false};

        LinearLayout content = Ui.column(this);
        final Dialog[] ref = new Dialog[1];

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "إضافة سريعة", 18f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Expand button to open full FormActivity page
        FrameLayout expandBtn = new FrameLayout(this);
        expandBtn.setBackground(Ui.ripple(Ui.PANEL, 11, 0, 0));
        expandBtn.setClickable(true);
        expandBtn.setContentDescription("فتح الشاشة الكاملة");
        View exIc = Ui.icon(this, "expand", Ui.MUTED, 16);
        FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(Ui.dp(16), Ui.dp(16));
        ep.gravity = Gravity.CENTER;
        expandBtn.addView(exIc, ep);
        expandBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (ref[0] != null) ref[0].dismiss();
                startActivity(new Intent(MainActivity.this, FormActivity.class));
            }
        });
        head.addView(expandBtn, new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(34)));
        head.addView(Ui.hgap(this, 6));

        FrameLayout closeBtn = new FrameLayout(this);
        closeBtn.setBackground(Ui.ripple(Ui.PANEL, 11, 0, 0));
        closeBtn.setClickable(true);
        View clIc = Ui.icon(this, "close", Ui.MUTED, 16);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(Ui.dp(16), Ui.dp(16));
        cp.gravity = Gravity.CENTER;
        closeBtn.addView(clIc, cp);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (ref[0] != null) ref[0].dismiss();
            }
        });
        head.addView(closeBtn, new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(34)));
        content.addView(head);
        content.addView(Ui.gap(this, 10));

        // Shop tabs
        LinearLayout tabs = Ui.row(this);
        final TextView tabB = Ui.pill(this, Db.name(Db.SHOP_B), Ui.PANEL, Ui.INK, 13.5f);
        final TextView tabZ = Ui.pill(this, Db.name(Db.SHOP_Z), Ui.PANEL, Ui.INK, 13.5f);
        tabB.setPadding(0, Ui.dp(10), 0, Ui.dp(10));
        tabZ.setPadding(0, Ui.dp(10), 0, Ui.dp(10));
        tabs.addView(tabB, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tabs.addView(Ui.hgap(this, 8));
        tabs.addView(tabZ, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(tabs);
        content.addView(Ui.gap(this, 10));

        // Invoice + Total side by side for speed
        LinearLayout numRow = Ui.row(this);
        LinearLayout invCol = Ui.column(this);
        invCol.addView(Ui.tv(this, "رقم الأوردر", 12f, Ui.MUTED, true));
        final EditText invEt = quickField("1042", InputType.TYPE_CLASS_NUMBER);
        invCol.addView(invEt);

        LinearLayout totCol = Ui.column(this);
        totCol.addView(Ui.tv(this, "الإجمالي (ج.م)", 12f, Ui.MUTED, true));
        final EditText totEt = quickField("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        totCol.addView(totEt);

        numRow.addView(invCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        numRow.addView(Ui.hgap(this, 8));
        numRow.addView(totCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(numRow);
        content.addView(Ui.gap(this, 10));

        // Zones horizontal strip
        content.addView(Ui.tv(this, "المنطقة", 12f, Ui.MUTED, true));
        content.addView(Ui.gap(this, 5));
        HorizontalScrollView zh = new HorizontalScrollView(this);
        zh.setHorizontalScrollBarEnabled(false);
        final LinearLayout zoneRow = Ui.row(this);
        zh.addView(zoneRow);
        content.addView(zh);
        content.addView(Ui.gap(this, 10));

        // Delivery fee + Pay toggle
        LinearLayout feePayRow = Ui.row(this);
        feePayRow.setGravity(Gravity.BOTTOM);
        LinearLayout feeCol = Ui.column(this);
        feeCol.addView(Ui.tv(this, "التوصيل", 12f, Ui.MUTED, true));
        final EditText feeEt = quickField("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        feeCol.addView(feeEt);
        feePayRow.addView(feeCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
        feePayRow.addView(Ui.hgap(this, 8));

        LinearLayout payCol = Ui.column(this);
        payCol.addView(Ui.tv(this, "الدفع", 12f, Ui.MUTED, true));
        LinearLayout payRow = Ui.row(this);
        payRow.setPadding(0, Ui.dp(5), 0, 0);
        final TextView pCash = Ui.pill(this, "كاش", Ui.PANEL, Ui.INK, 13f);
        final TextView pVisa = Ui.pill(this, "فيزا", Ui.PANEL, Ui.INK, 13f);
        pCash.setPadding(0, Ui.dp(10), 0, Ui.dp(10));
        pVisa.setPadding(0, Ui.dp(10), 0, Ui.dp(10));
        payRow.addView(pCash, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        payRow.addView(Ui.hgap(this, 6));
        payRow.addView(pVisa, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        payCol.addView(payRow);
        feePayRow.addView(payCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        content.addView(feePayRow);
        content.addView(Ui.gap(this, 14));

        final Runnable paintShops = new Runnable() {
            @Override
            public void run() {
                boolean isB = shop[0] == Db.SHOP_B;
                tabB.setBackground(Ui.ripple(isB ? Ui.shopColor(Db.SHOP_B) : Ui.PANEL, 12, 0, 0));
                tabB.setTextColor(isB ? Ui.ON_ACCENT : Ui.INK);
                tabZ.setBackground(Ui.ripple(!isB ? Ui.shopColor(Db.SHOP_Z) : Ui.PANEL, 12, 0, 0));
                tabZ.setTextColor(!isB ? Ui.ON_ACCENT : Ui.INK);
            }
        };
        final Runnable paintPay = new Runnable() {
            @Override
            public void run() {
                pVisa.setBackground(Ui.ripple(visa[0] ? Ui.VISA : Ui.PANEL, 12, 0, 0));
                pVisa.setTextColor(visa[0] ? Ui.ON_ACCENT : Ui.INK);
                pCash.setBackground(Ui.ripple(!visa[0] ? Ui.CASH : Ui.PANEL, 12, 0, 0));
                pCash.setTextColor(!visa[0] ? Ui.ON_ACCENT : Ui.INK);
            }
        };
        final Runnable[] paintZones = new Runnable[1];
        paintZones[0] = new Runnable() {
            @Override
            public void run() {
                zoneRow.removeAllViews();
                double[] fees = Prefs.zones(MainActivity.this);
                for (int i = 0; i < fees.length; i++) {
                    final int idx = i;
                    boolean on = zone[0] == idx;
                    TextView chip = Ui.pill(MainActivity.this,
                            (i + 1) + " • " + Ui.money(fees[i]),
                            on ? Ui.GREEN : Ui.PANEL, on ? Ui.ON_ACCENT : Ui.INK, 12f);
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            zone[0] = idx;
                            feeEt.setText(Ui.money(Prefs.zones(MainActivity.this)[idx]));
                            paintZones[0].run();
                        }
                    });
                    LinearLayout.LayoutParams zp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    zp.setMargins(0, 0, Ui.dp(6), 0);
                    zoneRow.addView(chip, zp);
                }
            }
        };

        tabB.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shop[0] = Db.SHOP_B;
                paintShops.run();
            }
        });
        tabZ.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shop[0] = Db.SHOP_Z;
                paintShops.run();
            }
        });
        pCash.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                visa[0] = false;
                paintPay.run();
            }
        });
        pVisa.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                visa[0] = true;
                paintPay.run();
            }
        });
        paintShops.run();
        paintPay.run();
        paintZones[0].run();

        final TextView saveBtn = Ui.button(this, "حفظ الأوردر", Ui.GREEN, Ui.ON_ACCENT, 15.5f);
        saveBtn.setPadding(Ui.dp(16), Ui.dp(13), Ui.dp(16), Ui.dp(13));
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String inv = invEt.getText().toString().trim();
                if (inv.length() == 0) {
                    Ui.toast(MainActivity.this, "اكتب رقم الأوردر");
                    return;
                }
                double amount;
                try {
                    amount = Double.parseDouble(Ui.cleanNumber(totEt.getText().toString()));
                } catch (Exception e) {
                    amount = 0;
                }
                if (amount <= 0) {
                    Ui.toast(MainActivity.this, "اكتب إجمالي الأوردر");
                    return;
                }
                String rawFee = feeEt.getText().toString().trim();
                if (rawFee.startsWith("-") || rawFee.startsWith("−")) {
                    Ui.toast(MainActivity.this, "قيمة التوصيل مش ينفع تكون سالبة");
                    return;
                }
                double delivery;
                try {
                    String cleaned = Ui.cleanNumber(rawFee);
                    delivery = cleaned.length() == 0 ? 0 : Double.parseDouble(cleaned);
                } catch (Exception e) {
                    delivery = 0;
                }
                saveBtn.setEnabled(false);
                long now = System.currentTimeMillis();
                Db.ShiftRow open = db.openShift();
                boolean openingNewShift = open == null;
                String day = open != null ? open.day : Shift.today();
                boolean dup = db.looksDuplicate(shop[0], inv, day);
                long shiftId = db.ensureShift();
                db.addOrder(shiftId, shop[0], inv, amount, delivery, Math.max(0, zone[0] + 1),
                        visa[0], now, dup ? Db.REVIEW : Db.NEW);
                Prefs.setShop(MainActivity.this, shop[0]);
                if (openingNewShift && Prefs.autoTrack(MainActivity.this)
                        && TrackService.hasLocationPermission(MainActivity.this)) {
                    TrackService.start(MainActivity.this);
                }
                if (ref[0] != null) ref[0].dismiss();
                pulseNextShop = true;
                lastToggledShop = shop[0];
                render(true);
                Ui.toast(MainActivity.this,
                        dup ? "نفس الرقم متسجل النهاردة — راح لـ«المراجعة»" : "اتحفظ ✓");
            }
        });
        content.addView(saveBtn);

        ref[0] = Ui.sheet(this, content, true);
        ref[0].show();
    }

    private EditText quickField(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Ui.MUTED);
        e.setTextColor(Ui.INK);
        e.setTypeface(Ui.font(false));
        e.setFontFeatureSettings("tnum");
        e.setTextSize(15.5f);
        e.setInputType(type);
        e.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        e.setTextDirection(View.TEXT_DIRECTION_RTL);
        e.setBackground(Ui.box(Ui.FIELD, 12, Ui.LINE, 1));
        e.setPadding(Ui.dp(11), Ui.dp(9), Ui.dp(11), Ui.dp(9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(5);
        e.setLayoutParams(lp);
        return e;
    }

    private void renderBottomDock(int pending) {
        bottomDock.removeAllViews();
        bottomDock.setBackgroundColor(Ui.CARD);
        bottomDock.addView(Ui.divider(this));

        LinearLayout pad = Ui.column(this);
        pad.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(8));

        // Primary sticky CTA opens Quick-Add modal bottom sheet
        LinearLayout cta = Ui.row(this);
        cta.setBackground(Ui.ripple(Ui.GREEN, 14, 0, 0));
        cta.setGravity(Gravity.CENTER);
        cta.setPadding(Ui.dp(16), Ui.dp(13), Ui.dp(16), Ui.dp(13));
        cta.setClickable(true);
        cta.addView(Ui.icon(this, "plus", Ui.ON_ACCENT, 19));
        cta.addView(Ui.hgap(this, 6));
        TextView ctaLabel = Ui.tv(this, "أوردر جديد", 15.5f, Ui.ON_ACCENT, true);
        ctaLabel.setGravity(Gravity.CENTER);
        cta.addView(ctaLabel);
        cta.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQuickAddSheet();
            }
        });
        pad.addView(cta);

        pad.addView(Ui.gap(this, 8));

        LinearLayout nav = Ui.row(this);
        nav.addView(navItem("home", "اليوم", true, 0, null), navWeight());
        nav.addView(navItem("map", "الخريطة", false, 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, TrackActivity.class));
            }
        }), navWeight());
        nav.addView(navItem("calendar", "التقويم", false, 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CalendarActivity.class));
            }
        }), navWeight());
        nav.addView(navItem("review", "المراجعة", false, pending, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ReviewActivity.class));
            }
        }), navWeight());
        nav.addView(navItem("stats", "تقارير", false, 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, StatsActivity.class));
            }
        }), navWeight());
        pad.addView(nav);

        bottomDock.addView(pad);
    }

    private static LinearLayout.LayoutParams navWeight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private View navItem(String kind, String label, boolean active, int badge, View.OnClickListener click) {
        LinearLayout item = Ui.column(this);
        item.setGravity(Gravity.CENTER);
        item.setPadding(Ui.dp(2), Ui.dp(5), Ui.dp(2), Ui.dp(3));
        item.setBackground(Ui.ripple(0x00000000, 12, 0, 0));

        FrameLayout iconBox = new FrameLayout(this);
        View ic = Ui.icon(this, kind, active ? Ui.GREEN : Ui.MUTED, 19);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(Ui.dp(19), Ui.dp(19));
        ip.gravity = Gravity.CENTER;
        iconBox.addView(ic, ip);

        if (badge > 0) {
            TextView b = Ui.tv(this, badge > 9 ? "9+" : String.valueOf(badge), 10f, 0xFFFFFFFF, true);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Ui.box(Ui.DANGER, 99, 0, 0));
            b.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(15));
            bp.gravity = Gravity.TOP | Gravity.LEFT;
            iconBox.addView(b, bp);
        }

        item.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(22)));
        TextView tv = Ui.tv(this, label, 11.5f, active ? Ui.GREEN : Ui.MUTED, active);
        tv.setGravity(Gravity.CENTER);
        item.addView(tv);

        if (click != null) {
            item.setClickable(true);
            item.setOnClickListener(click);
        }
        return item;
    }

    private void askOpen() {
        AlertDialog.Builder b = Ui.dialog(this, "فتح شفت يدوياً؟");
        b.setMessage("تقدر تفتح شفت من دلوقتي لو عايز تبدأ تتبع المسار قبل أول أوردر.");
        b.setPositiveButton("افتح", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                db.startShift();
                if (Prefs.autoTrack(MainActivity.this)
                        && TrackService.hasLocationPermission(MainActivity.this)) {
                    TrackService.start(MainActivity.this);
                }
                render(true);
            }
        });
        b.setNegativeButton("لأ", (DialogInterface.OnClickListener) null);
        b.show();
    }

    private void askClose(final Db.ShiftRow shift) {
        int pending = db.pendingCount(shift.id);
        if (pending > 0) {
            AlertDialog.Builder b = Ui.dialog(this, "مش هقفل دلوقتي");
            b.setMessage("لسه فيه " + pending + " أوردر في «المراجعة». حددهم جديد ولا مكرر الأول، وبعدها اقفل.");
            b.setPositiveButton("تمام", (DialogInterface.OnClickListener) null);
            b.show();
            return;
        }
        Db.Totals t = db.totalsOfShift(shift.id);
        AlertDialog.Builder b = Ui.dialog(this, "تقفل الشفت؟");
        b.setMessage(t.n == 0
                ? "الشفت مفيهوش أوردرات. هيقفل من غير تقفيلة."
                : "هيحفظ تقفيلة الشفت بأرقامها: " + t.n + " أوردر، والمستحق للمطاعم "
                + Ui.eg(t.net) + ".\nوبعدها الأرقام على الشاشة ترجع صفر، والشفت اللي بعده يبدأ فاضي.");
        b.setPositiveButton("تقفيل", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                doClose(shift);
            }
        });
        b.setNegativeButton("لأ", (DialogInterface.OnClickListener) null);
        b.show();
    }

    private void doClose(Db.ShiftRow shift) {
        Db.ShiftRow fresh = db.shift(shift.id);
        if (fresh == null || fresh.closed != 0) {
            render(false);
            return;
        }
        Db.Totals t = db.totalsOfShift(shift.id);
        if (t.n == 0) {
            db.closeShift(shift.id, null, null);
            if (Prefs.autoTrack(this) && TrackService.running) {
                TrackService.stop(this);
            }
            notice = "الشفت اتقفل — مفيش أوردرات تتحفظ.";
            render(true);
            return;
        }
        String label = "تقفيلة " + Shift.label(shift.day) + " - " + Shift.time(System.currentTimeMillis());
        db.closeShift(shift.id, t, label);
        if (Prefs.autoTrack(this) && TrackService.running) {
            TrackService.stop(this);
        }
        Exporter.backup(this);
        notice = "اتقفلت وحفظت التقفيلة ✓ — " + t.n + " أوردر، والمستحق للمطاعم " + Ui.eg(t.net)
                + ". الأرقام رجعت صفر.";
        render(true);
    }

    /** Four idle hours close the shift automatically when this screen draws. */
    private void autoClose() {
        Db.ShiftRow s = db.openShift();
        if (s == null) {
            return;
        }
        Db.Totals t = db.totalsOfShift(s.id);
        long now = System.currentTimeMillis();
        if (t.n == 0 || db.pendingCount(s.id) > 0) {
            return;
        }
        long base = Math.max(Math.max(db.lastOrderTs(s.id), s.started), s.keep);
        if (now - s.started < HOUR || now - base < IDLE) {
            return;
        }
        String label = "تقفيلة " + Shift.label(s.day) + " - " + Shift.time(now);
        db.closeShift(s.id, t, label);
        if (Prefs.autoTrack(this) && TrackService.running) {
            TrackService.stop(this);
        }
        Exporter.backup(this);
        notice = "الشفت اتقفل لوحده بعد 4 ساعات من غير أوردر — التقفيلة محفوظة.";
    }
}
