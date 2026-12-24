package com.avyro.orders2;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Today against last week, and this month against the one before it. */
public class StatsActivity extends Activity {

    private Db db;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        root = Ui.column(this);
        root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(26));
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
        root.addView(Ui.tv(this, "الإحصائيات", 22f, Ui.INK, true));
        root.addView(Ui.gap(this, 14));

        compareCard();
        root.addView(Ui.gap(this, 12));

        weekTripCard();
        root.addView(Ui.gap(this, 12));

        int[] now = Shift.now();
        monthCard("الشهر الحالي", now[0], now[1]);
        root.addView(Ui.gap(this, 12));
        int year = now[1] == 1 ? now[0] - 1 : now[0];
        int month = now[1] == 1 ? 12 : now[1] - 1;
        monthCard("الشهر اللي فات", year, month);
    }

    private void weekTripCard() {
        String today = Shift.today();
        String start = Shift.minusDays(today, 6);
        Db.TripStats w = db.tripRangeStats(start, today);
        double fuelCost = Db.r2((w.km / Math.max(1.0, Prefs.fuelKmPerLiter(this))) * Prefs.fuelPrice(this));

        LinearLayout card = Ui.card(this);
        card.addView(Ui.tv(this, "المسافة والسرعة (آخر 7 أيام)", 13f, Ui.MUTED, true));
        card.addView(Ui.gap(this, 8));
        if (w.km < 0.1 && w.maxSpd < 1) {
            card.addView(Ui.tv(this, "مفيش نقاط GPS محفوظة لسه — افتح شاشة «الخريطة» وشغّل التتبع.",
                    12.5f, Ui.MUTED, false));
            root.addView(card);
            return;
        }
        LinearLayout r1 = Ui.row(this);
        r1.addView(Ui.tile(this, "المسافة", Geo.fmtKm(w.km), Ui.GREEN),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r1.addView(Ui.hgap(this, 6));
        r1.addView(Ui.tile(this, "أقصى سرعة", w.maxSpd > 0 ? Geo.fmtSpeed(w.maxSpd) : "—", Ui.DANGER),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(r1);
        card.addView(Ui.gap(this, 6));
        LinearLayout r2 = Ui.row(this);
        r2.addView(Ui.tile(this, "متوسط الحركة", w.avgMovingSpd > 0 ? Geo.fmtSpeed(w.avgMovingSpd) : "—", Ui.INFO),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r2.addView(Ui.hgap(this, 6));
        r2.addView(Ui.tile(this, "بنزين تقريبي", Ui.eg(fuelCost), Ui.CASH),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(r2);
        root.addView(card);
    }

    /** Today against the same weekday a week ago: count and money. */
    private void compareCard() {
        Db.Compare c = db.todayVsLastWeek();
        LinearLayout card = Ui.card(this);
        card.addView(Ui.tv(this, "النهاردة مقابل نفس اليوم الأسبوع اللي فات", 13f, Ui.MUTED, true));
        card.addView(Ui.gap(this, 6));
        card.addView(Ui.line(this, "النهاردة",
                c.nNow + " أوردر • " + Ui.eg(c.now), Ui.INK, true));
        card.addView(Ui.line(this, Shift.label(c.thenDay),
                c.nThen + " أوردر • " + Ui.eg(c.then), Ui.MUTED, false));
        int dn = c.nNow - c.nThen;
        double dm = Db.r2(c.now - c.then);
        String nSign = dn > 0 ? "+" : (dn < 0 ? "−" : "");
        String mSign = dm > 0 ? "+" : (dm < 0 ? "−" : "");
        card.addView(Ui.line(this, "فرق الأوردرات",
                nSign + Math.abs(dn) + " أوردر",
                dn >= 0 ? Ui.GREEN : Ui.DANGER, true));
        card.addView(Ui.line(this, "فرق الصافي",
                mSign + Ui.eg(Math.abs(dm)),
                dm >= 0 ? Ui.GREEN : Ui.DANGER, true));
        root.addView(card);
    }

    private void monthCard(String title, int year, int month) {
        String prefix = Shift.dayKey(year, month, 1).substring(0, 7);
        int dim = Shift.daysInMonth(year, month);
        Db.Month m = db.monthStats(prefix);
        Db.TripStats mt = db.tripRangeStats(prefix + "-01", Shift.dayKey(year, month, dim));
        Db.TripStats bestKm = db.bestKmDay(prefix);

        LinearLayout card = Ui.card(this);
        card.addView(Ui.tv(this, title + " — " + Shift.monthTitle(year, month), 13f, Ui.MUTED, true));
        card.addView(Ui.gap(this, 6));
        if (m.n == 0 && mt.km < 0.1) {
            card.addView(Ui.tv(this, "مفيش أوردرات في الشهر ده", 14f, Ui.MUTED, false));
            root.addView(card);
            return;
        }
        card.addView(Ui.tv(this, m.n + " أوردر", 24f, Ui.INK, true));
        card.addView(Ui.tv(this, Ui.eg(m.net) + " صافي للمطعم", 13f, Ui.GREEN, true));
        card.addView(Ui.divider(this));
        card.addView(Ui.line(this, "المبيعات", Ui.eg(m.sales), Ui.INK, false));
        card.addView(Ui.line(this, "التوصيل", Ui.eg(m.fee), Ui.DANGER, false));
        card.addView(Ui.line(this, "المطلوب للمطعم", Ui.eg(m.net), Ui.GREEN, true));
        if (mt.km >= 0.1) {
            double fuelCost = Db.r2((mt.km / Math.max(1.0, Prefs.fuelKmPerLiter(this))) * Prefs.fuelPrice(this));
            card.addView(Ui.line(this, "إجمالي الكيلومترات", Geo.fmtKm(mt.km), Ui.INFO, true));
            card.addView(Ui.line(this, "بنزين الشهر التقريبي", Ui.eg(fuelCost), Ui.CASH, false));
            if (mt.km >= 0.5 && m.fee > 0) {
                card.addView(Ui.line(this, "متوسط الدخل / كم", Ui.eg(m.fee / mt.km), Ui.GREEN, false));
            }
            if (bestKm != null) {
                card.addView(Ui.line(this, "أكتر يوم مشيت فيه",
                        Shift.label(bestKm.day) + " • " + Geo.fmtKm(bestKm.km), Ui.MUTED, false));
            }
        }
        if (m.bestDay.length() > 0) {
            LinearLayout best = Ui.row(this);
            best.setBackground(Ui.box(Ui.GREEN_SOFT, 14, 0, 0));
            best.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
            LinearLayout col = Ui.column(this);
            col.addView(Ui.tv(this, "أفضل يوم", 11f, Ui.GREEN, true));
            col.addView(Ui.tv(this, Shift.label(m.bestDay), 13f, Ui.GREEN, false));
            best.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout num = Ui.column(this);
            num.addView(Ui.tv(this, Ui.eg(m.bestTotal), 15f, Ui.GREEN, true));
            num.addView(Ui.tv(this, m.bestCount + " أوردر", 11f, Ui.GREEN, false));
            best.addView(num);
            card.addView(Ui.gap(this, 6));
            card.addView(best);
        }
        root.addView(card);
    }
}
