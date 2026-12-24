package com.avyro.orders2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The screen he looks at every shift: the open shift's numbers, and one button to add an order. */
public class MainActivity extends Activity {

    private static final long HOUR = 3600000L;
    private static final long IDLE = 4 * HOUR;
    private static final long LATE = 2 * HOUR;

    private Db db;
    private LinearLayout root;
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
            db = Db.get(this);
            int released = db.releaseFalseDuplicates();
            if (released > 0) {
                notice = "رجّعت " + released + " أوردر من «المراجعة» — كانوا نفس رقم أوردر بس في يوم تاني.";
            }
            ScrollView scroll = new ScrollView(this);
            scroll.setBackgroundColor(Ui.BG);
            root = Ui.column(this);
            root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(26));
            scroll.addView(root);
            setContentView(scroll);
        } catch (Throwable error) {
            Crash.report(this, error, false);
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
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
        root.addView(Ui.gap(this, 14));
        shiftRow(shift);
        shiftBanner(shift, all);
        root.addView(Ui.gap(this, 14));
        challengeCard(all);

        root.addView(Ui.gap(this, 12));
        shopCard(Db.name(Db.SHOP_B), b, shift, Db.SHOP_B);
        root.addView(Ui.gap(this, 12));
        shopCard(Db.name(Db.SHOP_Z), z, shift, Db.SHOP_Z);
        root.addView(Ui.gap(this, 12));
        totalCard(b, z, all, shift);
        root.addView(Ui.gap(this, 18));
        newOrderButton();
        root.addView(Ui.gap(this, 12));
        toolsRow();
    }

    private void header(Db.ShiftRow shift) {
        LinearLayout row = Ui.row(this);
        LinearLayout col = Ui.column(this);
        col.addView(Ui.tv(this, "الأوردرات", 24f, Ui.INK, true));
        String day = shift != null ? shift.day : Shift.today();
        String sub = Shift.label(day);
        if (shift != null) {
            sub = sub + " • بدأ " + Shift.time(shift.started);
        }
        col.addView(Ui.tv(this, sub, 13f, Ui.MUTED, false));
        col.addView(Ui.tv(this, Shift.clock(System.currentTimeMillis()), 12f, Ui.MUTED, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = Ui.pill(this, "✓ على الموبايل", Ui.GREEN_SOFT, Ui.GREEN, 11f);
        badge.setClickable(false);
        row.addView(badge);
        root.addView(row);
    }

    private void noticeCard(String text) {
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.GREEN_SOFT, 18, 0, 0));
        card.addView(Ui.tv(this, text, 13f, Ui.GREEN, true));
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

    private void shiftRow(final Db.ShiftRow shift) {
        LinearLayout row = Ui.row(this);
        if (shift == null) {
            TextView open = Ui.button(this, "ابدأ شفت", Ui.GREEN, Ui.ON_ACCENT, 15f);
            open.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askOpen();
                }
            });
            row.addView(open);
            TextView hint = Ui.tv(this, "مفيش شفت مفتوح — أول أوردر يفتح واحد لوحده", 11f, Ui.MUTED, false);
            hint.setPadding(Ui.dp(10), 0, 0, 0);
            row.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        } else {
            TextView close = Ui.button(this, "اقفل اليوم", Ui.DANGER_SOFT, Ui.DANGER, 15f);
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askClose(shift);
                }
            });
            row.addView(close);
            TextView hint = Ui.tv(this, "الشفت مفتوح من " + Shift.time(shift.started), 11f, Ui.MUTED, false);
            hint.setPadding(Ui.dp(10), 0, 0, 0);
            row.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(row);
    }

    /**
     * One banner, two strengths: quiet after an hour without an order, and a real call to close
     * once the shift is clearly over. Never a system notification, so no permission is needed.
     */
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
        card.addView(Ui.tv(this, "آخر أوردر كان من " + hours + " — الأرقام لسه متسجلة على الشفت.", 11f, Ui.WARN, false));
        card.addView(Ui.gap(this, 10));
        LinearLayout actions = Ui.row(this);
        if (late) {
            TextView close = Ui.button(this, "اقفل اليوم", Ui.DANGER, Ui.ON_ACCENT, 13f);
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
        keep.setBackground(Ui.box(Ui.CARD, 14, Ui.LINE, 1));
        keep.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                db.keepAlive(shift.id);
                render();
            }
        });
        actions.addView(keep, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(actions);
        root.addView(Ui.gap(this, 8));
        root.addView(card);
    }

    private void challengeCard(Db.Totals all) {
        int target = Prefs.target(this);
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);
        row.addView(Ui.tv(this, "تحدي الشفت", 13f, Ui.MUTED, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.tv(this, all.n + " / " + target, 17f, Ui.INK, true));
        card.addView(row);
        card.addView(Ui.gap(this, 8));

        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.box(Ui.LINE, 6, 0, 0));
        float done = Math.min(1f, target <= 0 ? 0f : (float) all.n / target);
        if (done > 0f) {
            View fill = new View(this);
            fill.setBackground(Ui.box(all.n >= target ? Ui.GREEN : Ui.INFO, 6, 0, 0));
            bar.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(8), done));
        }
        if (done < 1f) {
            bar.addView(new View(this), new LinearLayout.LayoutParams(0, Ui.dp(8), 1f - done));
        }
        card.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(8)));

        int streak = db.streak(target);
        if (streak >= 2) {
            TextView s = Ui.tv(this, streak + " أيام ورا بعض", 11f, Ui.MUTED, false);
            s.setPadding(0, Ui.dp(6), 0, 0);
            card.addView(s);
        }
        root.addView(card);
    }

    private void shopCard(String name, Db.Totals t, final Db.ShiftRow shift, final int shop) {
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.CARD, 18, Ui.shopColor(shop), 1.5f));
        boolean paid = shift != null && shift.paid(shop);
        LinearLayout head = Ui.row(this);
        head.addView(Ui.tv(this, name, 16f, Ui.shopColor(shop), true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.tv(this, paid ? "مدفوع ✓" : "المطلوب للمطعم", 11f, paid ? Ui.GREEN : Ui.MUTED, paid));
        card.addView(head);
        card.addView(Ui.tv(this, Ui.eg(t.net), 23f, t.net > 0 ? Ui.shopColor(shop) : Ui.MUTED, true));
        card.addView(Ui.gap(this, 4));
        card.addView(Ui.divider(this));
        card.addView(Ui.line(this, "المبيعات", Ui.eg(t.sales), Ui.INK, false));
        card.addView(Ui.line(this, "التوصيل", Ui.eg(t.fee), Ui.DANGER, false));
        card.addView(Ui.line(this, "فيزا", Ui.eg(t.visa), Ui.VISA, false));
        card.addView(Ui.line(this, "كاش", Ui.eg(t.cash), Ui.CASH, true));
        if (Prefs.counts(this)) {
            card.addView(Ui.line(this, "عدد الأوردرات", String.valueOf(t.n), Ui.MUTED, false));
        }
        if (shift != null) {
            card.addView(Ui.gap(this, 10));
            TextView pay = Ui.button(this, paid ? "مدفوع ✓ — تراجع" : "دفعت للمطعم", paid ? Ui.GREEN : Ui.CARD, paid ? Ui.ON_ACCENT : Ui.INK, 13f);
            if (!paid) {
                pay.setBackground(Ui.box(Ui.CARD, 14, Ui.shopColor(shop), 1));
                pay.setTextColor(Ui.shopColor(shop));
            }
            pay.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    db.setPaid(shift.id, shop, !shift.paid(shop));
                    render();
                }
            });
            card.addView(pay);
        }
        root.addView(card);
    }

    private void totalCard(Db.Totals b, Db.Totals z, Db.Totals all, Db.ShiftRow shift) {
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.box(Ui.PANEL, 18, Ui.LINE, 1));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.tv(this, "إجمالي الشفت", 13f, Ui.MUTED, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView toggle = Ui.pill(this, Prefs.counts(this) ? "إخفاء" : "عرض", 0x22FFFFFF, Ui.INK, 11f);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setCounts(MainActivity.this, !Prefs.counts(MainActivity.this));
                render();
            }
        });
        head.addView(toggle);
        card.addView(head);
        card.addView(Ui.tv(this, Ui.eg(all.net), 26f, Ui.INK, true));
        card.addView(Ui.gap(this, 4));
        card.addView(Ui.line(this, "إجمالي الفيزا", Ui.eg(all.visa), Ui.MUTED, Ui.INK, false));
        card.addView(Ui.line(this, "الباقي كاش", Ui.eg(all.cash), Ui.MUTED, Ui.CASH, false));
        if (shift != null) {
            double owed = 0;
            if (!shift.paid(Db.SHOP_B)) {
                owed += b.net;
            }
            if (!shift.paid(Db.SHOP_Z)) {
                owed += z.net;
            }
            card.addView(Ui.line(this, "لسه مستحق للمطاعم", Ui.eg(owed), Ui.MUTED, Ui.GREEN, true));
        }
        if (Prefs.counts(this)) {
            card.addView(Ui.line(this, "المبيعات", Ui.eg(all.sales), Ui.MUTED, Ui.INK, false));
            card.addView(Ui.line(this, "التوصيل", Ui.eg(all.fee), Ui.MUTED, Ui.INK, false));
            card.addView(Ui.line(this, "عدد الأوردرات", b.n + z.n + "", Ui.MUTED, Ui.INK, false));
        }
        root.addView(card);
    }

    private void newOrderButton() {
        TextView b = Ui.button(this, "+ أوردر جديد", Ui.GREEN, Ui.ON_ACCENT, 18f);
        b.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(16));
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, FormActivity.class));
            }
        });
        root.addView(b);
    }

    private void toolsRow() {
        LinearLayout row = Ui.row(this);
        row.addView(tool("تقويم", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CalendarActivity.class));
            }
        }), weight());
        row.addView(tool("بحث", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SearchActivity.class));
            }
        }), weight());
        int pending = db.pendingCount();
        row.addView(tool(pending > 0 ? "المراجعة " + pending : "المراجعة", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(MainActivity.this, ReviewActivity.class));
                    }
                }), weight());
        row.addView(tool("إحصائيات", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, StatsActivity.class));
            }
        }), weight());
        row.addView(tool("إعدادات", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        }), weight());
        root.addView(row);
    }

    private static LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
        return p;
    }

    private TextView tool(String text, View.OnClickListener l) {
        TextView t = Ui.pill(this, text, Ui.CARD, Ui.INK, 11f);
        t.setBackground(Ui.box(Ui.CARD, 12, Ui.LINE, 1));
        t.setOnClickListener(l);
        return t;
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
        AlertDialog.Builder b = Ui.dialog(this, "تقفل اليوم؟");
        b.setMessage(t.n == 0
                ? "الشفت مفيهوش أوردرات. هيقفل من غير تقفيلة."
                : "هيحفظ تقفيلة الشفت بأرقامها: " + t.n + " أوردر، والمطلوب للمطعم "
                + Ui.eg(t.net) + ".\nوبعدها الأرقام على الشاشة ترجع صفر، والشفت اللي بعده يبدأ فاضي.");
        b.setPositiveButton("اقفل", new DialogInterface.OnClickListener() {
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
        notice = "اتقفلت وحفظت التقفيلة ✓ — " + t.n + " أوردر، والمطلوب للمطعم " + Ui.eg(t.net)
                + ". الأرقام رجعت صفر.";
        render();
    }

    /** The same rule as the old app: four idle hours close the shift, checked when this screen draws. */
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
