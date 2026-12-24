package com.avyro.orders2;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.List;
import android.widget.TextView;


/** One order: which restaurant, the order number, the money, the zone, and how he paid. */
public class FormActivity extends Activity {


    private Db db;
    private LinearLayout root;
    private int shop;
    private int zone;
    private boolean visa;
    private EditText invoice;
    private EditText total;
    private EditText fee;
    private TextView shopB;
    private TextView shopZ;
    private TextView payVisa;
    private TextView payCash;
    private LinearLayout zoneRow;
    private TextView title;
    private TextView saveButton;
    private long editing;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);
        shop = Prefs.shop(this);
        zone = -1;
        visa = false;
        editing = getIntent().getLongExtra("orderId", 0);
        Db.Order existing = editing > 0 ? db.order(editing) : null;
        if (editing > 0 && existing == null) {
            editing = 0;
            Ui.toast(this, "الأوردر ده مش موجود");
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        root = Ui.column(this);
        root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(26));
        scroll.addView(root);
        setContentView(scroll);

        LinearLayout head = Ui.row(this);
        title = Ui.tv(this, editing > 0 ? "تعديل أوردر" : "أوردر جديد", 22f, Ui.INK, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView cancel = Ui.pill(this, "إلغاء", Ui.CARD, Ui.MUTED, 12f);
        cancel.setBackground(Ui.box(Ui.CARD, 12, Ui.LINE, 1));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        head.addView(cancel);
        root.addView(head);

        root.addView(Ui.gap(this, 14));

        LinearLayout card = Ui.card(this);
        card.addView(Ui.tv(this, "المطعم", 12f, Ui.MUTED, true));
        LinearLayout tabs = Ui.row(this);
        tabs.setPadding(0, Ui.dp(6), 0, 0);
        shopB = tab(Db.name(Db.SHOP_B));
        shopZ = tab(Db.name(Db.SHOP_Z));
        tabs.addView(shopB, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tabs.addView(Ui.hgap(this, 8));
        tabs.addView(shopZ, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(tabs);

        card.addView(Ui.gap(this, 14));
        card.addView(Ui.tv(this, "رقم الأوردر", 12f, Ui.MUTED, true));
        invoice = field("مثال 1042", InputType.TYPE_CLASS_NUMBER);
        card.addView(invoice);

        card.addView(Ui.gap(this, 12));
        card.addView(Ui.tv(this, "إجمالي الأوردر", 12f, Ui.MUTED, true));
        total = field("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        card.addView(total);

        card.addView(Ui.gap(this, 12));
        card.addView(Ui.tv(this, "المنطقة", 12f, Ui.MUTED, true));
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.setPadding(0, Ui.dp(6), 0, 0);
        zoneRow = Ui.row(this);
        h.addView(zoneRow);
        card.addView(h);

        card.addView(Ui.gap(this, 12));
        card.addView(Ui.tv(this, "التوصيل", 12f, Ui.MUTED, true));
        fee = field("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        card.addView(fee);

        card.addView(Ui.gap(this, 12));
        card.addView(Ui.tv(this, "الدفع", 12f, Ui.MUTED, true));
        LinearLayout pay = Ui.row(this);
        pay.setPadding(0, Ui.dp(6), 0, 0);
        payVisa = tab("فيزا");
        payCash = tab("كاش");
        pay.addView(payVisa, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pay.addView(Ui.hgap(this, 8));
        pay.addView(payCash, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(pay);
        root.addView(card);

        root.addView(Ui.gap(this, 18));
        saveButton = Ui.button(this, editing > 0 ? "حفظ التعديل" : "حفظ الأوردر", Ui.GREEN, Ui.ON_ACCENT, 17f);
        saveButton.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(16));
        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        root.addView(saveButton);

        if (editing > 0) {
            root.addView(Ui.gap(this, 14));
            LinearLayout log = Ui.card(this);
            log.addView(Ui.tv(this, "سجل التعديلات", 13f, Ui.MUTED, true));
            List<Db.Edit> edits = db.editsOf(editing);
            if (edits.isEmpty()) {
                log.addView(Ui.gap(this, 6));
                log.addView(Ui.tv(this, "مفيش تعديلات على الأوردر ده", 12f, Ui.MUTED, false));
            }
            for (Db.Edit e : edits) {
                LinearLayout row = Ui.column(this);
                row.setPadding(0, Ui.dp(6), 0, 0);
                row.addView(Ui.tv(this, Shift.label(Shift.dayOf(e.at)) + " • " + Shift.time(e.at),
                        11f, Ui.MUTED, false));
                row.addView(Ui.tv(this, e.text, 12f, Ui.INK, false));
                log.addView(row);
            }
            root.addView(log);
        }

        if (existing != null) {
            fill(existing);
        }
        drawShop();
        drawPay();
        drawZones();
    }

    /** Opens a saved order with its own values, so an edit starts from the truth. */
    private void fill(Db.Order o) {
        shop = o.shop;
        visa = o.visa;
        zone = o.zone > 0 ? o.zone - 1 : -1;
        invoice.setText(o.invoice);
        total.setText(Ui.money(o.total));
        fee.setText(Ui.money(o.fee));
    }

    private TextView tab(String text) {
        TextView t = Ui.pill(this, text, Ui.CARD, Ui.INK, 14f);
        t.setPadding(0, Ui.dp(11), 0, Ui.dp(11));
        return t;
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Ui.MUTED);
        e.setTextColor(Ui.INK);
        e.setTypeface(Ui.font(false));
        e.setFontFeatureSettings("tnum");
        e.setTextSize(16.5f);
        e.setInputType(type);
        e.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        e.setTextDirection(View.TEXT_DIRECTION_RTL);
        e.setBackground(Ui.box(Ui.FIELD, 12, Ui.LINE, 1));
        e.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(6);
        e.setLayoutParams(p);
        return e;
    }

    private void drawShop() {
        paintShop(shopB, shop == Db.SHOP_B, Db.SHOP_B);
        paintShop(shopZ, shop == Db.SHOP_Z, Db.SHOP_Z);
        shopB.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shop = Db.SHOP_B;
                drawShop();
            }
        });
        shopZ.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shop = Db.SHOP_Z;
                drawShop();
            }
        });
    }

    private void drawPay() {
        paintPay(payVisa, visa, Ui.VISA);
        paintPay(payCash, !visa, Ui.CASH);
        payVisa.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                visa = true;
                drawPay();
            }
        });
        payCash.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                visa = false;
                drawPay();
            }
        });
    }

    private void paintPay(TextView t, boolean on, int colour) {
        if (on) {
            t.setBackground(Ui.ripple(colour, 14, 0, 0));
            t.setTextColor(Ui.ON_ACCENT);
        } else {
            t.setBackground(Ui.ripple(Ui.CARD, 14, Ui.LINE, 1));
            t.setTextColor(Ui.INK);
        }
    }

    private void paintShop(TextView t, boolean on, int which) {
        if (on) {
            t.setBackground(Ui.ripple(Ui.shopColor(which), 14, 0, 0));
            t.setTextColor(Ui.ON_ACCENT);
        } else {
            t.setBackground(Ui.ripple(Ui.CARD, 14, Ui.LINE, 1));
            t.setTextColor(Ui.INK);
        }
    }

    private void drawZones() {
        zoneRow.removeAllViews();
        double[] fees = Prefs.zones(this);
        for (int i = 0; i < fees.length; i++) {
            final int index = i;
            TextView chip = Ui.pill(this, (i + 1) + " • " + Ui.money(fees[i]), Ui.CARD, Ui.INK, 12f);
            chip.setBackground(Ui.box(zone == i ? Ui.GREEN : Ui.CARD, 12, zone == i ? Ui.GREEN : Ui.LINE, 1));
            if (zone == i) {
                chip.setTextColor(Ui.ON_ACCENT);
            }
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    zone = index;
                    fee.setText(Ui.money(Prefs.zones(FormActivity.this)[index]));
                    drawZones();
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, Ui.dp(6), 0);
            zoneRow.addView(chip, p);
        }
    }

    private void save() {
        String inv = invoice.getText().toString().trim();
        if (inv.length() == 0) {
            Ui.toast(this, "اكتب رقم الأوردر");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(Ui.cleanNumber(total.getText().toString()));
        } catch (Exception e) {
            amount = 0;
        }
        if (amount <= 0) {
            Ui.toast(this, "اكتب إجمالي الأوردر");
            return;
        }
        String rawFee = fee.getText().toString().trim();
        if (rawFee.startsWith("-") || rawFee.startsWith("−")) {
            Ui.toast(this, "قيمة التوصيل مش ينفع تكون سالبة");
            return;
        }
        double delivery;
        try {
            String cleanedFee = Ui.cleanNumber(rawFee);
            delivery = cleanedFee.length() == 0 ? 0 : Double.parseDouble(cleanedFee);
        } catch (Exception e) {
            delivery = 0;
        }
        if (editing > 0) {
            saveButton.setEnabled(false);
            if (db.updateOrder(editing, shop, inv, amount, delivery, Math.max(0, zone + 1), visa)) {
                Prefs.setShop(this, shop);
                Ui.toast(this, "اتعدل ✓");
                finish();
            } else {
                saveButton.setEnabled(true);
                Ui.toast(this, "التعديل ماتحفظش — جرّب تاني");
            }
            return;
        }
        saveButton.setEnabled(false);
        long now = System.currentTimeMillis();
        Db.ShiftRow open = db.openShift();
        boolean openingNewShift = open == null;
        String day = open != null ? open.day : Shift.today();
        boolean dup = db.looksDuplicate(shop, inv, day);
        long shift = db.ensureShift();
        db.addOrder(shift, shop, inv, amount, delivery, Math.max(0, zone + 1), visa, now, dup ? Db.REVIEW : Db.NEW);
        Prefs.setShop(this, shop);
        if (openingNewShift && Prefs.autoTrack(this) && TrackService.hasLocationPermission(this)) {
            TrackService.start(this);
        }
        if (dup) {
            Ui.toast(this, "نفس رقم الأوردر متسجل النهاردة — راح لـ«المراجعة»");
        } else {
            Ui.toast(this, "اتحفظ ✓");
        }
        finish();
    }
}
