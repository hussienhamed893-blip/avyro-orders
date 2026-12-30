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
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The home screen: calm summary, cash counter, WhatsApp settlement share, manual adjustments,
 * pending promo reminder, quick-add sheet with split payment & change calculator, and bottom nav.
 */
public class MainActivity extends Activity {

    private static final long HOUR = 3600000L;
    private static final long LATE = 2 * HOUR;

    private Db db;
    private FrameLayout outer;
    private LinearLayout shell;
    private ScrollView scroll;
    private LinearLayout root;
    private LinearLayout bottomDock;
    private FrameLayout fabHost;
    private String notice;

    private double lastHeroValue = -1;
    private float lastGoalProgress = -1f;
    private boolean pulseNextShop;
    private int lastToggledShop = -1;
    private String lastBannerKey = "";

    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable clock = new Runnable() {
        @Override
        public void run() {
            String key = currentBannerKey();
            if (!key.equals(lastBannerKey)) {
                render(false);
            }
            tick.postDelayed(this, 30000L);
        }
    };

    private String currentBannerKey() {
        Db.ShiftRow s = db.openShift();
        if (s == null) {
            return "none|" + db.pendingCount();
        }
        long base = Math.max(Math.max(db.lastOrderTs(s.id), s.started), s.keep);
        long idleH = (System.currentTimeMillis() - base) / HOUR;
        boolean prevDay = !s.day.equals(Shift.today());
        return s.id + "|" + prevDay + "|" + idleH + "|" + db.pendingCount();
    }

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
            db.pruneOrphanEdits();
            int released = db.releaseFalseDuplicates();
            if (released > 0) {
                notice = "رجّعت " + released + " أوردر من «المراجعة» — كانوا نفس الرقم بس في يوم تاني.";
            }

            outer = new FrameLayout(this);
            outer.setBackgroundColor(Ui.BG);

            shell = Ui.column(this);
            shell.setBackgroundColor(Ui.BG);

            FrameLayout contentFrame = new FrameLayout(this);
            scroll = new ScrollView(this);
            scroll.setVerticalScrollBarEnabled(false);
            root = Ui.column(this);
            root.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(16), Ui.dp(86));
            scroll.addView(root);
            contentFrame.addView(scroll, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            fabHost = new FrameLayout(this);
            FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fp.gravity = Gravity.BOTTOM | Gravity.LEFT;
            fp.setMargins(Ui.dp(16), 0, 0, Ui.dp(14));
            contentFrame.addView(fabHost, fp);

            shell.addView(contentFrame, new LinearLayout.LayoutParams(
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
        Db.ShiftRow shift = db.openShift();
        int pending = db.pendingCount();
        Map<Integer, Db.Totals> byShop = new LinkedHashMap<>();
        for (Db.Shop s : db.activeShops()) {
            byShop.put(s.id, new Db.Totals());
        }
        Db.Totals all = new Db.Totals();
        Map<Integer, List<Db.Adjustment>> adjsByShop = new LinkedHashMap<>();
        double totalAdj = 0;

        if (shift != null) {
            for (Db.Order o : db.ordersOfShift(shift.id, Db.NEW)) {
                Db.Totals t = byShop.get(o.shop);
                if (t == null) {
                    t = new Db.Totals();
                    byShop.put(o.shop, t);
                }
                t.add(o);
                all.add(o);
            }
            for (Db.Adjustment a : db.adjustmentsOfShift(shift.id)) {
                List<Db.Adjustment> list = adjsByShop.get(a.shop);
                if (list == null) {
                    list = new ArrayList<>();
                    adjsByShop.put(a.shop, list);
                }
                list.add(a);
                totalAdj = Db.r2(totalAdj + a.amount);
                if (!byShop.containsKey(a.shop)) {
                    byShop.put(a.shop, new Db.Totals());
                }
            }
        }
        for (Db.Totals t : byShop.values()) {
            t.finish();
        }
        all.finish();

        root.removeAllViews();
        final double expectedCash = Db.r2(all.cash + totalAdj);
        header(shift, pending, expectedCash);
        if (notice != null) {
            noticeCard(notice);
        }
        if (pending > 0) {
            pendingBanner(pending);
        }
        shiftBanner(shift, all);

        if (shift == null) {
            root.addView(Ui.gap(this, 14));
            emptyShiftState();
            lastHeroValue = 0;
            lastGoalProgress = 0f;
        } else {
            root.addView(Ui.gap(this, 10));
            heroCard(byShop, all, shift, adjsByShop, totalAdj, animate);
            promoReminderCard(byShop, shift);
            root.addView(Ui.gap(this, 12));
            shopsHeader(shift, byShop, adjsByShop, all);
            for (Map.Entry<Integer, Db.Totals> e : byShop.entrySet()) {
                int sid = e.getKey();
                List<Db.Adjustment> sadj = adjsByShop.get(sid);
                root.addView(Ui.gap(this, 10));
                shopCard(Db.name(sid), e.getValue(), shift, sid, sadj);
            }
        }

        lastBannerKey = currentBannerKey();
        pulseNextShop = false;
        lastToggledShop = -1;
        renderBottomDock();
    }

    private void header(final Db.ShiftRow shift, int pending, final double expectedCash) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(2), 0, Ui.dp(4));

        LinearLayout col = Ui.column(this);
        col.addView(Ui.tv(this, "الأوردرات", 21f, Ui.INK, true));
        LinearLayout subRow = Ui.row(this);
        subRow.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(Ui.box(shift != null ? Ui.GREEN : Ui.MUTED, 99, 0, 0));
        subRow.addView(dot, new LinearLayout.LayoutParams(Ui.dp(7), Ui.dp(7)));
        subRow.addView(Ui.hgap(this, 6));
        String status = shift != null
                ? "شفت مفتوح • من " + Shift.time(shift.started)
                : Shift.label(Shift.today()) + " • مغلق";
        subRow.addView(Ui.tv(this, status, 11.5f, Ui.MUTED, false));
        col.addView(Ui.gap(this, 2));
        col.addView(subRow);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (shift != null) {
            FrameLayout cashBtn = Ui.iconBtn(this, "cash", Ui.PANEL, Ui.CASH, 0, 36, 17, "عدّ الفلوس");
            cashBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showCashCounterSheet(expectedCash);
                }
            });
            row.addView(cashBtn);
            row.addView(Ui.hgap(this, 6));

            TextView close = Ui.pill(this, "تقفيل", Ui.DANGER_SOFT, Ui.DANGER, 12f);
            close.setPadding(Ui.dp(12), Ui.dp(8), Ui.dp(12), Ui.dp(8));
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askClose(shift);
                }
            });
            row.addView(close);
            row.addView(Ui.hgap(this, 6));
        }

        FrameLayout reviewBtn = Ui.iconBtn(this, "review",
                pending > 0 ? Ui.DANGER_SOFT : Ui.PANEL,
                pending > 0 ? Ui.DANGER : Ui.MUTED,
                pending > 0 ? Ui.DANGER : 0,
                36, 17, "المراجعة");
        if (pending > 0) {
            TextView b = Ui.tv(this, pending > 9 ? "9+" : String.valueOf(pending), 9.5f, 0xFFFFFFFF, true);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Ui.box(Ui.DANGER, 99, 0, 0));
            b.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(15));
            bp.gravity = Gravity.TOP | Gravity.LEFT;
            reviewBtn.addView(b, bp);
        }
        reviewBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ReviewActivity.class));
            }
        });
        row.addView(reviewBtn);
        root.addView(row);
    }

    private void pendingBanner(int pending) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.ripple(Ui.DANGER_SOFT, 16, Ui.DANGER, 1));
        card.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(10));
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setClickable(true);
        card.addView(Ui.tv(this,
                "فيه " + pending + " أوردر في «المراجعة» — اضغط للمراجعة", 12.5f, Ui.DANGER, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(Ui.tv(this, "فتح", 12f, Ui.DANGER, true));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ReviewActivity.class));
            }
        });
        root.addView(Ui.gap(this, 10));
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

    private void emptyShiftState() {
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.CARD, 24, Ui.LINE, 1));
        card.setPadding(Ui.dp(20), Ui.dp(24), Ui.dp(20), Ui.dp(22));
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(Ui.box(Ui.GREEN_SOFT, 20, 0, 0));
        View ic = Ui.icon(this, "home", Ui.GREEN, 26);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(Ui.dp(26), Ui.dp(26));
        ip.gravity = Gravity.CENTER;
        badge.addView(ic, ip);
        card.addView(badge, new LinearLayout.LayoutParams(Ui.dp(56), Ui.dp(56)));

        card.addView(Ui.gap(this, 14));
        TextView title = Ui.tv(this, "جاهز لشفت جديد", 19f, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        card.addView(title);
        card.addView(Ui.gap(this, 6));
        TextView sub = Ui.tv(this, "ابدأ شفت من الزرار ده — أو اضغط «أوردر جديد» وهيفتح شفت لوحده تلقائي.",
                12.5f, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        card.addView(sub);

        card.addView(Ui.gap(this, 16));
        TextView startBtn = Ui.button(this, "ابدأ شفت جديد", Ui.ACCENT, Ui.ON_ACCENT, 14.5f);
        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askOpen();
            }
        });
        card.addView(startBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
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
            prev.addView(Ui.metricPair(this, "الأوردرات", last.n + " أوردر", Ui.INK,
                    "التوصيل", Ui.eg(last.fee), Ui.GREEN));
            prev.addView(Ui.gap(this, 6));
            prev.addView(Ui.metricPair(this, "كاش", Ui.money(last.cash), Ui.CASH,
                    "فيزا", Ui.money(last.visa), Ui.VISA));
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

    private void shiftBanner(final Db.ShiftRow shift, Db.Totals all) {
        if (shift == null || all.n == 0) {
            return;
        }
        long base = Math.max(Math.max(db.lastOrderTs(shift.id), shift.started), shift.keep);
        long idle = System.currentTimeMillis() - base;
        boolean prevDay = !shift.day.equals(Shift.today());
        if (!prevDay && idle < HOUR) {
            return;
        }
        boolean late = idle >= LATE || prevDay;
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.WARN_SOFT, 18, 0, 0));
        card.addView(Ui.tv(this,
                prevDay ? "تنبيه: الشفت ده من " + Shift.label(shift.day) + " ولسه مفتوح"
                        : (late ? "الشفت لسه مفتوح — اقفله لما تخلص" : "مفيش أوردر من ساعة"),
                13f, Ui.WARN, true));
        long hCount = idle / HOUR;
        String hours = hCount <= 1 ? "ساعة"
                : (hCount == 2 ? "ساعتين"
                : (hCount <= 10 ? hCount + " ساعات" : hCount + " ساعة"));
        card.addView(Ui.tv(this,
                prevDay ? "لو هتبدأ شغل يوم جديد، قفّل الشفت القديم وافتح شفت النهاردة بضغطة واحدة."
                        : "آخر أوردر كان من " + hours + " — الشفت مش هيقفل لوحده غير لما تقفله إنت.",
                12f, Ui.WARN, false));
        card.addView(Ui.gap(this, 10));
        LinearLayout actions = Ui.row(this);
        if (prevDay) {
            // #6 One-tap close old shift & open today's shift
            TextView rotate = Ui.button(this, "تقفيل وفتح شفت جديد", Ui.GREEN, Ui.ON_ACCENT, 12.5f);
            rotate.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askCloseAndOpen(shift);
                }
            });
            actions.addView(rotate, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
            actions.addView(Ui.hgap(this, 8));
            TextView close = Ui.button(this, "تقفيل فقط", Ui.DANGER, Ui.ON_ACCENT, 12.5f);
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askClose(shift);
                }
            });
            actions.addView(close, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
        } else {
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
        }
        card.addView(actions);
        root.addView(Ui.gap(this, 10));
        root.addView(card);
    }

    private void heroCard(Map<Integer, Db.Totals> byShop, final Db.Totals all,
                          final Db.ShiftRow shift, Map<Integer, List<Db.Adjustment>> adjsByShop,
                          final double totalAdj, boolean animate) {
        double owed = 0;
        for (Map.Entry<Integer, Db.Totals> e : byShop.entrySet()) {
            int sid = e.getKey();
            if (!shift.paid(sid)) {
                owed += e.getValue().net + sumAdj(adjsByShop.get(sid));
            }
        }
        double mainValue = Db.r2(owed);

        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.CARD, 24, Ui.LINE, Ui.CARD_STROKE));
        card.setPadding(Ui.dp(16), Ui.dp(15), Ui.dp(16), Ui.dp(14));

        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.TOP);
        LinearLayout leftCol = Ui.column(this);
        leftCol.addView(Ui.tv(this, "المتبقي عليك للمطاعم", 12f, Ui.MUTED, false));
        TextView big = Ui.tv(this, Ui.eg(mainValue), 28f, mainValue > 0 ? Ui.INK : Ui.GREEN, true);
        leftCol.addView(big);
        top.addView(leftCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView feeChip = Ui.pill(this, "+" + Ui.money(all.fee) + " توصيل", Ui.GREEN_SOFT, Ui.GREEN, 12f);
        feeChip.setPadding(Ui.dp(11), Ui.dp(5), Ui.dp(11), Ui.dp(5));
        feeChip.setClickable(false);
        top.addView(feeChip);
        card.addView(top);

        if (animate && lastHeroValue >= 0) {
            Ui.animateMoney(big, lastHeroValue, mainValue);
        }
        lastHeroValue = mainValue;

        card.addView(Ui.gap(this, 12));

        final double expectedCash = Db.r2(all.cash + totalAdj);
        double cashPos = Math.max(0, expectedCash);
        double visaPos = Math.max(0, all.visa);
        double mixTotal = cashPos + visaPos;
        int cashPct = mixTotal > 0 ? (int) Math.round((cashPos * 100.0) / mixTotal) : 0;
        int visaPct = mixTotal > 0 ? (100 - cashPct) : 0;

        LinearLayout pair = Ui.row(this);
        pair.addView(summaryTile("الكاش", mixTotal > 0 ? cashPct + "%" : "", Ui.eg(expectedCash), Ui.CASH),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pair.addView(Ui.hgap(this, 8));
        pair.addView(summaryTile("الفيزا", mixTotal > 0 ? visaPct + "%" : "", Ui.eg(all.visa), Ui.VISA),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(pair);

        if (mixTotal > 0) {
            card.addView(Ui.gap(this, 9));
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

        if (totalAdj != 0 || Prefs.counts(this)) {
            card.addView(Ui.gap(this, 9));
            card.addView(Ui.divider(this));
            card.addView(Ui.gap(this, 4));
            if (Prefs.counts(this)) {
                card.addView(Ui.line(this, "إجمالي المبيعات", Ui.eg(all.sales), Ui.MUTED, Ui.INK, false));
            }
            if (totalAdj != 0) {
                card.addView(Ui.line(this, "تعديلات / مصاريف الشفت", signedEg(totalAdj),
                        totalAdj > 0 ? Ui.DANGER : Ui.GREEN, totalAdj > 0 ? Ui.DANGER : Ui.GREEN, true));
            }
            if (Prefs.counts(this)) {
                card.addView(Ui.line(this, "صافي الشفت", Ui.eg(Db.r2(all.net + totalAdj)), Ui.MUTED, Ui.INK, false));
                card.addView(Ui.line(this, "عدد الأوردرات", String.valueOf(all.n), Ui.MUTED, Ui.INK, true));
            }
        }

        // Compact goal progress row inside hero footer
        int target = Prefs.target(this);
        int pct = Math.min(100, target <= 0 ? 0 : Math.round((all.n * 100f) / target));
        int rem = Math.max(0, target - all.n);
        float done = Math.min(1f, target <= 0 ? 0f : (float) all.n / target);

        card.addView(Ui.gap(this, 11));
        card.addView(Ui.divider(this));
        card.addView(Ui.gap(this, 9));
        LinearLayout goalRow = Ui.row(this);
        goalRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout goalCol = Ui.column(this);
        LinearLayout goalHead = Ui.row(this);
        goalHead.addView(Ui.tv(this, "الهدف: " + all.n + " / " + target, 11.5f, Ui.MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        goalHead.addView(Ui.tv(this, rem == 0 ? pct + "% ✓" : pct + "%", 11.5f,
                rem == 0 ? Ui.GREEN : Ui.ACCENT, true));
        goalCol.addView(goalHead);
        goalCol.addView(Ui.gap(this, 5));
        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.box(Ui.PANEL, 99, 0, 0));
        View fill = new View(this);
        fill.setBackground(Ui.box(all.n >= target ? Ui.GREEN : Ui.ACCENT, 99, 0, 0));
        View empty = new View(this);
        float initial = (animate && lastGoalProgress >= 0f) ? lastGoalProgress : done;
        bar.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(6), Math.max(0f, initial)));
        bar.addView(empty, new LinearLayout.LayoutParams(0, Ui.dp(6), Math.max(0f, 1f - initial)));
        goalCol.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(6)));
        goalRow.addView(goalCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        goalRow.addView(Ui.hgap(this, 12));
        goalRow.addView(Ui.tv(this, rem == 0 ? "تم ✓" : "فاضل " + rem, 11.5f,
                rem == 0 ? Ui.GREEN : Ui.MUTED, true));
        card.addView(goalRow);

        if (animate && lastGoalProgress >= 0f) {
            Ui.animateBar(fill, empty, lastGoalProgress, done);
        }
        lastGoalProgress = done;

        int streak = db.streak(target);
        if (streak >= 2) {
            TextView s = Ui.tv(this, streak + " أيام متتالية حققت الهدف", 11f, Ui.MUTED, false);
            s.setPadding(0, Ui.dp(5), 0, 0);
            card.addView(s);
        }

        root.addView(card);
    }

    // #5 Ultra-compact 1-line-per-shop promo strip (fixes RTL bidi ordering of English shop names)
    private void promoReminderCard(Map<Integer, Db.Totals> byShop, final Db.ShiftRow shift) {
        List<Integer> shopsWithPromo = new ArrayList<>();
        double pendingPromoTotal = 0;
        for (Map.Entry<Integer, Db.Totals> e : byShop.entrySet()) {
            if (e.getValue().discount > 0) {
                shopsWithPromo.add(e.getKey());
                if (!shift.promoDone(e.getKey())) {
                    pendingPromoTotal = Db.r2(pendingPromoTotal + e.getValue().discount);
                }
            }
        }
        if (shopsWithPromo.isEmpty()) {
            return;
        }
        root.addView(Ui.gap(this, 9));
        boolean allDone = pendingPromoTotal <= 0;
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.box(allDone ? Ui.GREEN_SOFT : Ui.ACCENT_SOFT, 16, Ui.LINE, Ui.CARD_STROKE));
        card.setPadding(Ui.dp(12), Ui.dp(9), Ui.dp(10), Ui.dp(9));

        for (int i = 0; i < shopsWithPromo.size(); i++) {
            final int sid = shopsWithPromo.get(i);
            final boolean done = shift.promoDone(sid);
            double amt = byShop.get(sid).discount;
            if (i > 0) {
                card.addView(Ui.gap(this, 6));
            }
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);

            View dot = new View(this);
            dot.setBackground(Ui.box(done ? Ui.GREEN : Ui.CASH, 99, 0, 0));
            row.addView(dot, new LinearLayout.LayoutParams(Ui.dp(7), Ui.dp(7)));
            row.addView(Ui.hgap(this, 7));

            row.addView(Ui.tv(this, "بروموكود", 12f, done ? Ui.MUTED : Ui.INK, true));
            row.addView(Ui.hgap(this, 5));

            TextView shopTv = Ui.tv(this, "\u2066" + Db.name(sid) + "\u2069", 12f, Ui.MUTED, false);
            if (done) {
                shopTv.setPaintFlags(shopTv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            row.addView(shopTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView amtTv = Ui.tv(this, Ui.eg(amt), 12.5f, done ? Ui.GREEN : Ui.CASH, true);
            if (done) {
                amtTv.setPaintFlags(amtTv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            row.addView(amtTv);
            row.addView(Ui.hgap(this, 8));

            TextView toggle = Ui.pill(this,
                    done ? "إرجاع" : "استلمت ✓",
                    done ? Ui.CARD : Ui.ACCENT,
                    done ? Ui.MUTED : Ui.ON_ACCENT,
                    11.5f);
            toggle.setPadding(Ui.dp(10), Ui.dp(5), Ui.dp(10), Ui.dp(5));
            toggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    db.setPromoDone(shift.id, sid, !done);
                    render(false);
                }
            });
            row.addView(toggle);
            card.addView(row);
        }
        root.addView(card);
    }

    private LinearLayout summaryTile(String label, String pct, String value, int valueColor) {
        LinearLayout box = Ui.column(this);
        box.setBackground(Ui.box(Ui.PANEL, 16, 0, 0));
        box.setPadding(Ui.dp(12), Ui.dp(9), Ui.dp(12), Ui.dp(9));
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.tv(this, label, 11.5f, Ui.MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (pct.length() > 0) {
            top.addView(Ui.tv(this, pct, 11.5f, valueColor, true));
        }
        box.addView(top);
        box.addView(Ui.gap(this, 2));
        box.addView(Ui.tv(this, value, 16f, valueColor, true));
        return box;
    }

    private void shopsHeader(final Db.ShiftRow shift, final Map<Integer, Db.Totals> byShop,
                             final Map<Integer, List<Db.Adjustment>> adjsByShop, final Db.Totals all) {
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(2), 0, Ui.dp(2), 0);
        head.addView(Ui.tv(this, "المطاعم", 13.5f, Ui.MUTED, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (all.n > 0) {
            FrameLayout shareAll = Ui.iconBtn(this, "share", Ui.PANEL, Ui.GREEN, 0, 32, 15, "مشاركة تسوية الشفت");
            shareAll.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Ui.shareText(MainActivity.this, "مشاركة تسوية الشفت",
                            buildShiftMessage(shift, byShop, adjsByShop, all));
                }
            });
            head.addView(shareAll);
            head.addView(Ui.hgap(this, 6));

            LinearLayout allOrdersBtn = Ui.row(this);
            allOrdersBtn.setBackground(Ui.ripple(Ui.PANEL, 12, 0, 0));
            allOrdersBtn.setPadding(Ui.dp(10), Ui.dp(6), Ui.dp(10), Ui.dp(6));
            allOrdersBtn.setGravity(Gravity.CENTER_VERTICAL);
            allOrdersBtn.setClickable(true);
            allOrdersBtn.addView(Ui.icon(this, "list", Ui.INK, 14));
            allOrdersBtn.addView(Ui.hgap(this, 5));
            allOrdersBtn.addView(Ui.tv(this, "الأوردرات (" + all.n + ")", 11.5f, Ui.INK, true));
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

    private void shopCard(final String name, final Db.Totals t, final Db.ShiftRow shift,
                          final int shop, final List<Db.Adjustment> adjs) {
        boolean paid = shift.paid(shop);
        int accent = Ui.shopColor(shop);
        int soft = Ui.shopSoft(shop);
        final double adjSum = sumAdj(adjs);
        final double finalNet = Db.r2(t.net + adjSum);

        LinearLayout wrap = Ui.row(this);
        wrap.setBackground(Ui.box(Ui.CARD, 22, Ui.LINE, Ui.CARD_STROKE));
        wrap.setClipToOutline(true);

        View stripe = new View(this);
        stripe.setBackgroundColor(paid ? Ui.GREEN : accent);
        wrap.addView(stripe, new LinearLayout.LayoutParams(Ui.dp(5), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout inner = Ui.column(this);
        inner.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));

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
        TextView amt = Ui.tv(this, Ui.eg(finalNet), 19f, paid ? Ui.MUTED : (finalNet != 0 ? accent : Ui.MUTED), true);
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

        Ui.addMetricGrid(this, inner, t);

        if (t.discount > 0) {
            inner.addView(Ui.gap(this, 6));
            inner.addView(Ui.tile(this, "بروموكود (تأخده من المطعم بليل)", Ui.eg(t.discount), Ui.CASH));
            inner.addView(Ui.gap(this, 4));
            String rec = "الحسبة: " + Ui.money(t.cash) + " كاش"
                    + (t.visa > 0 ? " + " + Ui.money(t.visa) + " فيزا" : "")
                    + " + " + Ui.money(t.discount) + " بروموكود = " + Ui.eg(t.net);
            inner.addView(Ui.tv(this, rec, 11f, Ui.MUTED, false));
        }

        // #4 Adjustments list inside shop card
        if (adjs != null && !adjs.isEmpty()) {
            inner.addView(Ui.gap(this, 6));
            for (final Db.Adjustment a : adjs) {
                LinearLayout aRow = Ui.row(this);
                aRow.setBackground(Ui.box(Ui.PANEL, 10, 0, 0));
                aRow.setPadding(Ui.dp(9), Ui.dp(6), Ui.dp(8), Ui.dp(6));
                aRow.setGravity(Gravity.CENTER_VERTICAL);
                String noteTxt = a.note.length() > 0 ? a.note : (a.amount < 0 ? "خصم / مصاريف" : "زيادة / فرق");
                aRow.addView(Ui.tv(this, noteTxt, 11.5f, Ui.INK, false),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                aRow.addView(Ui.tv(this, signedEg(a.amount), 11.5f,
                        a.amount < 0 ? Ui.GREEN : Ui.DANGER, true));
                aRow.addView(Ui.hgap(this, 6));
                FrameLayout rm = Ui.iconBtn(this, "close", Ui.DANGER_SOFT, Ui.DANGER, 0, 24, 11, "حذف");
                rm.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        db.deleteAdjustment(a.id);
                        render(false);
                    }
                });
                aRow.addView(rm);
                inner.addView(aRow);
                inner.addView(Ui.gap(this, 4));
            }
        }

        inner.addView(Ui.gap(this, 8));
        LinearLayout foot = Ui.row(this);
        foot.setGravity(Gravity.CENTER_VERTICAL);

        // #4 Add adjustment button + #3 WhatsApp share button
        TextView adjBtn = Ui.pill(this, "± تسوية", Ui.PANEL, Ui.INK, 11.5f);
        adjBtn.setPadding(Ui.dp(10), Ui.dp(6), Ui.dp(10), Ui.dp(6));
        adjBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAdjustmentDialog(shift, shop);
            }
        });
        foot.addView(adjBtn);

        if (t.n > 0 || adjSum != 0) {
            foot.addView(Ui.hgap(this, 6));
            FrameLayout shareBtn = Ui.iconBtn(this, "share", Ui.PANEL, accent, 0, 32, 14, "مشاركة تسوية " + name);
            shareBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Ui.shareText(MainActivity.this, "تسوية " + name,
                            buildShopMessage(shift, shop, name, t, adjs, adjSum));
                }
            });
            foot.addView(shareBtn);
        }

        foot.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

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

    // #4 Manual adjustment dialog (advance / canceled order / expense / price diff)
    private void showAdjustmentDialog(final Db.ShiftRow shift, final int shop) {
        final int[] sign = {-1}; // -1 = deduct from restaurant due (expense/advance), +1 = add to due
        LinearLayout wrap = Ui.column(this);
        wrap.setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(18), Ui.dp(6));

        LinearLayout toggle = Ui.row(this);
        final TextView minusBtn = Ui.pill(this, "خصم / مصاريف (−)", Ui.GREEN, Ui.ON_ACCENT, 12f);
        final TextView plusBtn = Ui.pill(this, "زيادة للمطعم (+)", Ui.PANEL, Ui.INK, 12f);
        minusBtn.setPadding(0, Ui.dp(9), 0, Ui.dp(9));
        plusBtn.setPadding(0, Ui.dp(9), 0, Ui.dp(9));
        toggle.addView(minusBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        toggle.addView(Ui.hgap(this, 8));
        toggle.addView(plusBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final Runnable paintSign = new Runnable() {
            @Override
            public void run() {
                minusBtn.setBackground(Ui.ripple(sign[0] < 0 ? Ui.GREEN : Ui.PANEL, 12, 0, 0));
                minusBtn.setTextColor(sign[0] < 0 ? Ui.ON_ACCENT : Ui.INK);
                plusBtn.setBackground(Ui.ripple(sign[0] > 0 ? Ui.DANGER : Ui.PANEL, 12, 0, 0));
                plusBtn.setTextColor(sign[0] > 0 ? Ui.ON_ACCENT : Ui.INK);
            }
        };
        minusBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sign[0] = -1; paintSign.run(); }
        });
        plusBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sign[0] = 1; paintSign.run(); }
        });
        wrap.addView(toggle);
        wrap.addView(Ui.gap(this, 10));

        wrap.addView(Ui.tv(this, "المبلغ (ج.م)", 12f, Ui.MUTED, true));
        final EditText amtEt = Ui.input(this, "0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, 16f);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.topMargin = Ui.dp(5);
        wrap.addView(amtEt, ap);

        wrap.addView(Ui.gap(this, 10));
        wrap.addView(Ui.tv(this, "السبب (مثال: سلفة، أوردر ملغي، فرق سعر)", 12f, Ui.MUTED, true));
        final EditText noteEt = Ui.input(this, "السبب", InputType.TYPE_CLASS_TEXT, 14.5f);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.topMargin = Ui.dp(5);
        wrap.addView(noteEt, np);

        AlertDialog.Builder b = Ui.dialog(this, "تسوية يدوية — " + Db.name(shop));
        b.setView(wrap);
        b.setPositiveButton("إضافة", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                double v = Ui.parseNumber(amtEt.getText().toString());
                if (v <= 0) {
                    Ui.toast(MainActivity.this, "اكتب مبلغ أكبر من صفر");
                    return;
                }
                db.addAdjustment(shift.id, shop, sign[0] * v, noteEt.getText().toString());
                render(true);
                Ui.toast(MainActivity.this, "اتضافت التسوية ✓");
            }
        });
        b.setNegativeButton("إلغاء", null);
        b.show();
    }

    // #2 Nightly Cash Counter sheet
    private void showCashCounterSheet(final double expectedCash) {
        final int[] denoms = {200, 100, 50, 20, 10, 5, 1};
        final int[] counts = new int[denoms.length];
        LinearLayout content = Ui.column(this);
        final Dialog[] ref = new Dialog[1];

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "عدّ الفلوس (المطابقة)", 18f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout xBtn = Ui.iconBtn(this, "close", Ui.PANEL, Ui.MUTED, 0, 34, 16, "إغلاق");
        xBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (ref[0] != null) ref[0].dismiss(); }
        });
        head.addView(xBtn);
        content.addView(head);
        content.addView(Ui.gap(this, 8));

        final LinearLayout resultCard = Ui.card(this);
        resultCard.setBackground(Ui.box(Ui.PANEL, 16, Ui.LINE, 1));
        resultCard.setPadding(Ui.dp(14), Ui.dp(11), Ui.dp(14), Ui.dp(11));
        final TextView countedTv = Ui.tv(this, Ui.eg(0), 22f, Ui.INK, true);
        final TextView expectedTv = Ui.tv(this, "المفروض يكون معاك: " + Ui.eg(expectedCash), 12f, Ui.MUTED, false);
        final TextView diffTv = Ui.tv(this, "", 13f, Ui.MUTED, true);
        resultCard.addView(Ui.tv(this, "الفلوس اللي عدّيتها:", 11.5f, Ui.MUTED, true));
        resultCard.addView(countedTv);
        resultCard.addView(expectedTv);
        resultCard.addView(Ui.gap(this, 3));
        resultCard.addView(diffTv);
        content.addView(resultCard);
        content.addView(Ui.gap(this, 10));

        final EditText[] inputs = new EditText[denoms.length];
        final Runnable update = new Runnable() {
            @Override
            public void run() {
                double sum = 0;
                for (int i = 0; i < denoms.length; i++) {
                    sum += counts[i] * denoms[i];
                }
                sum = Db.r2(sum);
                countedTv.setText(Ui.eg(sum));
                double diff = Db.r2(sum - expectedCash);
                if (Math.abs(diff) < 0.01) {
                    diffTv.setText("مظبوط بالظبط ✓");
                    diffTv.setTextColor(Ui.GREEN);
                } else if (diff > 0) {
                    diffTv.setText("زيادة معاك: +" + Ui.eg(diff));
                    diffTv.setTextColor(Ui.CASH);
                } else {
                    diffTv.setText("عجز: " + Ui.eg(diff));
                    diffTv.setTextColor(Ui.DANGER);
                }
            }
        };

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout list = Ui.column(this);
        for (int i = 0; i < denoms.length; i++) {
            final int idx = i;
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(4), 0, Ui.dp(4));

            TextView label = Ui.tv(this, denoms[i] + " ج.م", 14.5f, Ui.INK, true);
            row.addView(label, new LinearLayout.LayoutParams(Ui.dp(74), ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView minus = Ui.pill(this, "−", Ui.PANEL, Ui.INK, 15f);
            minus.setPadding(Ui.dp(14), Ui.dp(6), Ui.dp(14), Ui.dp(6));
            row.addView(minus);
            row.addView(Ui.hgap(this, 6));

            final EditText cnt = Ui.input(this, "0", InputType.TYPE_CLASS_NUMBER, 15f);
            cnt.setGravity(Gravity.CENTER);
            cnt.setPadding(Ui.dp(6), Ui.dp(7), Ui.dp(6), Ui.dp(7));
            inputs[i] = cnt;
            row.addView(cnt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            row.addView(Ui.hgap(this, 6));
            TextView plus = Ui.pill(this, "+", Ui.GREEN_SOFT, Ui.GREEN, 15f);
            plus.setPadding(Ui.dp(14), Ui.dp(6), Ui.dp(14), Ui.dp(6));
            row.addView(plus);

            cnt.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void afterTextChanged(Editable s) {
                    counts[idx] = (int) Math.max(0, Math.round(Ui.parseNumber(s.toString())));
                    update.run();
                }
            });
            minus.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (counts[idx] > 0) {
                        counts[idx]--;
                        inputs[idx].setText(counts[idx] == 0 ? "" : String.valueOf(counts[idx]));
                    }
                }
            });
            plus.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    counts[idx]++;
                    inputs[idx].setText(String.valueOf(counts[idx]));
                }
            });
            list.addView(row);
        }
        sv.addView(list);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.44f);
        content.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxH));
        content.addView(Ui.gap(this, 10));

        TextView clearBtn = Ui.button(this, "تصفير الكل", Ui.PANEL, Ui.MUTED, 13.5f);
        clearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                for (int i = 0; i < denoms.length; i++) {
                    counts[i] = 0;
                    inputs[i].setText("");
                }
                update.run();
            }
        });
        content.addView(clearBtn);

        update.run();
        ref[0] = Ui.sheet(this, content, true);
        ref[0].show();
    }

    // #3 Ready-to-share WhatsApp settlement messages
    private String buildShopMessage(Db.ShiftRow shift, int shop, String name, Db.Totals t,
                                    List<Db.Adjustment> adjs, double adjSum) {
        StringBuilder sb = new StringBuilder();
        sb.append("تقفيلة ").append(name).append("\n");
        sb.append(Shift.label(shift.day)).append(" • شفت من ").append(Shift.time(shift.started)).append("\n");
        sb.append("──────────\n");
        sb.append("عدد الأوردرات: ").append(t.n).append("\n");
        sb.append("المبيعات: ").append(Ui.eg(t.sales)).append("\n");
        sb.append("التوصيل: ").append(Ui.eg(t.fee)).append("\n");
        if (t.discount > 0) {
            sb.append("بروموكود: ").append(Ui.eg(t.discount)).append("\n");
        }
        sb.append("الفيزا: ").append(Ui.eg(t.visa)).append("\n");
        sb.append("الكاش في إيدي: ").append(Ui.eg(Db.r2(t.cash + adjSum))).append("\n");
        if (adjs != null && !adjs.isEmpty()) {
            sb.append("تعديلات / مصاريف:\n");
            for (Db.Adjustment a : adjs) {
                String nt = a.note.length() > 0 ? a.note : (a.amount < 0 ? "خصم" : "زيادة");
                sb.append("• ").append(nt).append(": ").append(signedEg(a.amount)).append("\n");
            }
        }
        sb.append("──────────\n");
        sb.append("المستحق للمطعم: ").append(Ui.eg(Db.r2(t.net + adjSum)));
        if (shift.paid(shop)) {
            sb.append(" (مدفوع ✓)");
        }
        return sb.toString();
    }

    private String buildShiftMessage(Db.ShiftRow shift, Map<Integer, Db.Totals> byShop,
                                     Map<Integer, List<Db.Adjustment>> adjsByShop, Db.Totals all) {
        StringBuilder sb = new StringBuilder();
        sb.append("تقفيلة الشفت الكاملة\n");
        sb.append(Shift.label(shift.day)).append(" • من ").append(Shift.time(shift.started)).append("\n");
        double totalAdj = 0;
        for (Map.Entry<Integer, Db.Totals> e : byShop.entrySet()) {
            Db.Totals st = e.getValue();
            double aSum = sumAdj(adjsByShop.get(e.getKey()));
            if (st.n == 0 && aSum == 0) continue;
            totalAdj = Db.r2(totalAdj + aSum);
            sb.append("──────────\n");
            sb.append(Db.name(e.getKey())).append(" (").append(st.n).append(" أوردر)\n");
            sb.append("كاش: ").append(Ui.money(st.cash))
                    .append(" • فيزا: ").append(Ui.money(st.visa))
                    .append(" • توصيل: ").append(Ui.money(st.fee)).append("\n");
            if (st.discount > 0) {
                sb.append("بروموكود: ").append(Ui.eg(st.discount)).append("\n");
            }
            if (aSum != 0) {
                sb.append("تعديلات: ").append(signedEg(aSum)).append("\n");
            }
            sb.append("المستحق: ").append(Ui.eg(Db.r2(st.net + aSum)))
                    .append(shift.paid(e.getKey()) ? " (مدفوع ✓)" : "").append("\n");
        }
        sb.append("══════════\n");
        sb.append("إجمالي الأوردرات: ").append(all.n).append("\n");
        sb.append("إجمالي التوصيل: ").append(Ui.eg(all.fee)).append("\n");
        sb.append("إجمالي الفيزا: ").append(Ui.eg(all.visa)).append("\n");
        if (all.discount > 0) {
            sb.append("إجمالي البروموكود: ").append(Ui.eg(all.discount)).append("\n");
        }
        sb.append("الكاش في إيدي: ").append(Ui.eg(Db.r2(all.cash + totalAdj))).append("\n");
        sb.append("صافي الشفت للمطاعم: ").append(Ui.eg(Db.r2(all.net + totalAdj)));
        return sb.toString();
    }

    private static double sumAdj(List<Db.Adjustment> list) {
        if (list == null || list.isEmpty()) return 0;
        double s = 0;
        for (Db.Adjustment a : list) s += a.amount;
        return Db.r2(s);
    }

    private static String signedEg(double v) {
        double r = Db.r2(v);
        if (r > 0) return "\u200E+" + Ui.money(r) + "\u200E ج.م";
        return Ui.eg(r);
    }

    /** Bottom sheet showing orders in the currently open shift with dynamic filter chips and working Undo snackbar. */
    private void showShiftOrdersSheet(final Db.ShiftRow shift, final int initialShop) {
        final FrameLayout snackHost = new FrameLayout(this);
        final LinearLayout content = Ui.column(this);
        snackHost.addView(content);
        final Dialog[] ref = new Dialog[1];
        final int[] filter = {initialShop >= 0 ? Ui.F_SHOP_BASE + initialShop : Ui.F_ALL};

        final Runnable[] redraw = new Runnable[1];
        redraw[0] = new Runnable() {
            @Override
            public void run() {
                content.removeAllViews();
                List<Db.Order> raw = db.ordersOfShift(shift.id, Db.NEW);
                List<Db.Order> shown = new ArrayList<>();
                for (Db.Order o : raw) {
                    if (Ui.matchesFilter(o, filter[0])) {
                        shown.add(o);
                    }
                }

                LinearLayout head = Ui.row(MainActivity.this);
                head.setGravity(Gravity.CENTER_VERTICAL);
                head.addView(Ui.tv(MainActivity.this,
                        "أوردرات الشفت (" + shown.size() + ")", 17f, Ui.INK, true),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                FrameLayout closeBtn = Ui.iconBtn(MainActivity.this, "close", Ui.PANEL, Ui.MUTED, 0, 34, 16, "إغلاق");
                closeBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { if (ref[0] != null) ref[0].dismiss(); }
                });
                head.addView(closeBtn);
                content.addView(head);
                content.addView(Ui.gap(MainActivity.this, 10));

                content.addView(Ui.buildFilterChips(MainActivity.this, db, raw, filter[0], new Ui.FilterListener() {
                    @Override
                    public void onSelect(int filterId) {
                        filter[0] = filterId;
                        redraw[0].run();
                    }
                }));
                content.addView(Ui.gap(MainActivity.this, 10));

                ScrollView listScroll = new ScrollView(MainActivity.this);
                listScroll.setVerticalScrollBarEnabled(false);
                LinearLayout list = Ui.column(MainActivity.this);
                int estDp = 40;
                if (shown.isEmpty()) {
                    list.addView(Ui.tv(MainActivity.this, "مفيش أوردرات في الفلتر ده", 13f, Ui.MUTED, false));
                    estDp = 64;
                } else {
                    for (final Db.Order o : shown) {
                        estDp += 84 + (o.isSplit() ? 22 : 0) + (o.note != null && o.note.trim().length() > 0 ? 22 : 0);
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
                                askDeleteFromSheet(o, snackHost, redraw[0]);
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
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.min(maxH, Ui.dp(estDp))));
            }
        };

        redraw[0].run();
        ref[0] = Ui.sheet(this, snackHost, false);
        ref[0].show();
    }

    private void askDeleteFromSheet(final Db.Order o, final FrameLayout snackHost, final Runnable refreshSheet) {
        AlertDialog.Builder b = Ui.dialog(this, "تمسح الأوردر " + o.invoice + "؟");
        b.setMessage(Db.name(o.shop) + " • " + Ui.eg(o.payable())
                + (o.discount > 0 ? " (بعد خصم " + Ui.money(o.discount) + ")" : ""));
        b.setPositiveButton("امسح", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                db.deleteOrder(o.id);
                refreshSheet.run();
                render(true);
                Ui.snack(snackHost, MainActivity.this, "اتمسح أوردر " + o.invoice, "تراجع", new Runnable() {
                    @Override
                    public void run() {
                        db.restoreOrder(o);
                        refreshSheet.run();
                        render(true);
                    }
                });
            }
        });
        b.setNegativeButton("لأ", null);
        b.show();
    }

    /** Fast 1-handed modal bottom sheet to add an order with split payment & change calculator. */
    private void showQuickAddSheet() {
        final List<Db.Shop> activeShops = db.activeShops();
        int initialShop = Prefs.shop(this);
        if (!db.isShopActive(initialShop)) {
            initialShop = db.firstActiveShopId();
        }
        final int[] shop = {initialShop};
        final int[] zone = {-1};
        final int[] payMode = {Db.PAY_CASH};

        LinearLayout content = Ui.column(this);
        final Dialog[] ref = new Dialog[1];

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "إضافة سريعة", 18f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout expandBtn = Ui.iconBtn(this, "expand", Ui.PANEL, Ui.MUTED, 0, 34, 16, "فتح الشاشة الكاملة");
        expandBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (ref[0] != null) ref[0].dismiss();
                startActivity(new Intent(MainActivity.this, FormActivity.class));
            }
        });
        head.addView(expandBtn);
        head.addView(Ui.hgap(this, 6));

        FrameLayout closeBtn = Ui.iconBtn(this, "close", Ui.PANEL, Ui.MUTED, 0, 34, 16, "إغلاق");
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (ref[0] != null) ref[0].dismiss(); }
        });
        head.addView(closeBtn);
        content.addView(head);
        content.addView(Ui.gap(this, 8));

        ScrollView sheetScroll = new ScrollView(this);
        sheetScroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.column(this);

        // Dynamic shop tabs
        LinearLayout tabs = Ui.row(this);
        final List<TextView> shopBtns = new ArrayList<>();
        boolean scrollShops = activeShops.size() > 2;
        for (int i = 0; i < activeShops.size(); i++) {
            final Db.Shop s = activeShops.get(i);
            TextView tab = Ui.pill(this, s.name, Ui.PANEL, Ui.INK, 13.5f);
            tab.setPadding(scrollShops ? Ui.dp(16) : 0, Ui.dp(9), scrollShops ? Ui.dp(16) : 0, Ui.dp(9));
            LinearLayout.LayoutParams lp = scrollShops
                    ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) tabs.addView(Ui.hgap(this, 8));
            tabs.addView(tab, lp);
            shopBtns.add(tab);
        }
        if (scrollShops) {
            HorizontalScrollView shv = new HorizontalScrollView(this);
            shv.setHorizontalScrollBarEnabled(false);
            shv.addView(tabs);
            body.addView(shv);
        } else {
            body.addView(tabs);
        }
        body.addView(Ui.gap(this, 9));

        LinearLayout numRow = Ui.row(this);
        LinearLayout invCol = Ui.column(this);
        invCol.addView(Ui.tv(this, "رقم الأوردر", 11.5f, Ui.MUTED, true));
        final EditText invEt = qField("1042", InputType.TYPE_CLASS_NUMBER);
        invCol.addView(invEt);
        LinearLayout totCol = Ui.column(this);
        totCol.addView(Ui.tv(this, "الإجمالي (ج.م)", 11.5f, Ui.MUTED, true));
        final EditText totEt = qField("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        totCol.addView(totEt);
        numRow.addView(invCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        numRow.addView(Ui.hgap(this, 8));
        numRow.addView(totCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(numRow);
        body.addView(Ui.gap(this, 9));

        body.addView(Ui.tv(this, "المنطقة", 11.5f, Ui.MUTED, true));
        body.addView(Ui.gap(this, 5));
        HorizontalScrollView zh = new HorizontalScrollView(this);
        zh.setHorizontalScrollBarEnabled(false);
        final LinearLayout zoneRow = Ui.row(this);
        zh.addView(zoneRow);
        body.addView(zh);
        body.addView(Ui.gap(this, 9));

        LinearLayout feePayRow = Ui.row(this);
        feePayRow.setGravity(Gravity.BOTTOM);
        LinearLayout feeCol = Ui.column(this);
        feeCol.addView(Ui.tv(this, "التوصيل", 11.5f, Ui.MUTED, true));
        final EditText feeEt = qField("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        feeCol.addView(feeEt);
        feePayRow.addView(feeCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.75f));
        feePayRow.addView(Ui.hgap(this, 8));

        LinearLayout payCol = Ui.column(this);
        payCol.addView(Ui.tv(this, "الدفع", 11.5f, Ui.MUTED, true));
        LinearLayout payRow = Ui.row(this);
        payRow.setPadding(0, Ui.dp(5), 0, 0);
        final TextView pCash = Ui.pill(this, "كاش", Ui.PANEL, Ui.INK, 12f);
        final TextView pVisa = Ui.pill(this, "فيزا", Ui.PANEL, Ui.INK, 12f);
        final TextView pSplit = Ui.pill(this, "مقسّم", Ui.PANEL, Ui.INK, 12f);
        pCash.setPadding(0, Ui.dp(9), 0, Ui.dp(9));
        pVisa.setPadding(0, Ui.dp(9), 0, Ui.dp(9));
        pSplit.setPadding(0, Ui.dp(9), 0, Ui.dp(9));
        payRow.addView(pCash, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        payRow.addView(Ui.hgap(this, 4));
        payRow.addView(pVisa, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        payRow.addView(Ui.hgap(this, 4));
        payRow.addView(pSplit, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        payCol.addView(payRow);
        feePayRow.addView(payCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.65f));
        body.addView(feePayRow);

        // #8 Split payment row (shown only when split selected)
        final LinearLayout splitRow = Ui.column(this);
        splitRow.setPadding(0, Ui.dp(7), 0, 0);
        final EditText visaPartEt = qField("الجزء المدفوع فيزا", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final TextView splitHint = Ui.tv(this, "", 11.5f, Ui.INFO, true);
        splitRow.addView(visaPartEt);
        splitRow.addView(splitHint);
        splitRow.setVisibility(View.GONE);
        body.addView(splitRow);

        body.addView(Ui.gap(this, 8));
        LinearLayout discRow = Ui.row(this);
        LinearLayout discCol = Ui.column(this);
        discCol.addView(Ui.tv(this, "خصم بروموكود", 11.5f, Ui.CASH, true));
        final EditText discEt = qField("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        discCol.addView(discEt);
        discRow.addView(discCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
        discRow.addView(Ui.hgap(this, 8));
        LinearLayout noteCol = Ui.column(this);
        noteCol.addView(Ui.tv(this, "ملاحظة (اختياري)", 11.5f, Ui.MUTED, true));
        final EditText noteEt = qField("مثال: خصم يكمل", InputType.TYPE_CLASS_TEXT);
        noteCol.addView(noteEt);
        discRow.addView(noteCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        body.addView(discRow);

        // #1 Compact change calculator inside Quick-Add
        final LinearLayout changeRow = Ui.row(this);
        changeRow.setGravity(Gravity.CENTER_VERTICAL);
        changeRow.setPadding(0, Ui.dp(8), 0, 0);
        final EditText paidEt = qField("العميل دفع كام؟", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final TextView changeTv = Ui.tv(this, "", 12f, Ui.GREEN, true);
        changeRow.addView(paidEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        changeRow.addView(Ui.hgap(this, 8));
        changeRow.addView(changeTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(changeRow);

        sheetScroll.addView(body);
        int maxBodyH = (int) (getResources().getDisplayMetrics().heightPixels * 0.56f);
        content.addView(sheetScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(Ui.gap(this, 10));
        // Cap scroll height politely on smaller screens
        if (sheetScroll.getLayoutParams() != null) {
            sheetScroll.post(new Runnable() {
                @Override
                public void run() {
                    if (sheetScroll.getHeight() > maxBodyH) {
                        sheetScroll.getLayoutParams().height = maxBodyH;
                        sheetScroll.requestLayout();
                    }
                }
            });
        }

        final Runnable updateHints = new Runnable() {
            @Override
            public void run() {
                double amt = Ui.parseNumber(totEt.getText().toString());
                double disc = Ui.parseNumber(discEt.getText().toString());
                double payable = Db.r2(Math.max(0, amt - disc));
                double cashNeed = payable;
                if (payMode[0] == Db.PAY_SPLIT) {
                    double vp = Ui.parseNumber(visaPartEt.getText().toString());
                    double cp = Db.r2(payable - vp);
                    if (amt <= 0) {
                        splitHint.setText("");
                    } else if (vp <= 0 || vp >= payable) {
                        splitHint.setText("جزء الفيزا لازم أقل من " + Ui.eg(payable));
                        splitHint.setTextColor(Ui.DANGER);
                    } else {
                        splitHint.setText("الباقي كاش: " + Ui.eg(cp));
                        splitHint.setTextColor(Ui.INFO);
                    }
                    cashNeed = Math.max(0, cp);
                } else if (payMode[0] == Db.PAY_VISA) {
                    cashNeed = 0;
                }
                double paid = Ui.parseNumber(paidEt.getText().toString());
                if (paid > 0 && cashNeed > 0) {
                    double diff = Db.r2(paid - cashNeed);
                    changeTv.setText(diff >= 0 ? "الباقي: " + Ui.eg(diff) : "ناقص: " + Ui.eg(-diff));
                    changeTv.setTextColor(diff >= 0 ? Ui.GREEN : Ui.DANGER);
                } else {
                    changeTv.setText("حاسبة الباقي");
                    changeTv.setTextColor(Ui.MUTED);
                }
            }
        };
        TextWatcher hw = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { updateHints.run(); }
        };
        totEt.addTextChangedListener(hw);
        discEt.addTextChangedListener(hw);
        visaPartEt.addTextChangedListener(hw);
        paidEt.addTextChangedListener(hw);

        final Runnable paintShops = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < activeShops.size(); i++) {
                    Db.Shop s = activeShops.get(i);
                    boolean on = shop[0] == s.id;
                    TextView tv = shopBtns.get(i);
                    tv.setBackground(Ui.ripple(on ? Ui.shopColor(s.id) : Ui.PANEL, 12, 0, 0));
                    tv.setTextColor(on ? Ui.ON_ACCENT : Ui.INK);
                }
            }
        };
        final Runnable paintPay = new Runnable() {
            @Override
            public void run() {
                pCash.setBackground(Ui.ripple(payMode[0] == Db.PAY_CASH ? Ui.CASH : Ui.PANEL, 11, 0, 0));
                pCash.setTextColor(payMode[0] == Db.PAY_CASH ? Ui.ON_ACCENT : Ui.INK);
                pVisa.setBackground(Ui.ripple(payMode[0] == Db.PAY_VISA ? Ui.VISA : Ui.PANEL, 11, 0, 0));
                pVisa.setTextColor(payMode[0] == Db.PAY_VISA ? Ui.ON_ACCENT : Ui.INK);
                pSplit.setBackground(Ui.ripple(payMode[0] == Db.PAY_SPLIT ? Ui.INFO : Ui.PANEL, 11, 0, 0));
                pSplit.setTextColor(payMode[0] == Db.PAY_SPLIT ? Ui.ON_ACCENT : Ui.INK);
                splitRow.setVisibility(payMode[0] == Db.PAY_SPLIT ? View.VISIBLE : View.GONE);
                changeRow.setVisibility(payMode[0] == Db.PAY_VISA ? View.GONE : View.VISIBLE);
                updateHints.run();
            }
        };
        final Runnable[] paintZones = new Runnable[1];
        paintZones[0] = new Runnable() {
            @Override
            public void run() {
                zoneRow.removeAllViews();
                final List<Db.Zone> zs = db.zonesOfShop(MainActivity.this, shop[0]);
                int accent = Ui.shopColor(shop[0]);
                for (int i = 0; i < zs.size(); i++) {
                    final int idx = i;
                    final Db.Zone z = zs.get(i);
                    boolean on = zone[0] == idx;
                    TextView chip = Ui.pill(MainActivity.this, z.chipText(),
                            on ? accent : Ui.PANEL, on ? Ui.ON_ACCENT : Ui.INK, 12f);
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            zone[0] = idx;
                            feeEt.setText(Ui.money(z.fee));
                            paintZones[0].run();
                        }
                    });
                    if (i > 0) zoneRow.addView(Ui.hgap(MainActivity.this, 6));
                    zoneRow.addView(chip);
                }
            }
        };

        for (int i = 0; i < activeShops.size(); i++) {
            final int sid = activeShops.get(i).id;
            shopBtns.get(i).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (shop[0] != sid) {
                        shop[0] = sid;
                        List<Db.Zone> zs = db.zonesOfShop(MainActivity.this, shop[0]);
                        if (zone[0] >= 0) {
                            if (zone[0] < zs.size()) {
                                feeEt.setText(Ui.money(zs.get(zone[0]).fee));
                            } else {
                                zone[0] = -1;
                                feeEt.setText("");
                            }
                        }
                        paintShops.run();
                        paintZones[0].run();
                    }
                }
            });
        }
        pCash.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { payMode[0] = Db.PAY_CASH; paintPay.run(); }
        });
        pVisa.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { payMode[0] = Db.PAY_VISA; paintPay.run(); }
        });
        pSplit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { payMode[0] = Db.PAY_SPLIT; paintPay.run(); }
        });
        paintShops.run();
        paintPay.run();
        paintZones[0].run();

        final TextView saveBtn = Ui.button(this, "حفظ الأوردر", Ui.ACCENT, Ui.ON_ACCENT, 15.5f);
        saveBtn.setPadding(Ui.dp(16), Ui.dp(13), Ui.dp(16), Ui.dp(13));
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Ui.OrderDraft d = new Ui.OrderDraft();
                String err = Ui.validateOrder(
                        invEt.getText().toString(),
                        totEt.getText().toString(),
                        discEt.getText().toString(),
                        feeEt.getText().toString(),
                        payMode[0],
                        visaPartEt.getText().toString(),
                        noteEt.getText().toString(),
                        d);
                if (err != null) {
                    Ui.toast(MainActivity.this, err);
                    return;
                }
                saveBtn.setEnabled(false);
                long now = System.currentTimeMillis();
                Db.ShiftRow open = db.openShift();
                String day = open != null ? open.day : Shift.today();
                boolean dup = db.looksDuplicate(shop[0], d.invoice, day);
                long shiftId = db.ensureShift();
                db.addOrder(shiftId, shop[0], d.invoice, d.total, d.discount, d.fee,
                        Math.max(0, zone[0] + 1), d.payMode, d.visaAmount, now,
                        dup ? Db.REVIEW : Db.NEW, d.note);
                Prefs.setShop(MainActivity.this, shop[0]);
                if (ref[0] != null) ref[0].dismiss();
                pulseNextShop = true;
                lastToggledShop = shop[0];
                render(true);
                Ui.toast(MainActivity.this, Ui.savedOrderToast(d, dup));
            }
        });
        content.addView(saveBtn);

        ref[0] = Ui.sheet(this, content, true);
        ref[0].show();
    }

    private EditText qField(String hint, int type) {
        EditText e = Ui.input(this, hint, type, 15f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(4);
        e.setLayoutParams(lp);
        return e;
    }

    private void renderBottomDock() {
        fabHost.removeAllViews();
        LinearLayout fab = Ui.row(this);
        fab.setBackground(Ui.ripple(Ui.ACCENT, 99, 0, 0));
        fab.setGravity(Gravity.CENTER);
        fab.setPadding(Ui.dp(18), Ui.dp(12), Ui.dp(20), Ui.dp(12));
        fab.setElevation(Ui.dp(6));
        fab.setClickable(true);
        fab.addView(Ui.icon(this, "plus", Ui.ON_ACCENT, 18));
        fab.addView(Ui.hgap(this, 6));
        TextView fabLabel = Ui.tv(this, "أوردر", 14.5f, Ui.ON_ACCENT, true);
        fabLabel.setGravity(Gravity.CENTER);
        fab.addView(fabLabel);
        fab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQuickAddSheet();
            }
        });
        fabHost.addView(fab);

        bottomDock.removeAllViews();
        bottomDock.setBackgroundColor(Ui.CARD);
        bottomDock.addView(Ui.bottomNav(this, Ui.TAB_HOME));
    }

    private void askOpen() {
        AlertDialog.Builder b = Ui.dialog(this, "تبدأ شفت؟");
        b.setMessage("الشفت هيبدأ من دلوقتي، وكل أوردر بعده هيتحسب عليه.");
        b.setPositiveButton("ابدأ", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                db.startShift();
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
                + Ui.eg(t.net)
                + (t.discount > 0 ? " (منها بروموكود " + Ui.eg(t.discount) + " يتسوّى مع المطعم • كاش في إيدك " + Ui.eg(t.cash) + ")" : "")
                + ".\nوبعدها الأرقام على الشاشة ترجع صفر.");
        b.setPositiveButton("تقفيل", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                doClose(shift, false);
            }
        });
        // #6 Convenient one-tap close & open new shift option
        b.setNeutralButton("تقفيل وفتح جديد", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                doClose(shift, true);
            }
        });
        b.setNegativeButton("لأ", (DialogInterface.OnClickListener) null);
        b.show();
    }

    private void askCloseAndOpen(final Db.ShiftRow shift) {
        int pending = db.pendingCount(shift.id);
        if (pending > 0) {
            AlertDialog.Builder b = Ui.dialog(this, "مش هقفل دلوقتي");
            b.setMessage("لسه فيه " + pending + " أوردر في «المراجعة». حددهم الأول وبعدها قفّل وافتح شفت جديد.");
            b.setPositiveButton("تمام", (DialogInterface.OnClickListener) null);
            b.show();
            return;
        }
        Db.Totals t = db.totalsOfShift(shift.id);
        AlertDialog.Builder b = Ui.dialog(this, "تقفيل " + Shift.label(shift.day) + " وفتح النهاردة؟");
        b.setMessage("هيتحفظ شفت امبارح (" + t.n + " أوردر • " + Ui.eg(t.net) + ") على تاريخ "
                + Shift.label(shift.day) + "، ويتفتح شفت جديد بتاريخ النهاردة فوراً.");
        b.setPositiveButton("تقفيل وفتح جديد", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                doClose(shift, true);
            }
        });
        b.setNegativeButton("لأ", (DialogInterface.OnClickListener) null);
        b.show();
    }

    private void doClose(Db.ShiftRow shift, boolean openNew) {
        Db.ShiftRow fresh = db.shift(shift.id);
        if (fresh == null || fresh.closed != 0) {
            render(false);
            return;
        }
        Db.Totals t = db.totalsOfShift(shift.id);
        String label = t.n == 0 ? null : "تقفيلة " + Shift.label(shift.day) + " - " + Shift.time(System.currentTimeMillis());
        if (openNew) {
            db.closeAndStartShift(shift.id, t.n == 0 ? null : t, label);
            if (t.n > 0) Exporter.backup(this);
            notice = "اتقفل شفت " + Shift.label(shift.day) + " وفتحنا شفت جديد لليوم ✓";
        } else {
            db.closeShift(shift.id, t.n == 0 ? null : t, label);
            if (t.n > 0) Exporter.backup(this);
            notice = t.n == 0
                    ? "الشفت اتقفل — مفيش أوردرات تتحفظ."
                    : "اتقفلت وحفظت التقفيلة ✓ — " + t.n + " أوردر، والمستحق للمطاعم " + Ui.eg(t.net)
                    + (t.discount > 0 ? " (بروموكود: " + Ui.eg(t.discount) + " • كاش في إيدك: " + Ui.eg(t.cash) + ")" : "")
                    + ". الأرقام رجعت صفر.";
        }
        render(true);
    }
}
