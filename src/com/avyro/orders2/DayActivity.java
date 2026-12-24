package com.avyro.orders2;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.List;

/** One day's record: every order, and every closing that was saved that day. */
public class DayActivity extends Activity {

    private Db db;
    private LinearLayout root;
    private FrameLayout shell;
    private String day;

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
        root = Ui.column(this);
        root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(26));
        scroll.addView(root);
        shell.addView(scroll);
        setContentView(shell);
    }

    @Override
    protected void onResume() {
        super.onResume();
        draw();
    }

    private void draw() {
        root.removeAllViews();
        root.addView(Ui.tv(this, Shift.label(day), 21f, Ui.INK, true));
        root.addView(Ui.gap(this, 14));

        Db.Totals all = db.totalsOfDay(day);
        LinearLayout sum = Ui.card(this);
        LinearLayout head = Ui.row(this);
        head.addView(Ui.tv(this, "إجمالي اليوم", 12f, Ui.MUTED, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.tv(this, all.n + " أوردر", 12f, Ui.MUTED, true));
        sum.addView(head);
        sum.addView(Ui.tv(this, Ui.eg(all.net), 22f, Ui.GREEN, true));
        sum.addView(Ui.line(this, "المبيعات", Ui.eg(all.sales), Ui.INK, false));
        sum.addView(Ui.line(this, "التوصيل", Ui.eg(all.fee), Ui.DANGER, false));
        sum.addView(Ui.line(this, "فيزا", Ui.eg(all.visa), Ui.VISA, false));
        sum.addView(Ui.line(this, "كاش", Ui.eg(all.cash), Ui.CASH, true));
        root.addView(sum);

        List<Db.Closing> closings = db.closingsOfDay(day);
        if (!closings.isEmpty()) {
            root.addView(Ui.gap(this, 12));
            for (int i = 0; i < closings.size(); i++) {
                Db.Closing k = closings.get(i);
                LinearLayout card = Ui.card(this);
                card.setBackground(Ui.box(Ui.GREEN_SOFT, 18, 0, 0));
                card.addView(Ui.tv(this, k.label.length() > 0 ? k.label
                        : "تقفيلة الساعة " + Shift.time(k.at), 14f, Ui.GREEN, true));
                card.addView(Ui.tv(this, k.n + " أوردر • المطلوب للمطعم " + Ui.eg(k.net), 12f, Ui.GREEN, false));
                root.addView(card);
                if (i + 1 < closings.size()) {
                    root.addView(Ui.gap(this, 8));
                }
            }
        }

        root.addView(Ui.gap(this, 12));
        List<Db.Order> orders = db.ordersOfDay(day);
        if (orders.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.tv(this, "مفيش أوردرات في اليوم ده", 13f, Ui.MUTED, false));
            root.addView(card);
            return;
        }
        Ui.groupedOrders(this, root, orders, false, new Ui.OrderRow() {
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

    /** A wrong order can go: he is the one who knows it is wrong. */
    private void askDelete(final Db.Order o) {
        android.app.AlertDialog.Builder b = Ui.dialog(this, "تمسح الأوردر " + o.invoice + "؟");
        b.setMessage(Db.name(o.shop) + " • " + Ui.eg(o.total)
                + "\nهيتمسح من التطبيق خالص، وأرقام اليوم هتتعدل.");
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
