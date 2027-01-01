package com.avyro.orders2;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;

/** One day's record: every order, shared dynamic filter chips, and every closing saved that day. */
public class DayActivity extends Activity {

    private Db db;
    private LinearLayout root;
    private FrameLayout shell;
    private String day;
    private int filter = Ui.F_ALL;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);
        day = getIntent() == null ? null : getIntent().getStringExtra("day");
        if (!Shift.isValidDay(day)) {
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
        List<Db.Order> shown = new ArrayList<>();
        for (Db.Order o : allOrders) {
            if (Ui.matchesFilter(o, filter)) {
                shown.add(o);
            }
        }

        Db.Totals totals = new Db.Totals();
        for (Db.Order o : shown) {
            totals.add(o);
        }
        totals.finish();

        LinearLayout sum = Ui.card(this);
        LinearLayout head = Ui.row(this);
        String title = filter == Ui.F_ALL ? "إجمالي اليوم" : "إجمالي الفلتر • " + Ui.filterLabel(filter);
        head.addView(Ui.tv(this, title, 12f, Ui.MUTED, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.tv(this, totals.n + " أوردر", 12f, Ui.MUTED, true));
        sum.addView(head);
        sum.addView(Ui.tv(this, Ui.eg(totals.net), 22f, Ui.GREEN, true));
        sum.addView(Ui.gap(this, 6));
        Ui.addMetricGrid(this, sum, totals);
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
            root.addView(Ui.buildFilterChips(this, db, allOrders, filter, new Ui.FilterListener() {
                @Override
                public void onSelect(int filterId) {
                    if (filter != filterId) {
                        filter = filterId;
                        draw();
                    }
                }
            }));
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
