package com.avyro.orders2;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Orders that look like a repeat of one already saved: he decides which is real. */
public class ReviewActivity extends Activity {

    private Db db;
    private LinearLayout root;
    private FrameLayout shell;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);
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
        root.addView(Ui.tv(this, "المراجعة", 22f, Ui.INK, true));
        root.addView(Ui.tv(this, "أوردرات بنفس رقم أوردر متسجل في نفس اليوم", 12f, Ui.MUTED, false));
        root.addView(Ui.gap(this, 14));

        List<Db.Order> list = db.pending();
        if (list.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.tv(this, "مفيش حاجة في المراجعة ✓", 15f, Ui.GREEN, true));
            root.addView(card);
            return;
        }
        Ui.groupedOrders(this, root, list, true, new Ui.OrderRow() {
            @Override
            public void bind(LinearLayout card, final Db.Order o) {
                card.addView(Ui.gap(ReviewActivity.this, 10));
                LinearLayout actions = Ui.row(ReviewActivity.this);
                TextView keep = Ui.button(ReviewActivity.this, "جديد", Ui.GREEN, Ui.ON_ACCENT, 13f);
                keep.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        db.confirmOrder(o.id);
                        draw();
                    }
                });
                TextView drop = Ui.button(ReviewActivity.this, "مكرر", Ui.DANGER_SOFT, Ui.DANGER, 13f);
                drop.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        db.deleteOrder(o.id);
                        draw();
                        Ui.snack(shell, ReviewActivity.this, "اتمسح أوردر " + o.invoice, "تراجع",
                                new Runnable() {
                                    @Override
                                    public void run() {
                                        db.restoreOrder(o);
                                        draw();
                                    }
                                });
                    }
                });
                actions.addView(keep, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                actions.addView(Ui.hgap(ReviewActivity.this, 8));
                actions.addView(drop, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(actions);
            }
        });
    }
}
