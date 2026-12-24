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

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);
        int[] ym = Shift.now();
        year = ym[0];
        month = ym[1];
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        root = Ui.column(this);
        root.setPadding(Ui.dp(12), Ui.dp(14), Ui.dp(12), Ui.dp(26));
        scroll.addView(root);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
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
        Map<String, Double> kms = db.kmMapForMonth(Shift.dayKey(year, month, 1).substring(0, 7));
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
            Double km = kms.get(key);
            row.addView(cellFor(d, v, km == null ? 0 : km), cell());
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
        legend.addView(Ui.tv(this, "الرقم الأخضر = عدد أوردرات اليوم", 12f, Ui.MUTED, false));
        legend.addView(Ui.tv(this, "الرقم الأزرق = الكيلومترات اليومية", 12f, Ui.MUTED, false));
        legend.addView(Ui.tv(this, "الإطار الأخضر = يوم فيه تقفيلة محفوظة", 12f, Ui.MUTED, false));
        root.addView(legend);
    }

    private LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(56), 1f);
        p.setMargins(Ui.dp(2), Ui.dp(2), Ui.dp(2), Ui.dp(2));
        return p;
    }

    private View cellFor(int day, int[] v, double km) {
        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER);
        int count = v == null ? 0 : v[0];
        int closings = v == null ? 0 : v[1];
        boolean hasData = count > 0 || closings > 0 || km >= 0.1;
        box.setBackground(Ui.box(hasData ? Ui.CARD : 0x00000000, 12,
                closings > 0 ? Ui.GREEN : (hasData ? Ui.LINE : 0x00000000), closings > 0 ? 2 : 1));
        box.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
        TextView num = Ui.tv(this, String.valueOf(day), 13.5f, hasData ? Ui.INK : Ui.MUTED, hasData);
        num.setGravity(Gravity.CENTER);
        box.addView(num);
        if (count > 0) {
            TextView c = Ui.tv(this, String.valueOf(count), 10f, Ui.GREEN, true);
            c.setGravity(Gravity.CENTER);
            box.addView(c);
        }
        if (km >= 0.1) {
            TextView k = Ui.tv(this, Math.round(km) + "كم", 9.5f, Ui.INFO, true);
            k.setGravity(Gravity.CENTER);
            box.addView(k);
        }
        box.setLayoutParams(cell());
        if (hasData) {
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
