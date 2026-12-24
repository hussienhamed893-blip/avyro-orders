package com.avyro.orders2;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Delivery prices per zone and the daily target. Nothing leaves the phone. */
public class SettingsActivity extends Activity {

    private final EditText[] fees = new EditText[Prefs.ZONES.length];
    private EditText target;
    private EditText fuelKml;
    private EditText fuelPrice;
    private EditText oilInterval;
    private int pruneDays;
    private boolean autoTrack;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        pruneDays = Prefs.pruneDays(this);
        autoTrack = Prefs.autoTrack(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        final LinearLayout root = Ui.column(this);
        root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(26));
        scroll.addView(root);
        setContentView(scroll);

        root.addView(Ui.tv(this, "الإعدادات", 22f, Ui.INK, true));
        root.addView(Ui.gap(this, 14));

        LinearLayout themeCard = Ui.card(this);
        themeCard.addView(Ui.tv(this, "المظهر", 12f, Ui.MUTED, true));
        themeCard.addView(Ui.gap(this, 8));
        LinearLayout themeRow = Ui.row(this);
        String[] themeLabels = {"ليل هادي", "نهاري (تحت الشمس)"};
        String[] themeValues = {"dark", "light"};
        for (int i = 0; i < themeLabels.length; i++) {
            final String mode = themeValues[i];
            boolean on = Prefs.theme(this).equals(mode);
            TextView chip = Ui.pill(this, themeLabels[i], on ? Ui.GREEN : Ui.PANEL,
                    on ? Ui.ON_ACCENT : Ui.INK, 12.5f);
            chip.setPadding(Ui.dp(10), Ui.dp(10), Ui.dp(10), Ui.dp(10));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!Prefs.theme(SettingsActivity.this).equals(mode)) {
                        Prefs.setTheme(SettingsActivity.this, mode);
                        Ui.applyTheme(SettingsActivity.this);
                        recreate();
                    }
                }
            });
            themeRow.addView(chip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (i == 0) {
                themeRow.addView(Ui.hgap(this, 8));
            }
        }
        themeCard.addView(themeRow);
        root.addView(themeCard);

        root.addView(Ui.gap(this, 12));
        LinearLayout trackCard = Ui.card(this);
        trackCard.addView(Ui.tv(this, "تتبع المسار والبنزين والزيت", 12f, Ui.MUTED, true));
        trackCard.addView(Ui.gap(this, 8));

        LinearLayout autoRow = Ui.row(this);
        autoRow.setGravity(Gravity.CENTER_VERTICAL);
        autoRow.addView(Ui.tv(this, "تتبع تلقائي مع فتح وقفل الشفت", 13f, Ui.INK, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView autoChip = Ui.pill(this, autoTrack ? "شغال ✓" : "متوقف",
                autoTrack ? Ui.GREEN : Ui.PANEL, autoTrack ? Ui.ON_ACCENT : Ui.MUTED, 12f);
        autoChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                autoTrack = !autoTrack;
                autoChip.setText(autoTrack ? "شغال ✓" : "متوقف");
                autoChip.setBackground(Ui.ripple(autoTrack ? Ui.GREEN : Ui.PANEL, 12, 0, 0));
                autoChip.setTextColor(autoTrack ? Ui.ON_ACCENT : Ui.MUTED);
            }
        });
        autoRow.addView(autoChip);
        trackCard.addView(autoRow);
        trackCard.addView(Ui.gap(this, 10));

        fuelKml = numRow(trackCard, "استهلاك الموتوسيكل (كم / لتر)", Db.num(Prefs.fuelKmPerLiter(this)));
        fuelPrice = numRow(trackCard, "سعر لتر البنزين (ج.م)", Db.num(Prefs.fuelPrice(this)));
        oilInterval = numRow(trackCard, "غيار الزيت كل (كم)", Db.num(Prefs.oilIntervalKm(this)));

        trackCard.addView(Ui.gap(this, 10));
        trackCard.addView(Ui.tv(this, "الاحتفاظ بتفاصيل نقاط الـ GPS لمدة", 12f, Ui.MUTED, false));
        trackCard.addView(Ui.gap(this, 6));
        final LinearLayout pruneRow = Ui.row(this);
        final int[] pruneChoices = {30, 60, 90};
        final TextView[] pruneChips = new TextView[pruneChoices.length];
        for (int i = 0; i < pruneChoices.length; i++) {
            final int d = pruneChoices[i];
            boolean on = pruneDays == d;
            final TextView ch = Ui.pill(this, d + " يوم", on ? Ui.INFO : Ui.PANEL,
                    on ? Ui.ON_ACCENT : Ui.INK, 12f);
            pruneChips[i] = ch;
            ch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pruneDays = d;
                    for (int j = 0; j < pruneChoices.length; j++) {
                        boolean sel = pruneChoices[j] == pruneDays;
                        pruneChips[j].setBackground(Ui.ripple(sel ? Ui.INFO : Ui.PANEL, 12, 0, 0));
                        pruneChips[j].setTextColor(sel ? Ui.ON_ACCENT : Ui.INK);
                    }
                }
            });
            pruneRow.addView(ch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (i + 1 < pruneChoices.length) {
                pruneRow.addView(Ui.hgap(this, 6));
            }
        }
        trackCard.addView(pruneRow);
        trackCard.addView(Ui.gap(this, 4));
        trackCard.addView(Ui.tv(this, "إجمالي الكيلومترات اليومي بيفضل محفوظ للأبد حتى بعد مسح النقاط القديمة.",
                11f, Ui.MUTED, false));
        root.addView(trackCard);

        root.addView(Ui.gap(this, 12));
        LinearLayout targetCard = Ui.card(this);
        targetCard.addView(Ui.tv(this, "تحدي الشفت (عدد الأوردرات)", 12f, Ui.MUTED, true));
        target = new EditText(this);
        target.setText(String.valueOf(Prefs.target(this)));
        target.setInputType(InputType.TYPE_CLASS_NUMBER);
        target.setTypeface(Ui.font(false));
        target.setFontFeatureSettings("tnum");
        target.setTextSize(16.5f);
        target.setTextColor(Ui.INK);
        target.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        target.setTextDirection(View.TEXT_DIRECTION_RTL);
        target.setBackground(Ui.box(Ui.FIELD, 12, Ui.LINE, 1));
        target.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        targetCard.addView(target);
        root.addView(targetCard);

        root.addView(Ui.gap(this, 12));
        LinearLayout zoneCard = Ui.card(this);
        zoneCard.addView(Ui.tv(this, "سعر التوصيل لكل منطقة", 12f, Ui.MUTED, true));
        double[] current = Prefs.zones(this);
        for (int i = 0; i < fees.length; i++) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(6), 0, 0);
            row.addView(Ui.tv(this, "منطقة " + (i + 1), 13f, Ui.INK, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            EditText e = new EditText(this);
            e.setText(Ui.money(current[i]));
            e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            e.setTypeface(Ui.font(false));
            e.setFontFeatureSettings("tnum");
            e.setTextSize(15f);
            e.setTextColor(Ui.INK);
            e.setGravity(Gravity.CENTER);
            e.setBackground(Ui.box(Ui.FIELD, 10, Ui.LINE, 1));
            e.setPadding(Ui.dp(8), Ui.dp(6), Ui.dp(8), Ui.dp(6));
            e.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(96), ViewGroup.LayoutParams.WRAP_CONTENT));
            fees[i] = e;
            row.addView(e);
            zoneCard.addView(row);
        }
        root.addView(zoneCard);

        root.addView(Ui.gap(this, 18));
        TextView save = Ui.button(this, "حفظ الإعدادات", Ui.GREEN, Ui.ON_ACCENT, 16f);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                double[] z = new double[fees.length];
                for (int i = 0; i < fees.length; i++) {
                    String raw = fees[i].getText().toString().replace(",", "").trim();
                    if (raw.startsWith("-") || raw.startsWith("−")) {
                        Ui.toast(SettingsActivity.this, "سعر منطقة " + (i + 1) + " مش ينفع يكون سالب");
                        return;
                    }
                    String cleaned = Ui.cleanNumber(raw);
                    if (cleaned.length() == 0) {
                        Ui.toast(SettingsActivity.this, "اكتب سعر منطقة " + (i + 1));
                        return;
                    }
                    try {
                        z[i] = Double.parseDouble(cleaned);
                    } catch (Exception e) {
                        Ui.toast(SettingsActivity.this, "سعر منطقة " + (i + 1) + " غير صحيح");
                        return;
                    }
                }
                String rawTarget = Ui.cleanNumber(target.getText().toString().trim());
                int t;
                try {
                    t = Integer.parseInt(rawTarget);
                } catch (Exception e) {
                    Ui.toast(SettingsActivity.this, "اكتب رقم صحيح لتحدي الشفت");
                    return;
                }
                if (t < 1) {
                    Ui.toast(SettingsActivity.this, "تحدي الشفت لازم يكون 1 أو أكتر");
                    return;
                }
                double kml = parsePos(fuelKml, 35.0);
                double fPrice = parseNonNeg(fuelPrice, 15.25);
                double oil = Math.max(50.0, parsePos(oilInterval, 1000.0));

                Prefs.setAutoTrack(SettingsActivity.this, autoTrack);
                Prefs.setFuelKmPerLiter(SettingsActivity.this, kml);
                Prefs.setFuelPrice(SettingsActivity.this, fPrice);
                Prefs.setOilIntervalKm(SettingsActivity.this, oil);
                Prefs.setPruneDays(SettingsActivity.this, pruneDays);
                Prefs.setZones(SettingsActivity.this, z);
                Prefs.setTarget(SettingsActivity.this, t);
                Ui.toast(SettingsActivity.this, "اتحفظ ✓");
                finish();
            }
        });
        root.addView(save);

        root.addView(Ui.gap(this, 12));
        LinearLayout note = Ui.card(this);
        note.addView(Ui.tv(this, "كل أوردراتك وتقفيلاتك وإحداثياتك محفوظة على الموبايل فقط ومفيش أي بيانات بتتبعت لأي سيرفر. "
                + "الإنترنت يُستخدم فقط عند تحميل بلاطات خريطة OpenStreetMap.", 12f, Ui.MUTED, false));
        root.addView(note);
    }

    private EditText numRow(LinearLayout parent, String label, String value) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(6), 0, 0);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.tv(this, label, 12.5f, Ui.INK, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        EditText e = new EditText(this);
        e.setText(value);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setTypeface(Ui.font(false));
        e.setFontFeatureSettings("tnum");
        e.setTextSize(14.5f);
        e.setTextColor(Ui.INK);
        e.setGravity(Gravity.CENTER);
        e.setBackground(Ui.box(Ui.FIELD, 10, Ui.LINE, 1));
        e.setPadding(Ui.dp(8), Ui.dp(6), Ui.dp(8), Ui.dp(6));
        e.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(92), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(e);
        parent.addView(row);
        return e;
    }

    private static double parsePos(EditText e, double fallback) {
        try {
            double v = Double.parseDouble(Ui.cleanNumber(e.getText().toString()));
            return v > 0 ? v : fallback;
        } catch (Exception ex) {
            return fallback;
        }
    }

    private static double parseNonNeg(EditText e, double fallback) {
        try {
            double v = Double.parseDouble(Ui.cleanNumber(e.getText().toString()));
            return v >= 0 ? v : fallback;
        } catch (Exception ex) {
            return fallback;
        }
    }
}
