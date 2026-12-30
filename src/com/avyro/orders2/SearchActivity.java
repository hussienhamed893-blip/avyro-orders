package com.avyro.orders2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.List;

/** Finds a saved order by its number from any day; tap to edit, long-press to delete with Undo. */
public class SearchActivity extends Activity {

    private Db db;
    private LinearLayout results;
    private FrameLayout snackHost;
    private EditText box;
    private String lastTheme = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        lastTheme = Ui.currentTheme();
        db = Db.get(this);

        LinearLayout shell = Ui.column(this);
        shell.setBackgroundColor(Ui.BG);

        snackHost = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.column(this);
        root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(20));
        scroll.addView(root);
        snackHost.addView(scroll);

        shell.addView(snackHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        shell.addView(Ui.bottomNav(this, Ui.TAB_SEARCH));
        setContentView(shell);

        root.addView(Ui.tv(this, "بحث برقم الأوردر", 22f, Ui.INK, true));
        root.addView(Ui.gap(this, 12));

        box = Ui.input(this, "رقم الأوردر", InputType.TYPE_CLASS_TEXT, 17f);
        box.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        box.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { draw(s.toString()); }
        });
        root.addView(box);

        root.addView(Ui.gap(this, 12));
        results = Ui.column(this);
        root.addView(results);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.styleActivity(this);
        if (!lastTheme.equals(Ui.currentTheme())) {
            recreate();
            return;
        }
        draw(box.getText().toString());
    }

    private void draw(String query) {
        results.removeAllViews();
        if (query.trim().length() == 0) {
            results.addView(Ui.tv(this, "اكتب رقم الأوردر، وهيظهر هنا من أي يوم (اضغط مطوّل للحذف).", 12f, Ui.MUTED, false));
            return;
        }
        List<Db.Order> found = db.search(query);
        if (found.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.tv(this, "مفيش أوردر بالرقم ده", 13f, Ui.MUTED, false));
            results.addView(card);
            return;
        }
        for (final Db.Order o : found) {
            LinearLayout card = Ui.orderCard(this, o, true);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(SearchActivity.this, FormActivity.class);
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
            results.addView(card);
            results.addView(Ui.gap(this, 8));
        }
    }

    private void askDelete(final Db.Order o) {
        AlertDialog.Builder b = Ui.dialog(this, "تمسح الأوردر " + o.invoice + "؟");
        b.setMessage(Db.name(o.shop) + " • " + Ui.eg(o.payable()));
        b.setPositiveButton("امسح", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                db.deleteOrder(o.id);
                draw(box.getText().toString());
                Ui.snack(snackHost, SearchActivity.this, "اتمسح أوردر " + o.invoice, "تراجع",
                        new Runnable() {
                            @Override
                            public void run() {
                                db.restoreOrder(o);
                                draw(box.getText().toString());
                            }
                        });
            }
        });
        b.setNegativeButton("لأ", null);
        b.show();
    }
}
