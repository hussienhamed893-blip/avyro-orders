package com.avyro.orders2;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Map;

/** A month at a glance: which days had work, and how many orders. */
public class CalendarActivity extends Activity {

    private Db db;
    private LinearLayout root;
    private int year;
    private int month;
    private String lastTheme = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        lastTheme = Ui.currentTheme();
        db = Db.get(this);
        int[] ym = Shift.now();
        year = ym[0];
        month = ym[1];
        LinearLayout shell = Ui.column(this);
        shell.setBackgroundColor(Ui.BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(Ui.BG);
        root = Ui.column(this);
        root.setPadding(Ui.dp(12), Ui.dp(14), Ui.dp(12), Ui.dp(20));
        scroll.addView(root);
        shell.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        shell.addView(Ui.bottomNav(this, Ui.TAB_DAYS));
        setContentView(shell);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.styleActivity(this);
        if (!lastTheme.equals(Ui.currentTheme())) {
            recreate();
            return;
        }
        draw();
    }

    private void draw() {
        root.removeAllViews();
        LinearLayout head = Ui.row(this);
        TextView prev = Ui.pill(this, "›", Ui.CARD, Ui.INK, 16f);
        prev.setBackground(Ui.box(Ui.CARD, 12, Ui.LINE, 1));
        prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                month--;
                if (month < 1) {
                    month = 12;
                    year--;
                }
                draw();
            }
        });
        TextView next = Ui.pill(this, "‹", Ui.CARD, Ui.INK, 16f);
        next.setBackground(Ui.box(Ui.CARD, 12, Ui.LINE, 1));
        next.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                month++;
                if (month > 12) {
                    month = 1;
                    year++;
                }
                draw();
            }
        });
        TextView title = Ui.tv(this, Shift.monthTitle(year, month), 18f, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        head.addView(prev);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(next);
        root.addView(head);

        root.addView(Ui.gap(this, 12));
        String[] names = {"سبت", "أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة"};
        LinearLayout week = Ui.row(this);
        for (String n : names) {
            TextView t = Ui.tv(this, n, 11f, Ui.MUTED, true);
            t.setGravity(Gravity.CENTER);
            week.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(week);
        root.addView(Ui.gap(this, 6));

        Map<String, int[]> data = db.month(Shift.dayKey(year, month, 1).substring(0, 7));
        int days = Shift.daysInMonth(year, month);
        int lead = Shift.weekColumn(year, month, 1);
        LinearLayout row = Ui.row(this);
        int col = 0;
        for (int i = 0; i < lead; i++) {
            row.addView(new View(this), cell());
            col++;
        }
        for (int d = 1; d <= days; d++) {
            final String key = Shift.dayKey(year, month, d);
            int[] v = data.get(key);
            row.addView(cellFor(d, v), cell());
            col++;
            if (col == 7) {
                root.addView(row);
                row = Ui.row(this);
                col = 0;
            }
        }
        if (col > 0) {
            while (col < 7) {
                row.addView(new View(this), cell());
                col++;
            }
            root.addView(row);
        }

        root.addView(Ui.gap(this, 14));
        LinearLayout legend = Ui.card(this);
        legend.addView(Ui.tv(this, "الرقم جوه الخانة = عدد أوردرات اليوم", 12f, Ui.MUTED, false));
        legend.addView(Ui.tv(this, "الإطار الأخضر = يوم فيه تقفيلة محفوظة", 12f, Ui.MUTED, false));
        root.addView(legend);
    }

    private LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(46), 1f);
        p.setMargins(Ui.dp(2), Ui.dp(2), Ui.dp(2), Ui.dp(2));
        return p;
    }

    private View cellFor(int day, int[] v) {
        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER);
        int count = v == null ? 0 : v[0];
        int closings = v == null ? 0 : v[1];
        box.setBackground(Ui.box(count > 0 ? Ui.CARD : 0x00000000, 12, closings > 0 ? Ui.GREEN : (count > 0 ? Ui.LINE : 0x00000000), closings > 0 ? 2 : 1));
        box.setPadding(0, Ui.dp(6), 0, Ui.dp(6));
        TextView num = Ui.tv(this, String.valueOf(day), 14f, count > 0 ? Ui.INK : Ui.MUTED, count > 0);
        num.setGravity(Gravity.CENTER);
        box.addView(num);
        if (count > 0) {
            TextView c = Ui.tv(this, String.valueOf(count), 10f, Ui.GREEN, true);
            c.setGravity(Gravity.CENTER);
            box.addView(c);
        }
        box.setLayoutParams(cell());
        if (count > 0 || closings > 0) {
            final String key = Shift.dayKey(year, month, day);
            box.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    Intent i = new Intent(CalendarActivity.this, DayActivity.class);
                    i.putExtra("day", key);
                    startActivity(i);
                }
            });
        }
        return box;
    }
}
