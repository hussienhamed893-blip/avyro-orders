package com.avyro.orders2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Restaurants, theme, delivery prices per zone, and daily target. Nothing leaves the phone. */
public class SettingsActivity extends Activity {

    private Db db;
    private final EditText[] fees = new EditText[Prefs.ZONES.length];
    private EditText target;
    private LinearLayout shopsContainer;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);

        LinearLayout shell = Ui.column(this);
        shell.setBackgroundColor(Ui.BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.column(this);
        root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(22));
        scroll.addView(root);
        shell.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        shell.addView(Ui.bottomNav(this, Ui.TAB_SETTINGS));
        setContentView(shell);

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
        shopsContainer = Ui.card(this);
        drawShopsCard();
        root.addView(shopsContainer);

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
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.dp(6);
        targetCard.addView(target, tp);
        root.addView(targetCard);

        root.addView(Ui.gap(this, 12));
        LinearLayout zoneCard = Ui.card(this);
        zoneCard.addView(Ui.tv(this, "سعر التوصيل لكل منطقة", 12f, Ui.MUTED, true));
        double[] current = Prefs.zones(this);
        for (int i = 0; i < fees.length; i++) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(6), 0, 0);
            row.addView(Ui.tv(this, "منطقة " + (i + 1), 13f, Ui.INK, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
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

        root.addView(Ui.gap(this, 16));
        TextView save = Ui.button(this, "حفظ الأسعار والتحدي", Ui.GREEN, Ui.ON_ACCENT, 15.5f);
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
            }
        });
        root.addView(save);

        root.addView(Ui.gap(this, 12));
        LinearLayout note = Ui.card(this);
        note.addView(Ui.tv(this, "كل أوردراتك وتقفيلاتك محفوظة على الموبايل بس — "
                + "التطبيق شغال بدون إنترنت ومفيش أي بيانات بتتبعت بره جهازك.", 12f, Ui.MUTED, false));
        root.addView(note);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.styleActivity(this);
        if (shopsContainer != null) {
            drawShopsCard();
        }
    }

    private void drawShopsCard() {
        shopsContainer.removeAllViews();
        List<Db.Shop> all = db.allShops();
        final List<Db.Shop> active = db.activeShops();

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleCol = Ui.column(this);
        titleCol.addView(Ui.tv(this, "المطاعم (" + active.size() + ")", 13.5f, Ui.INK, true));
        titleCol.addView(Ui.tv(this, "ضيف مطعم جديد أو غيّر اسم أو لون أي مطعم", 11.5f, Ui.MUTED, false));
        head.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView addBtn = Ui.pill(this, "+ إضافة", Ui.GREEN_SOFT, Ui.GREEN, 12f);
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showShopDialog(null, active.size() % Ui.SHOP_COLOR_COUNT);
            }
        });
        head.addView(addBtn);
        shopsContainer.addView(head);
        shopsContainer.addView(Ui.gap(this, 10));

        for (int i = 0; i < active.size(); i++) {
            final Db.Shop s = active.get(i);
            shopsContainer.addView(shopRow(s, active.size() > 1));
            if (i + 1 < active.size()) {
                shopsContainer.addView(Ui.gap(this, 7));
            }
        }

        boolean hasArchived = false;
        for (Db.Shop s : all) {
            if (!s.active) {
                hasArchived = true;
                break;
            }
        }
        if (hasArchived) {
            shopsContainer.addView(Ui.gap(this, 12));
            shopsContainer.addView(Ui.divider(this));
            shopsContainer.addView(Ui.gap(this, 8));
            shopsContainer.addView(Ui.tv(this, "مطاعم مؤرشفة (محتفظة بأوردراتها القديمة)", 11.5f, Ui.MUTED, true));
            shopsContainer.addView(Ui.gap(this, 6));
            for (final Db.Shop s : all) {
                if (s.active) {
                    continue;
                }
                LinearLayout row = Ui.row(this);
                row.setBackground(Ui.box(Ui.PANEL, 12, 0, 0));
                row.setPadding(Ui.dp(10), Ui.dp(8), Ui.dp(10), Ui.dp(8));
                row.setGravity(Gravity.CENTER_VERTICAL);
                View dot = new View(this);
                dot.setBackground(Ui.box(Ui.shopPaletteColor(s.colorIdx), 99, 0, 0));
                LinearLayout.LayoutParams dpDot = new LinearLayout.LayoutParams(Ui.dp(10), Ui.dp(10));
                dpDot.setMargins(0, 0, Ui.dp(8), 0);
                row.addView(dot, dpDot);
                row.addView(Ui.tv(this, s.name, 13f, Ui.MUTED, false),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView restore = Ui.pill(this, "استرجاع", Ui.CARD, Ui.GREEN, 11.5f);
                restore.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        db.setShopActive(s.id, true);
                        drawShopsCard();
                        Ui.toast(SettingsActivity.this, "رجّعت «" + s.name + "» ✓");
                    }
                });
                row.addView(restore);
                shopsContainer.addView(row);
                shopsContainer.addView(Ui.gap(this, 6));
            }
        }
    }

    private View shopRow(final Db.Shop s, final boolean canRemove) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.box(Ui.PANEL, 14, Ui.LINE, 1));
        row.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(10), Ui.dp(10));
        row.setGravity(Gravity.CENTER_VERTICAL);

        View dot = new View(this);
        dot.setBackground(Ui.box(Ui.shopPaletteColor(s.colorIdx), 99, 0, 0));
        LinearLayout.LayoutParams dpDot = new LinearLayout.LayoutParams(Ui.dp(12), Ui.dp(12));
        dpDot.setMargins(0, 0, Ui.dp(10), 0);
        row.addView(dot, dpDot);

        int orderCount = db.countOrdersOfShop(s.id);
        LinearLayout col = Ui.column(this);
        col.addView(Ui.tv(this, s.name, 14f, Ui.INK, true));
        col.addView(Ui.tv(this, orderCount == 0 ? "بدون أوردرات بعد" : orderCount + " أوردر مسجّل",
                11f, Ui.MUTED, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout editBtn = new FrameLayout(this);
        editBtn.setBackground(Ui.ripple(Ui.CARD, 10, Ui.LINE, 1));
        editBtn.setClickable(true);
        editBtn.setContentDescription("تعديل");
        View eIc = Ui.icon(this, "edit", Ui.INK, 15);
        FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(Ui.dp(15), Ui.dp(15));
        ep.gravity = Gravity.CENTER;
        editBtn.addView(eIc, ep);
        editBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showShopDialog(s, s.colorIdx);
            }
        });
        row.addView(editBtn, new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(34)));

        if (canRemove) {
            row.addView(Ui.hgap(this, 6));
            FrameLayout delBtn = new FrameLayout(this);
            delBtn.setBackground(Ui.ripple(Ui.DANGER_SOFT, 10, 0, 0));
            delBtn.setClickable(true);
            delBtn.setContentDescription("إخفاء أو حذف");
            View dIc = Ui.icon(this, "close", Ui.DANGER, 15);
            FrameLayout.LayoutParams dpp = new FrameLayout.LayoutParams(Ui.dp(15), Ui.dp(15));
            dpp.gravity = Gravity.CENTER;
            delBtn.addView(dIc, dpp);
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askRemoveShop(s);
                }
            });
            row.addView(delBtn, new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(34)));
        }

        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showShopDialog(s, s.colorIdx);
            }
        });
        return row;
    }

    private void showShopDialog(final Db.Shop editing, int defaultColor) {
        final int[] chosenColor = {defaultColor};
        LinearLayout wrap = Ui.column(this);
        wrap.setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(18), Ui.dp(6));

        wrap.addView(Ui.tv(this, "اسم المطعم", 12f, Ui.MUTED, true));
        final EditText nameEt = new EditText(this);
        nameEt.setHint("مثال: كشري التحرير");
        nameEt.setHintTextColor(Ui.MUTED);
        nameEt.setTextColor(Ui.INK);
        nameEt.setTypeface(Ui.font(false));
        nameEt.setTextSize(15.5f);
        nameEt.setSingleLine(true);
        nameEt.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        nameEt.setTextDirection(View.TEXT_DIRECTION_RTL);
        nameEt.setBackground(Ui.box(Ui.FIELD, 12, Ui.LINE, 1));
        nameEt.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        if (editing != null) {
            nameEt.setText(editing.name);
            nameEt.setSelection(editing.name.length());
        }
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.topMargin = Ui.dp(6);
        wrap.addView(nameEt, np);

        wrap.addView(Ui.gap(this, 14));
        wrap.addView(Ui.tv(this, "لون المطعم", 12f, Ui.MUTED, true));
        wrap.addView(Ui.gap(this, 8));

        final LinearLayout swatchesRow1 = Ui.row(this);
        final LinearLayout swatchesRow2 = Ui.row(this);
        swatchesRow1.setGravity(Gravity.CENTER);
        swatchesRow2.setGravity(Gravity.CENTER);
        final Runnable[] paintSwatches = new Runnable[1];
        paintSwatches[0] = new Runnable() {
            @Override
            public void run() {
                swatchesRow1.removeAllViews();
                swatchesRow2.removeAllViews();
                for (int i = 0; i < Ui.SHOP_COLOR_COUNT; i++) {
                    final int idx = i;
                    boolean on = chosenColor[0] == idx;
                    FrameLayout cell = new FrameLayout(SettingsActivity.this);
                    cell.setBackground(Ui.box(Ui.shopPaletteColor(idx), 99,
                            on ? Ui.INK : 0x00000000, on ? 3 : 0));
                    if (on) {
                        TextView check = Ui.tv(SettingsActivity.this, "✓", 14f, Ui.ON_ACCENT, true);
                        check.setGravity(Gravity.CENTER);
                        cell.addView(check, new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    }
                    cell.setClickable(true);
                    cell.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            chosenColor[0] = idx;
                            paintSwatches[0].run();
                        }
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(36));
                    lp.setMargins(Ui.dp(6), Ui.dp(4), Ui.dp(6), Ui.dp(4));
                    if (i < 4) {
                        swatchesRow1.addView(cell, lp);
                    } else {
                        swatchesRow2.addView(cell, lp);
                    }
                }
            }
        };
        paintSwatches[0].run();
        wrap.addView(swatchesRow1);
        wrap.addView(swatchesRow2);

        AlertDialog.Builder b = Ui.dialog(this, editing == null ? "إضافة مطعم جديد" : "تعديل «" + editing.name + "»");
        b.setView(wrap);
        b.setPositiveButton(editing == null ? "إضافة" : "حفظ", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                String n = nameEt.getText().toString().trim();
                if (n.length() == 0) {
                    Ui.toast(SettingsActivity.this, "اكتب اسم المطعم");
                    return;
                }
                if (editing == null) {
                    int id = db.addShop(n, chosenColor[0]);
                    Ui.toast(SettingsActivity.this, "اتضاف «" + n + "» ✓");
                    Prefs.setShop(SettingsActivity.this, id);
                } else {
                    db.updateShop(editing.id, n, chosenColor[0]);
                    Ui.toast(SettingsActivity.this, "اتحدّث «" + n + "» ✓");
                }
                drawShopsCard();
            }
        });
        b.setNegativeButton("إلغاء", null);
        b.show();
    }

    private void askRemoveShop(final Db.Shop s) {
        final int count = db.countOrdersOfShop(s.id);
        if (db.activeShops().size() <= 1) {
            Ui.toast(this, "لازم يفضل مطعم واحد على الأقل");
            return;
        }
        AlertDialog.Builder b = Ui.dialog(this,
                count > 0 ? "أرشفة «" + s.name + "»؟" : "حذف «" + s.name + "»؟");
        b.setMessage(count > 0
                ? "المطعم ده عليه " + count + " أوردر قديم، فهيتأرشف ويختفي من الشاشة الجديدة — لكن كل أوردراته القديمة هتفضل محفوظة باسمه وتقدر ترجّعه في أي وقت."
                : "المطعم ده مفيش عليه أوردرات، هيتمسح من القائمة.");
        b.setPositiveButton(count > 0 ? "أرشفة" : "حذف", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                if (count > 0) {
                    db.setShopActive(s.id, false);
                    Ui.toast(SettingsActivity.this, "اتأرشف «" + s.name + "» ✓");
                } else {
                    db.deleteShopPermanent(s.id);
                    Ui.toast(SettingsActivity.this, "اتمسح «" + s.name + "» ✓");
                }
                drawShopsCard();
            }
        });
        b.setNegativeButton("إلغاء", null);
        b.show();
    }
}
