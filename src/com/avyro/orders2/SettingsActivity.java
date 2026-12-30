package com.avyro.orders2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Restaurants, per-restaurant named delivery zones, theme, and daily target. Nothing leaves the phone. */
public class SettingsActivity extends Activity {

    private static final class ZoneDraft {
        String label = "";
        String fee = "";

        ZoneDraft(String label, String fee) {
            this.label = label == null ? "" : label;
            this.fee = fee == null ? "" : fee;
        }
    }

    private Db db;
    private EditText target;
    private LinearLayout shopsContainer;
    private LinearLayout zonesCard;
    private int selectedZoneShop = -1;
    private final List<ZoneDraft> drafts = new ArrayList<>();
    private boolean zonesDirty;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);

        int defShop = Prefs.shop(this);
        if (!db.isShopActive(defShop)) {
            defShop = db.firstActiveShopId();
        }
        selectedZoneShop = defShop;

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
        themeCard.addView(Ui.tv(this, "التصميم والألوان", 12.5f, Ui.MUTED, true));
        themeCard.addView(Ui.gap(this, 10));
        String[][] themes = {
                {"indigo", "الفخامة البنكية", "كحلي + نيلي"},
                {"oled", "OLED زمردي", "أسود نقي"},
                {"amber", "العنبري الدافئ", "أريح بالليل"},
                {"light", "النهاري اللؤلؤي", "تحت الشمس"}
        };
        String curTheme = Prefs.theme(this);
        for (int r = 0; r < 2; r++) {
            if (r > 0) themeCard.addView(Ui.gap(this, 8));
            LinearLayout trow = Ui.row(this);
            for (int c = 0; c < 2; c++) {
                int idx = r * 2 + c;
                final String mode = themes[idx][0];
                boolean on = curTheme.equals(mode);
                if (c > 0) trow.addView(Ui.hgap(this, 8));

                LinearLayout tile = Ui.row(this);
                tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setBackground(Ui.ripple(on ? Ui.ACCENT_SOFT : Ui.PANEL, 14,
                        on ? Ui.ACCENT : Ui.LINE, on ? 1.5f : Ui.CARD_STROKE));
                tile.setPadding(Ui.dp(10), Ui.dp(10), Ui.dp(10), Ui.dp(10));
                tile.setClickable(true);

                FrameLayout swatch = new FrameLayout(this);
                swatch.setBackground(Ui.box(Ui.themePreviewBg(mode), 99, Ui.LINE, 1));
                View innerDot = new View(this);
                innerDot.setBackground(Ui.box(Ui.themePreviewAccent(mode), 99, 0, 0));
                FrameLayout.LayoutParams dp = new FrameLayout.LayoutParams(Ui.dp(12), Ui.dp(12));
                dp.gravity = Gravity.CENTER;
                swatch.addView(innerDot, dp);
                tile.addView(swatch, new LinearLayout.LayoutParams(Ui.dp(28), Ui.dp(28)));
                tile.addView(Ui.hgap(this, 8));

                LinearLayout txt = Ui.column(this);
                txt.addView(Ui.tv(this, themes[idx][1], 12.5f, on ? Ui.ACCENT : Ui.INK, true));
                txt.addView(Ui.tv(this, themes[idx][2], 10.5f, Ui.MUTED, false));
                tile.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                tile.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (!Prefs.theme(SettingsActivity.this).equals(mode)) {
                            Prefs.setTheme(SettingsActivity.this, mode);
                            Ui.applyTheme(SettingsActivity.this);
                            recreate();
                        }
                    }
                });
                trow.addView(tile, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            themeCard.addView(trow);
        }
        root.addView(themeCard);

        root.addView(Ui.gap(this, 12));
        shopsContainer = Ui.card(this);
        drawShopsCard();
        root.addView(shopsContainer);

        root.addView(Ui.gap(this, 12));
        zonesCard = Ui.card(this);
        loadZoneDrafts(selectedZoneShop);
        drawZonesCard();
        root.addView(zonesCard);

        root.addView(Ui.gap(this, 12));
        LinearLayout targetCard = Ui.card(this);
        targetCard.addView(Ui.tv(this, "تحدي الشفت (عدد الأوردرات)", 12f, Ui.MUTED, true));
        LinearLayout tRow = Ui.row(this);
        tRow.setGravity(Gravity.CENTER_VERTICAL);
        tRow.setPadding(0, Ui.dp(6), 0, 0);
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
        tRow.addView(target, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tRow.addView(Ui.hgap(this, 8));
        TextView saveTarget = Ui.button(this, "حفظ", Ui.ACCENT, Ui.ON_ACCENT, 14f);
        saveTarget.setPadding(Ui.dp(18), Ui.dp(11), Ui.dp(18), Ui.dp(11));
        saveTarget.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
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
                Prefs.setTarget(SettingsActivity.this, t);
                Ui.toast(SettingsActivity.this, "اتحفظ التحدي ✓");
            }
        });
        tRow.addView(saveTarget);
        targetCard.addView(tRow);
        root.addView(targetCard);

        root.addView(Ui.gap(this, 12));
        LinearLayout note = Ui.card(this);
        note.addView(Ui.tv(this, "كل أوردراتك وتقفيلاتك ومناطق المطاعم محفوظة على الموبايل بس — "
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
        if (zonesCard != null && !zonesDirty) {
            if (!db.isShopActive(selectedZoneShop)) {
                selectedZoneShop = db.firstActiveShopId();
                loadZoneDrafts(selectedZoneShop);
            }
            drawZonesCard();
        }
    }

    private void loadZoneDrafts(int shopId) {
        drafts.clear();
        for (Db.Zone z : db.zonesOfShop(this, shopId)) {
            drafts.add(new ZoneDraft(z.label, Ui.money(z.fee)));
        }
        if (drafts.isEmpty()) {
            drafts.add(new ZoneDraft("", "20"));
        }
        zonesDirty = false;
    }

    private boolean saveCurrentZones() {
        List<Db.Zone> out = new ArrayList<>();
        for (int i = 0; i < drafts.size(); i++) {
            ZoneDraft zd = drafts.get(i);
            String rawFee = zd.fee == null ? "" : zd.fee.replace(",", "").trim();
            if (rawFee.startsWith("-") || rawFee.startsWith("−")) {
                Ui.toast(this, "سعر منطقة " + (i + 1) + " مش ينفع يكون سالب");
                return false;
            }
            String cleaned = Ui.cleanNumber(rawFee);
            if (cleaned.length() == 0) {
                Ui.toast(this, "اكتب سعر منطقة " + (i + 1));
                return false;
            }
            double val;
            try {
                val = Double.parseDouble(cleaned);
            } catch (Exception e) {
                Ui.toast(this, "سعر منطقة " + (i + 1) + " غير صحيح");
                return false;
            }
            out.add(new Db.Zone(i + 1, zd.label, val));
        }
        db.saveZonesOfShop(selectedZoneShop, out);
        zonesDirty = false;
        Ui.toast(this, "اتحفظت مناطق «" + Db.name(selectedZoneShop) + "» ✓");
        return true;
    }

    private void switchZoneShop(final int targetShop) {
        if (targetShop == selectedZoneShop) {
            return;
        }
        guardUnsaved(new Runnable() {
            @Override
            public void run() {
                selectedZoneShop = targetShop;
                loadZoneDrafts(targetShop);
                drawZonesCard();
            }
        });
    }

    private void guardUnsaved(final Runnable next) {
        if (!zonesDirty) {
            if (next != null) next.run();
            return;
        }
        AlertDialog.Builder b = Ui.dialog(this, "حفظ تعديلات «" + Db.name(selectedZoneShop) + "»؟");
        b.setMessage("عندك تعديلات لسه ماتحفظتش في مناطق المطعم الحالي.");
        b.setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                if (saveCurrentZones() && next != null) {
                    next.run();
                }
            }
        });
        b.setNegativeButton("تجاهل", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                zonesDirty = false;
                if (next != null) next.run();
            }
        });
        b.show();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (zonesDirty) {
            guardUnsaved(new Runnable() {
                @Override
                public void run() {
                    SettingsActivity.super.onBackPressed();
                }
            });
            return;
        }
        super.onBackPressed();
    }

    private void drawZonesCard() {
        zonesCard.removeAllViews();
        final List<Db.Shop> active = db.activeShops();
        if (!db.isShopActive(selectedZoneShop) && !active.isEmpty()) {
            selectedZoneShop = active.get(0).id;
            loadZoneDrafts(selectedZoneShop);
        }
        int accent = Ui.shopColor(selectedZoneShop);
        int soft = Ui.shopSoft(selectedZoneShop);

        zonesCard.addView(Ui.tv(this, "أسعار ومناطق التوصيل لكل مطعم", 13.5f, Ui.INK, true));
        zonesCard.addView(Ui.tv(this, "اختار المطعم وعدّل أسماء المناطق (اختياري) وأسعارها براحتك",
                11.5f, Ui.MUTED, false));
        zonesCard.addView(Ui.gap(this, 10));

        // Shop switcher chips
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = Ui.row(this);
        for (int i = 0; i < active.size(); i++) {
            final Db.Shop s = active.get(i);
            boolean on = s.id == selectedZoneShop;
            int sc = Ui.shopColor(s.id);
            TextView ch = Ui.pill(this, s.name, on ? sc : Ui.PANEL, on ? Ui.ON_ACCENT : Ui.INK, 12.5f);
            ch.setPadding(Ui.dp(14), Ui.dp(8), Ui.dp(14), Ui.dp(8));
            if (!on) {
                ch.setBackground(Ui.ripple(Ui.PANEL, 12, Ui.LINE, 1));
            }
            ch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchZoneShop(s.id);
                }
            });
            if (i > 0) {
                chipRow.addView(Ui.hgap(this, 7));
            }
            chipRow.addView(ch);
        }
        hsv.addView(chipRow);
        zonesCard.addView(hsv);
        zonesCard.addView(Ui.gap(this, 8));

        boolean isCustom = db.hasCustomZones(selectedZoneShop);
        zonesCard.addView(Ui.tv(this,
                isCustom ? "مناطق مخصصة لـ «" + Db.name(selectedZoneShop) + "» (" + drafts.size() + ")"
                        : "بتستخدم الأسعار الافتراضية — أول ما تحفظ هتتخصص لـ «" + Db.name(selectedZoneShop) + "»",
                11f, isCustom ? accent : Ui.MUTED, isCustom));
        zonesCard.addView(Ui.gap(this, 8));

        // Column labels
        LinearLayout colHead = Ui.row(this);
        colHead.setPadding(Ui.dp(2), 0, Ui.dp(2), Ui.dp(4));
        colHead.addView(Ui.tv(this, "#", 11f, Ui.MUTED, true),
                new LinearLayout.LayoutParams(Ui.dp(28), ViewGroup.LayoutParams.WRAP_CONTENT));
        colHead.addView(Ui.hgap(this, 6));
        colHead.addView(Ui.tv(this, "اسم المنطقة (اختياري)", 11f, Ui.MUTED, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        colHead.addView(Ui.hgap(this, 6));
        TextView feeLbl = Ui.tv(this, "السعر", 11f, Ui.MUTED, true);
        feeLbl.setGravity(Gravity.CENTER);
        colHead.addView(feeLbl, new LinearLayout.LayoutParams(Ui.dp(74), ViewGroup.LayoutParams.WRAP_CONTENT));
        if (drafts.size() > 1) {
            colHead.addView(Ui.hgap(this, 36));
        }
        zonesCard.addView(colHead);

        for (int i = 0; i < drafts.size(); i++) {
            final int pos = i;
            final ZoneDraft zd = drafts.get(i);
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(4), 0, Ui.dp(4));

            TextView badge = Ui.tv(this, String.valueOf(i + 1), 12f, accent, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.box(soft, 9, 0, 0));
            row.addView(badge, new LinearLayout.LayoutParams(Ui.dp(28), Ui.dp(34)));
            row.addView(Ui.hgap(this, 6));

            final EditText nameEt = new EditText(this);
            nameEt.setHint("منطقة " + (i + 1));
            nameEt.setHintTextColor(Ui.MUTED);
            nameEt.setText(zd.label);
            nameEt.setSingleLine(true);
            nameEt.setTypeface(Ui.font(false));
            nameEt.setTextSize(13.5f);
            nameEt.setTextColor(Ui.INK);
            nameEt.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            nameEt.setTextDirection(View.TEXT_DIRECTION_RTL);
            nameEt.setBackground(Ui.box(Ui.FIELD, 10, Ui.LINE, 1));
            nameEt.setPadding(Ui.dp(9), Ui.dp(7), Ui.dp(9), Ui.dp(7));
            nameEt.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void afterTextChanged(Editable s) {
                    zd.label = s.toString();
                    zonesDirty = true;
                }
            });
            row.addView(nameEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.hgap(this, 6));

            final EditText feeEt = new EditText(this);
            feeEt.setHint("0");
            feeEt.setHintTextColor(Ui.MUTED);
            feeEt.setText(zd.fee);
            feeEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            feeEt.setTypeface(Ui.font(false));
            feeEt.setFontFeatureSettings("tnum");
            feeEt.setTextSize(14f);
            feeEt.setTextColor(Ui.INK);
            feeEt.setGravity(Gravity.CENTER);
            feeEt.setBackground(Ui.box(Ui.FIELD, 10, Ui.LINE, 1));
            feeEt.setPadding(Ui.dp(6), Ui.dp(7), Ui.dp(6), Ui.dp(7));
            feeEt.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void afterTextChanged(Editable s) {
                    zd.fee = s.toString();
                    zonesDirty = true;
                }
            });
            row.addView(feeEt, new LinearLayout.LayoutParams(Ui.dp(74), ViewGroup.LayoutParams.WRAP_CONTENT));

            if (drafts.size() > 1) {
                row.addView(Ui.hgap(this, 6));
                FrameLayout del = new FrameLayout(this);
                del.setBackground(Ui.ripple(Ui.DANGER_SOFT, 9, 0, 0));
                del.setClickable(true);
                del.setContentDescription("حذف المنطقة");
                View xIc = Ui.icon(this, "close", Ui.DANGER, 13);
                FrameLayout.LayoutParams xp = new FrameLayout.LayoutParams(Ui.dp(13), Ui.dp(13));
                xp.gravity = Gravity.CENTER;
                del.addView(xIc, xp);
                del.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        drafts.remove(pos);
                        zonesDirty = true;
                        drawZonesCard();
                        if (db.countOrdersOfShop(selectedZoneShop) > 0) {
                            Ui.toast(SettingsActivity.this, "تم حذف المنطقة — سعر توصيل الأوردرات القديمة محفوظ.");
                        }
                    }
                });
                row.addView(del, new LinearLayout.LayoutParams(Ui.dp(30), Ui.dp(34)));
            }
            zonesCard.addView(row);
        }

        zonesCard.addView(Ui.gap(this, 10));
        LinearLayout tools = Ui.row(this);
        TextView addZone = Ui.pill(this, "+ إضافة منطقة", Ui.PANEL, Ui.INK, 12.5f);
        addZone.setBackground(Ui.ripple(Ui.PANEL, 12, Ui.LINE, 1));
        addZone.setPadding(Ui.dp(12), Ui.dp(9), Ui.dp(12), Ui.dp(9));
        addZone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                drafts.add(new ZoneDraft("", ""));
                zonesDirty = true;
                drawZonesCard();
            }
        });
        tools.addView(addZone, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (active.size() > 1) {
            tools.addView(Ui.hgap(this, 8));
            TextView copyBtn = Ui.pill(this, "نسخ من مطعم", Ui.PANEL, Ui.INK, 12.5f);
            copyBtn.setBackground(Ui.ripple(Ui.PANEL, 12, Ui.LINE, 1));
            copyBtn.setPadding(Ui.dp(12), Ui.dp(9), Ui.dp(12), Ui.dp(9));
            copyBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askCopyZones(active);
                }
            });
            tools.addView(copyBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        zonesCard.addView(tools);

        zonesCard.addView(Ui.gap(this, 10));
        TextView saveZones = Ui.button(this, "حفظ مناطق «" + Db.name(selectedZoneShop) + "»",
                accent, Ui.ON_ACCENT, 14.5f);
        saveZones.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (saveCurrentZones()) {
                    drawZonesCard();
                }
            }
        });
        zonesCard.addView(saveZones);
    }

    private void askCopyZones(List<Db.Shop> active) {
        final List<Db.Shop> others = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Db.Shop s : active) {
            if (s.id != selectedZoneShop) {
                others.add(s);
                names.add(s.name + " (" + db.zonesOfShop(this, s.id).size() + " منطقة)");
            }
        }
        if (others.isEmpty()) {
            return;
        }
        AlertDialog.Builder b = Ui.dialog(this, "نسخ المناطق من:");
        b.setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                Db.Shop src = others.get(which);
                drafts.clear();
                for (Db.Zone z : db.zonesOfShop(SettingsActivity.this, src.id)) {
                    drafts.add(new ZoneDraft(z.label, Ui.money(z.fee)));
                }
                zonesDirty = true;
                drawZonesCard();
                Ui.toast(SettingsActivity.this, "اتنسخت مناطق «" + src.name + "» — اضغط حفظ للتأكيد");
            }
        });
        b.setNegativeButton("إلغاء", null);
        b.show();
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
                guardUnsaved(new Runnable() {
                    @Override
                    public void run() {
                        showShopDialog(null, active.size() % Ui.SHOP_COLOR_COUNT);
                    }
                });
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
                row.addView(dot, new LinearLayout.LayoutParams(Ui.dp(10), Ui.dp(10)));
                row.addView(Ui.hgap(this, 10));
                row.addView(Ui.tv(this, s.name, 13f, Ui.MUTED, false),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView restore = Ui.pill(this, "استرجاع", Ui.CARD, Ui.GREEN, 11.5f);
                restore.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        db.setShopActive(s.id, true);
                        drawShopsCard();
                        drawZonesCard();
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
        row.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        row.setGravity(Gravity.CENTER_VERTICAL);

        View dot = new View(this);
        dot.setBackground(Ui.box(Ui.shopPaletteColor(s.colorIdx), 99, 0, 0));
        row.addView(dot, new LinearLayout.LayoutParams(Ui.dp(12), Ui.dp(12)));
        row.addView(Ui.hgap(this, 10));

        int orderCount = db.countOrdersOfShop(s.id);
        int zoneCount = db.zonesOfShop(this, s.id).size();
        LinearLayout col = Ui.column(this);
        col.addView(Ui.tv(this, s.name, 14f, Ui.INK, true));
        col.addView(Ui.tv(this,
                (orderCount == 0 ? "بدون أوردرات بعد" : orderCount + " أوردر مسجّل")
                        + " • " + zoneCount + " منطقة",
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
        final int[] copyFromShop = {-1}; // -1 = default prices
        final List<Db.Shop> existing = db.activeShops();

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

        if (editing == null && !existing.isEmpty()) {
            wrap.addView(Ui.gap(this, 12));
            wrap.addView(Ui.tv(this, "أسعار التوصيل المبدئية:", 12f, Ui.MUTED, true));
            wrap.addView(Ui.gap(this, 6));
            HorizontalScrollView chv = new HorizontalScrollView(this);
            chv.setHorizontalScrollBarEnabled(false);
            final LinearLayout crow = Ui.row(this);
            final Runnable[] paintCopy = new Runnable[1];
            paintCopy[0] = new Runnable() {
                @Override
                public void run() {
                    crow.removeAllViews();
                    TextView defChip = Ui.pill(SettingsActivity.this, "الافتراضي",
                            copyFromShop[0] == -1 ? Ui.GREEN : Ui.PANEL,
                            copyFromShop[0] == -1 ? Ui.ON_ACCENT : Ui.INK, 12f);
                    defChip.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            copyFromShop[0] = -1;
                            paintCopy[0].run();
                        }
                    });
                    crow.addView(defChip);
                    for (final Db.Shop s : existing) {
                        crow.addView(Ui.hgap(SettingsActivity.this, 6));
                        boolean on = copyFromShop[0] == s.id;
                        TextView sc = Ui.pill(SettingsActivity.this, s.name,
                                on ? Ui.shopColor(s.id) : Ui.PANEL,
                                on ? Ui.ON_ACCENT : Ui.INK, 12f);
                        sc.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                copyFromShop[0] = s.id;
                                paintCopy[0].run();
                            }
                        });
                        crow.addView(sc);
                    }
                }
            };
            paintCopy[0].run();
            chv.addView(crow);
            wrap.addView(chv);
            wrap.addView(Ui.gap(this, 4));
            wrap.addView(Ui.tv(this, "تقدر تعدّل أسماء وأسعار مناطقه تحت بعد الإضافة.", 11f, Ui.MUTED, false));
        }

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
                for (Db.Shop other : db.allShops()) {
                    if ((editing == null || other.id != editing.id)
                            && other.name.trim().equalsIgnoreCase(n)) {
                        Ui.toast(SettingsActivity.this,
                                other.active ? "فيه مطعم بنفس الاسم ده موجود بالفعل"
                                        : "الاسم ده لمطعم مؤرشف — تقدر تعمله استرجاع من القائمة");
                        return;
                    }
                }
                if (editing == null) {
                    int id = db.addShop(n, chosenColor[0]);
                    if (copyFromShop[0] >= 0) {
                        db.copyZones(SettingsActivity.this, copyFromShop[0], id);
                    }
                    Prefs.setShop(SettingsActivity.this, id);
                    selectedZoneShop = id;
                    loadZoneDrafts(id);
                    Ui.toast(SettingsActivity.this, "اتضاف «" + n + "» ✓ — عدّل مناطقه تحت");
                } else {
                    db.updateShop(editing.id, n, chosenColor[0]);
                    Ui.toast(SettingsActivity.this, "اتحدّث «" + n + "» ✓");
                }
                drawShopsCard();
                drawZonesCard();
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
                if (selectedZoneShop == s.id) {
                    selectedZoneShop = db.firstActiveShopId();
                    loadZoneDrafts(selectedZoneShop);
                }
                drawShopsCard();
                drawZonesCard();
            }
        });
        b.setNegativeButton("إلغاء", null);
        b.show();
    }
}
