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
    private LinearLayout soundCard;

    /** Two restaurants, two tones, and he can change either one. */
    private void fillSound() {
        soundCard.removeAllViews();
        soundCard.addView(Ui.tv(this, "صوت تسجيل الأوردر", 12f, Ui.MUTED, true));
        soundCard.addView(Ui.tv(this, "رنة التطبيق صوت صغير قصير على قناة الإشعارات، "
                + "ونغمات النظام بتستخدم نغمة إشعارات التليفون.", 11f, Ui.MUTED, false));
        for (int shop = Db.SHOP_B; shop <= Db.SHOP_Z; shop++) {
            soundCard.addView(soundRow(shop));
        }
    }

    private LinearLayout soundRow(final int shop) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(8), 0, 0);
        row.addView(Ui.tv(this, Db.name(shop), 14f, Ui.shopColor(shop), true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String[] labels = {"رنة التطبيق", "نغمات النظام"};
        String[] values = {"app", "system"};
        for (int i = 0; i < labels.length; i++) {
            final String which = values[i];
            boolean on = Prefs.tone(this, shop).equals(which);
            TextView chip = Ui.pill(this, labels[i], on ? Ui.shopColor(shop) : Ui.CARD,
                    on ? Ui.ON_ACCENT : Ui.INK, 11f);
            if (!on) {
                chip.setBackground(Ui.box(Ui.CARD, 12, Ui.LINE, 1));
            }
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prefs.setTone(SettingsActivity.this, shop, which);
                    Ui.playSound(SettingsActivity.this, shop);
                    fillSound();
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, Ui.dp(6), 0);
            row.addView(chip, p);
        }
        return row;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.column(this);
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
        LinearLayout targetCard = Ui.card(this);
        targetCard.addView(Ui.tv(this, "تحدي الشفت (عدد الأوردرات)", 12f, Ui.MUTED, true));
        target = new EditText(this);
        target.setText(String.valueOf(Prefs.target(this)));
        target.setInputType(InputType.TYPE_CLASS_NUMBER);
        target.setTextSize(17f);
        target.setTextColor(Ui.INK);
        target.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        target.setTextDirection(View.TEXT_DIRECTION_RTL);
        target.setBackground(Ui.box(Ui.FIELD, 12, Ui.LINE, 1));
        target.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        targetCard.addView(target);
        root.addView(targetCard);

        root.addView(Ui.gap(this, 12));
        soundCard = Ui.card(this);
        fillSound();
        root.addView(soundCard);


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
                Prefs.setZones(SettingsActivity.this, z);
                Prefs.setTarget(SettingsActivity.this, t);
                Ui.toast(SettingsActivity.this, "اتحفظ ✓");
                finish();
            }
        });
        root.addView(save);

        root.addView(Ui.gap(this, 12));
        LinearLayout note = Ui.card(this);
        note.addView(Ui.tv(this, "كل أوردراتك وتقفيلاتك محفوظة على الموبايل بس — "
                + "التطبيق شغال بدون إنترنت ومفيش أي بيانات بتتبعت بره جهازك.", 12f, Ui.MUTED, false));
        root.addView(note);
    }
}
