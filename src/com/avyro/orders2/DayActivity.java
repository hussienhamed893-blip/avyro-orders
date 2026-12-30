package com.avyro.orders2;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** One day's record: every order, fast filter chips, and every closing saved that day. */
public class DayActivity extends Activity {

    private static final int F_ALL = 0;
    private static final int F_CASH = 1;
    private static final int F_VISA = 2;
    private static final int F_DISC = 3;
    private static final int F_SHOP_BASE = 100;

    private Db db;
    private LinearLayout root;
    private FrameLayout shell;
    private String day;
    private int filter = F_ALL;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);
        day = getIntent().getStringExtra("day");
        if (day == null) {
            day = Shift.today();
        }
        shell = new FrameLayout(this);
        shell.setBackgroundColor(Ui.BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        root = Ui.column(this);
        root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(26));
        scroll.addView(root);
        shell.addView(scroll);
        setContentView(shell);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.styleActivity(this);
        shell.setBackgroundColor(Ui.BG);
        draw();
    }

    private void draw() {
        root.removeAllViews();
        root.addView(Ui.tv(this, Shift.label(day), 21f, Ui.INK, true));
        root.addView(Ui.gap(this, 12));

        List<Db.Order> allOrders = db.ordersOfDay(day);
        List<Db.Order> shown = applyFilter(allOrders);

        Db.Totals totals = new Db.Totals();
        for (Db.Order o : shown) {
            totals.add(o);
        }
        totals.finish();

        LinearLayout sum = Ui.card(this);
        LinearLayout head = Ui.row(this);
        String title = filter == F_ALL ? "إجمالي اليوم" : "إجمالي الفلتر • " + filterLabel(filter);
        head.addView(Ui.tv(this, title, 12f, Ui.MUTED, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.tv(this, totals.n + " أوردر", 12f, Ui.MUTED, true));
        sum.addView(head);
        sum.addView(Ui.tv(this, Ui.eg(totals.net), 22f, Ui.GREEN, true));
        sum.addView(Ui.gap(this, 6));
        LinearLayout r1 = Ui.row(this);
        r1.addView(Ui.tile(this, "كاش", Ui.money(totals.cash), Ui.CASH),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r1.addView(Ui.hgap(this, 6));
        r1.addView(Ui.tile(this, "فيزا", Ui.money(totals.visa), Ui.VISA),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sum.addView(r1);
        sum.addView(Ui.gap(this, 6));
        LinearLayout r2 = Ui.row(this);
        r2.addView(Ui.tile(this, "المبيعات", Ui.money(totals.sales), Ui.INK),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r2.addView(Ui.hgap(this, 6));
        r2.addView(Ui.tile(this, "التوصيل", Ui.money(totals.fee), Ui.GREEN),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sum.addView(r2);
        if (totals.discount > 0) {
            sum.addView(Ui.gap(this, 6));
            sum.addView(Ui.line(this, "بروموكود (يتسوّى مع المطعم)", Ui.eg(totals.discount), Ui.CASH, true));
        }
        root.addView(sum);

        List<Db.Closing> closings = db.closingsOfDay(day);
        if (!closings.isEmpty()) {
            root.addView(Ui.gap(this, 12));
            for (int i = 0; i < closings.size(); i++) {
                Db.Closing k = closings.get(i);
                LinearLayout card = Ui.card(this);
                card.setBackground(Ui.box(Ui.GREEN_SOFT, 18, 0, 0));
                card.addView(Ui.tv(this, k.label.length() > 0 ? k.label
                        : "تقفيلة الساعة " + Shift.time(k.at), 13.5f, Ui.GREEN, true));
                String sub = k.n + " أوردر • المستحق للمطاعم " + Ui.eg(k.net)
                        + (k.discount > 0 ? " • بروموكود " + Ui.eg(k.discount) : "");
                card.addView(Ui.tv(this, sub, 12f, Ui.GREEN, false));
                root.addView(card);
                if (i + 1 < closings.size()) {
                    root.addView(Ui.gap(this, 8));
                }
            }
        }

        if (!allOrders.isEmpty()) {
            root.addView(Ui.gap(this, 12));
            root.addView(filterBar(allOrders));
        }

        root.addView(Ui.gap(this, 12));
        if (allOrders.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.tv(this, "مفيش أوردرات في اليوم ده", 13f, Ui.MUTED, false));
            root.addView(card);
            return;
        }
        if (shown.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.tv(this, "مفيش أوردرات مطابقة للفلتر ده", 13f, Ui.MUTED, false));
            root.addView(card);
            return;
        }
        Ui.groupedOrders(this, root, shown, false, new Ui.OrderRow() {
            @Override
            public void bind(LinearLayout card, final Db.Order o) {
                card.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent i = new Intent(DayActivity.this, FormActivity.class);
                        i.putExtra("orderId", o.id);
                        startActivity(i);
                    }
                });
                card.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        askDelete(o);
                        return true;
                    }
                });
            }
        });
    }

    private View filterBar(List<Db.Order> allOrders) {
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        List<Integer> ids = new ArrayList<>();
        ids.add(F_ALL);
        java.util.LinkedHashSet<Integer> shopIds = new java.util.LinkedHashSet<>();
        for (Db.Shop s : db.activeShops()) {
            shopIds.add(s.id);
        }
        for (Db.Order o : allOrders) {
            shopIds.add(o.shop);
        }
        for (int sid : shopIds) {
            ids.add(F_SHOP_BASE + sid);
        }
        ids.add(F_CASH);
        ids.add(F_VISA);
        ids.add(F_DISC);

        for (int i = 0; i < ids.size(); i++) {
            final int id = ids.get(i);
            boolean on = filter == id;
            int bg = on ? filterColor(id) : Ui.CARD;
            int fg = on ? Ui.ON_ACCENT : Ui.INK;
            TextView chip = Ui.pill(this, filterLabel(id), bg, fg, 12f);
            if (!on) {
                chip.setBackground(Ui.ripple(Ui.CARD, 12, Ui.LINE, 1));
            }
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (filter != id) {
                        filter = id;
                        draw();
                    }
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                lp.setMargins(0, 0, Ui.dp(6), 0);
            }
            row.addView(chip, lp);
        }
        hsv.addView(row);
        return hsv;
    }

    private String filterLabel(int f) {
        if (f >= F_SHOP_BASE) return Db.name(f - F_SHOP_BASE);
        if (f == F_CASH) return "كاش";
        if (f == F_VISA) return "فيزا";
        if (f == F_DISC) return "بخصم";
        return "الكل";
    }

    private int filterColor(int f) {
        if (f >= F_SHOP_BASE) return Ui.shopColor(f - F_SHOP_BASE);
        if (f == F_CASH || f == F_DISC) return Ui.CASH;
        if (f == F_VISA) return Ui.VISA;
        return Ui.GREEN;
    }

    private List<Db.Order> applyFilter(List<Db.Order> src) {
        if (filter == F_ALL) {
            return src;
        }
        List<Db.Order> out = new ArrayList<>();
        for (Db.Order o : src) {
            if (filter >= F_SHOP_BASE && o.shop == (filter - F_SHOP_BASE)) out.add(o);
            else if (filter == F_CASH && !o.visa) out.add(o);
            else if (filter == F_VISA && o.visa) out.add(o);
            else if (filter == F_DISC && o.discount > 0) out.add(o);
        }
        return out;
    }

    /** A wrong order can go: he is the one who knows it is wrong. */
    private void askDelete(final Db.Order o) {
        android.app.AlertDialog.Builder b = Ui.dialog(this, "تمسح الأوردر " + o.invoice + "؟");
        String msg = Db.name(o.shop) + " • " + Ui.eg(o.payable())
                + (o.discount > 0 ? " (بعد خصم " + Ui.money(o.discount) + ")" : "")
                + "\nهيتمسح من التطبيق خالص، وأرقام اليوم هتتعدل.";
        b.setMessage(msg);
        b.setPositiveButton("امسح", new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(android.content.DialogInterface d, int w) {
                db.deleteOrder(o.id);
                draw();
                Ui.snack(shell, DayActivity.this, "اتمسح أوردر " + o.invoice, "تراجع",
                        new Runnable() {
                            @Override
                            public void run() {
                                db.restoreOrder(o);
                                draw();
                            }
                        });
            }
        });
        b.setNegativeButton("لأ", null);
        b.show();
    }
}
