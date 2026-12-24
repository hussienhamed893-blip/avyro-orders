package com.avyro.orders2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The screen he looks at every shift: clear summary, calm shop cards, and sticky quick actions. */
public class MainActivity extends Activity {

    private static final long HOUR = 3600000L;
    private static final long IDLE = 4 * HOUR;
    private static final long LATE = 2 * HOUR;

    private Db db;
    private LinearLayout shell;
    private ScrollView scroll;
    private LinearLayout root;
    private LinearLayout bottomDock;
    private String notice;

    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable clock = new Runnable() {
        @Override
        public void run() {
            render();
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

            shell = Ui.column(this);
            shell.setBackgroundColor(Ui.BG);

            scroll = new ScrollView(this);
            scroll.setVerticalScrollBarEnabled(false);
            root = Ui.column(this);
            root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(16));
            scroll.addView(root);
            shell.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            bottomDock = Ui.column(this);
            shell.addView(bottomDock, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            setContentView(shell);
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
            if (shell != null) {
                shell.setBackgroundColor(Ui.BG);
            }
            render();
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

    private void render() {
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
        shiftBar(shift);
        shiftBanner(shift, all);
        root.addView(Ui.gap(this, 12));
        heroCard(b, z, all, shift);
        root.addView(Ui.gap(this, 14));
        shopsHeader();
        root.addView(Ui.gap(this, 10));
        shopCard(Db.name(Db.SHOP_B), b, shift, Db.SHOP_B);
        root.addView(Ui.gap(this, 10));
        shopCard(Db.name(Db.SHOP_Z), z, shift, Db.SHOP_Z);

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

    private void noticeCard(String text) {
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.ripple(Ui.GREEN_SOFT, 16, 0, 0));
        card.setPadding(Ui.dp(14), dp(11), Ui.dp(14), dp(11));
        card.addView(Ui.tv(this, text, 12.5f, Ui.GREEN, true));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                notice = null;
                render();
            }
        });
        root.addView(Ui.gap(this, 10));
        root.addView(card);
    }

    private void shiftBar(final Db.ShiftRow shift) {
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

        if (shift == null) {
            TextView open = Ui.pill(this, "ابدأ شفت", Ui.GREEN_SOFT, Ui.GREEN, 12f);
            open.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askOpen();
                }
            });
            bar.addView(open);
        } else {
            TextView close = Ui.pill(this, "تقفيل الشفت", Ui.DANGER_SOFT, Ui.DANGER, 12f);
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askClose(shift);
                }
            });
            bar.addView(close);
        }
        root.addView(bar);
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
                render();
            }
        });
        actions.addView(keep, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(actions);
        root.addView(Ui.gap(this, 10));
        root.addView(card);
    }

    private void heroCard(Db.Totals b, Db.Totals z, Db.Totals all, Db.ShiftRow shift) {
        double owed = 0;
        if (shift != null) {
            if (!shift.paid(Db.SHOP_B)) {
                owed += b.net;
            }
            if (!shift.paid(Db.SHOP_Z)) {
                owed += z.net;
            }
        }
        double mainValue = shift != null ? Db.r2(owed) : all.net;
        String mainLabel = shift != null ? "المتبقي عليك للمطاعم" : "إجمالي الشفت";

        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.CARD, 22, Ui.LINE, 1));
        card.setPadding(Ui.dp(16), Ui.dp(15), Ui.dp(16), Ui.dp(15));

        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.TOP);
        LinearLayout leftCol = Ui.column(this);
        leftCol.addView(Ui.tv(this, mainLabel, 12f, Ui.MUTED, true));
        TextView big = Ui.tv(this, Ui.eg(mainValue), 27f, mainValue > 0 ? Ui.INK : Ui.GREEN, true);
        leftCol.addView(big);
        top.addView(leftCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView feeChip = Ui.pill(this, Ui.eg(all.fee) + " توصيل", Ui.GREEN_SOFT, Ui.GREEN, 12f);
        feeChip.setClickable(false);
        top.addView(feeChip);
        card.addView(top);

        card.addView(Ui.gap(this, 12));

        LinearLayout pair = Ui.row(this);
        pair.addView(summaryTile("الكاش", Ui.eg(all.cash), Ui.CASH),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pair.addView(Ui.hgap(this, 8));
        pair.addView(summaryTile("الفيزا", Ui.eg(all.visa), Ui.VISA),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(pair);

        if (Prefs.counts(this)) {
            card.addView(Ui.gap(this, 10));
            card.addView(Ui.divider(this));
            card.addView(Ui.gap(this, 4));
            card.addView(Ui.line(this, "إجمالي المبيعات", Ui.eg(all.sales), Ui.MUTED, Ui.INK, false));
            card.addView(Ui.line(this, "صافي الشفت", Ui.eg(all.net), Ui.MUTED, Ui.INK, false));
            card.addView(Ui.line(this, "عدد الأوردرات", String.valueOf(all.n), Ui.MUTED, Ui.INK, true));
        }

        // Integrated shift challenge bar
        int target = Prefs.target(this);
        int pct = Math.min(100, target <= 0 ? 0 : Math.round((all.n * 100f) / target));
        int rem = Math.max(0, target - all.n);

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
        float done = Math.min(1f, target <= 0 ? 0f : (float) all.n / target);
        if (done > 0f) {
            View fill = new View(this);
            fill.setBackground(Ui.box(all.n >= target ? Ui.GREEN : Ui.INFO, 99, 0, 0));
            bar.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(7), done));
        }
        if (done < 1f) {
            bar.addView(new View(this), new LinearLayout.LayoutParams(0, Ui.dp(7), 1f - done));
        }
        card.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(7)));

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

    private void shopsHeader() {
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(2), 0, Ui.dp(2), 0);
        head.addView(Ui.tv(this, "المطاعم", 13.5f, Ui.MUTED, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boolean expanded = Prefs.counts(this);
        TextView toggle = Ui.pill(this, expanded ? "ملخص" : "تفاصيل", Ui.PANEL, Ui.INK, 12f);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setCounts(MainActivity.this, !Prefs.counts(MainActivity.this));
                render();
            }
        });
        head.addView(toggle);
        root.addView(head);
    }

    private void shopCard(String name, Db.Totals t, final Db.ShiftRow shift, final int shop) {
        boolean paid = shift != null && shift.paid(shop);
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

        // Header: name + count chip | due amount + paid badge
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout nameCol = Ui.column(this);
        LinearLayout titleRow = Ui.row(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(Ui.tv(this, name, 15.5f, Ui.INK, true));
        titleRow.addView(Ui.hgap(this, 6));
        TextView countChip = Ui.tv(this, String.valueOf(t.n), 12f, Ui.MUTED, true);
        countChip.setBackground(Ui.box(Ui.PANEL, 99, 0, 0));
        countChip.setPadding(Ui.dp(8), Ui.dp(1), Ui.dp(8), Ui.dp(1));
        titleRow.addView(countChip);
        nameCol.addView(titleRow);
        nameCol.addView(Ui.tv(this, "المستحق للمطعم", 12f, Ui.MUTED, false));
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

        if (shift != null) {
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
                    render();
                }
            });
            foot.addView(pay);
            inner.addView(foot);
        }

        wrap.addView(inner, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(wrap);
    }

    private void renderBottomDock(int pending) {
        bottomDock.removeAllViews();
        bottomDock.setBackgroundColor(Ui.CARD);
        bottomDock.addView(Ui.divider(this));

        LinearLayout pad = Ui.column(this);
        pad.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(8));

        // Primary sticky CTA button with vector plus icon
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
                startActivity(new Intent(MainActivity.this, FormActivity.class));
            }
        });
        pad.addView(cta);

        pad.addView(Ui.gap(this, 8));

        // Clean 5-icon navigation bar
        LinearLayout nav = Ui.row(this);
        nav.addView(navItem("home", "اليوم", true, 0, null), navWeight());
        nav.addView(navItem("calendar", "التقويم", false, 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CalendarActivity.class));
            }
        }), navWeight());
        nav.addView(navItem("search", "بحث", false, 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SearchActivity.class));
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

    private static int dp(float v) {
        return Ui.dp(v);
    }

    private void askOpen() {
        AlertDialog.Builder b = Ui.dialog(this, "تبدأ شفت؟");
        b.setMessage("الشفت هيبدأ من دلوقتي، وكل أوردر بعده هيتحسب عليه.");
        b.setPositiveButton("ابدأ", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                db.startShift();
                render();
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
            render();
            return;
        }
        Db.Totals t = db.totalsOfShift(shift.id);
        if (t.n == 0) {
            db.closeShift(shift.id, null, null);
            notice = "الشفت اتقفل — مفيش أوردرات تتحفظ.";
            render();
            return;
        }
        String label = "تقفيلة " + Shift.label(shift.day) + " - " + Shift.time(System.currentTimeMillis());
        db.closeShift(shift.id, t, label);
        Exporter.backup(this);
        notice = "اتقفلت وحفظت التقفيلة ✓ — " + t.n + " أوردر، والمستحق للمطاعم " + Ui.eg(t.net)
                + ". الأرقام رجعت صفر.";
        render();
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
        Exporter.backup(this);
        notice = "الشفت اتقفل لوحده بعد 4 ساعات من غير أوردر — التقفيلة محفوظة.";
    }
}
