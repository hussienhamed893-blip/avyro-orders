package com.avyro.orders2;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** One order: restaurant, invoice, total, promo discount, per-shop zone, cash/visa/split payment, change calculator, and move-to-day. */
public class FormActivity extends Activity {

    private Db db;
    private LinearLayout root;
    private int shop;
    private int zone;
    private int payMode = Db.PAY_CASH;
    private EditText invoice;
    private EditText total;
    private EditText discount;
    private TextView payableHint;
    private EditText fee;
    private EditText visaPart;
    private LinearLayout splitBox;
    private TextView splitHint;
    private EditText paidByCustomer;
    private LinearLayout changeBox;
    private TextView changeHint;
    private EditText note;
    private LinearLayout shopTabsWrap;
    private TextView payCash;
    private TextView payVisa;
    private TextView paySplit;
    private LinearLayout zoneRow;
    private TextView saveButton;
    private long editing;
    private Db.Order existingOrder;
    private final List<Db.Shop> formShops = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);
        shop = Prefs.shop(this);
        if (!db.isShopActive(shop)) {
            shop = db.firstActiveShopId();
        }
        zone = -1;
        editing = getIntent().getLongExtra("orderId", 0);
        existingOrder = editing > 0 ? db.order(editing) : null;
        if (editing > 0 && existingOrder == null) {
            editing = 0;
            Ui.toast(this, "الأوردر ده مش موجود");
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(Ui.BG);
        root = Ui.column(this);
        root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(26));
        scroll.addView(root);
        setContentView(scroll);

        LinearLayout head = Ui.row(this);
        TextView title = Ui.tv(this, editing > 0 ? "تعديل أوردر" : "أوردر جديد", 22f, Ui.INK, true);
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
        shopTabsWrap = Ui.column(this);
        shopTabsWrap.setPadding(0, Ui.dp(6), 0, 0);
        card.addView(shopTabsWrap);

        card.addView(Ui.gap(this, 14));
        card.addView(Ui.tv(this, "رقم الأوردر", 12f, Ui.MUTED, true));
        invoice = field("مثال 1042", InputType.TYPE_CLASS_NUMBER);
        card.addView(invoice);

        card.addView(Ui.gap(this, 12));
        card.addView(Ui.tv(this, "إجمالي الأوردر (المطبوع في الفاتورة)", 12f, Ui.MUTED, true));
        total = field("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        card.addView(total);

        card.addView(Ui.gap(this, 12));
        card.addView(Ui.tv(this, "خصم / بروموكود (اختياري)", 12f, Ui.CASH, true));
        discount = field("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        card.addView(discount);
        payableHint = Ui.tv(this, "", 12f, Ui.CASH, true);
        payableHint.setPadding(0, Ui.dp(5), 0, 0);
        payableHint.setVisibility(View.GONE);
        card.addView(payableHint);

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
        card.addView(Ui.tv(this, "طريقة الدفع", 12f, Ui.MUTED, true));
        LinearLayout pay = Ui.row(this);
        pay.setPadding(0, Ui.dp(6), 0, 0);
        payCash = tab("كاش");
        payVisa = tab("فيزا");
        paySplit = tab("مقسّم");
        pay.addView(payCash, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pay.addView(Ui.hgap(this, 6));
        pay.addView(payVisa, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pay.addView(Ui.hgap(this, 6));
        pay.addView(paySplit, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(pay);

        // #8 Split payment box (only visible when payMode == PAY_SPLIT)
        splitBox = Ui.column(this);
        splitBox.setPadding(0, Ui.dp(10), 0, 0);
        splitBox.addView(Ui.tv(this, "المبلغ المدفوع فيزا", 12f, Ui.INFO, true));
        visaPart = field("0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        splitBox.addView(visaPart);
        splitHint = Ui.tv(this, "", 12f, Ui.INFO, true);
        splitHint.setPadding(0, Ui.dp(4), 0, 0);
        splitBox.addView(splitHint);
        card.addView(splitBox);

        // #1 Live change calculator (visible for cash & split payments)
        changeBox = Ui.column(this);
        changeBox.setBackground(Ui.box(Ui.PANEL, 14, Ui.LINE, 1));
        changeBox.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cbp.topMargin = Ui.dp(12);
        changeBox.setLayoutParams(cbp);
        changeBox.addView(Ui.tv(this, "حاسبة الباقي (اختياري) — العميل دفع كام؟", 11.5f, Ui.MUTED, true));
        paidByCustomer = field("مثال: 500", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        paidByCustomer.setBackground(Ui.box(Ui.CARD, 10, Ui.LINE, 1));
        changeBox.addView(paidByCustomer);
        LinearLayout quickRow = Ui.row(this);
        quickRow.setPadding(0, Ui.dp(6), 0, 0);
        int[] bills = {100, 200, 500, 1000};
        for (int i = 0; i < bills.length; i++) {
            final int amt = bills[i];
            if (i > 0) quickRow.addView(Ui.hgap(this, 6));
            TextView bp = Ui.pill(this, String.valueOf(amt), Ui.CARD, Ui.INK, 12f);
            bp.setBackground(Ui.ripple(Ui.CARD, 10, Ui.LINE, 1));
            bp.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    paidByCustomer.setText(String.valueOf(amt));
                }
            });
            quickRow.addView(bp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        changeBox.addView(quickRow);
        changeHint = Ui.tv(this, "", 13f, Ui.GREEN, true);
        changeHint.setPadding(0, Ui.dp(6), 0, 0);
        changeHint.setVisibility(View.GONE);
        changeBox.addView(changeHint);
        card.addView(changeBox);

        card.addView(Ui.gap(this, 12));
        card.addView(Ui.tv(this, "ملاحظة (اختياري)", 12f, Ui.MUTED, true));
        note = field("مثال: خصم يكمل", InputType.TYPE_CLASS_TEXT);
        card.addView(note);
        root.addView(card);

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { updateLiveHints(); }
        };
        total.addTextChangedListener(watcher);
        discount.addTextChangedListener(watcher);
        visaPart.addTextChangedListener(watcher);
        paidByCustomer.addTextChangedListener(watcher);

        root.addView(Ui.gap(this, 16));
        saveButton = Ui.button(this, editing > 0 ? "حفظ التعديل" : "حفظ الأوردر", Ui.ACCENT, Ui.ON_ACCENT, 17f);
        saveButton.setPadding(Ui.dp(16), Ui.dp(15), Ui.dp(16), Ui.dp(15));
        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        root.addView(saveButton);

        // #7 Move order to another day when editing
        if (editing > 0 && existingOrder != null) {
            root.addView(Ui.gap(this, 10));
            TextView moveBtn = Ui.button(this,
                    "نقل الأوردر ليوم تاني (حالياً: " + Shift.label(existingOrder.day) + ")",
                    Ui.CARD, Ui.INFO, 13.5f);
            moveBtn.setBackground(Ui.ripple(Ui.CARD, 14, Ui.LINE, 1));
            moveBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askMoveDay();
                }
            });
            root.addView(moveBtn);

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

        if (existingOrder != null) {
            fill(existingOrder);
        }
        drawShop();
        drawPay();
        drawZones();
        updateLiveHints();
    }

    private void askMoveDay() {
        if (existingOrder == null) {
            return;
        }
        Calendar cal = Calendar.getInstance(Shift.TZ);
        cal.setTime(Shift.parse(existingOrder.day));
        int style = Ui.isLight()
                ? android.R.style.Theme_Material_Light_Dialog_Alert
                : android.R.style.Theme_Material_Dialog_Alert;
        DatePickerDialog dp = new DatePickerDialog(this, style, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                String targetDay = Shift.dayKey(year, month + 1, dayOfMonth);
                if (targetDay.equals(existingOrder.day)) {
                    Ui.toast(FormActivity.this, "الأوردر موجود في اليوم ده بالفعل");
                    return;
                }
                if (db.moveOrderToDay(editing, targetDay)) {
                    Ui.toast(FormActivity.this, "اتنقل الأوردر ليوم " + Shift.label(targetDay) + " ✓");
                    finish();
                } else {
                    Ui.toast(FormActivity.this, "النقل ماتمش — جرّب تاني");
                }
            }
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        dp.setTitle("اختار اليوم الجديد للأوردر");
        dp.show();
    }

    private void updateLiveHints() {
        double amt = Ui.parseNumber(total.getText().toString());
        double disc = Ui.parseNumber(discount.getText().toString());
        double payable = Db.r2(Math.max(0, amt - disc));

        if (amt > 0 && disc > 0) {
            if (disc > amt) {
                payableHint.setText("تنبيه: الخصم أكبر من إجمالي الأوردر");
                payableHint.setTextColor(Ui.DANGER);
            } else {
                payableHint.setText("العميل يدفع: " + Ui.eg(payable)
                        + " • البروموكود " + Ui.money(disc) + " يتسوّى بليل");
                payableHint.setTextColor(Ui.CASH);
            }
            payableHint.setVisibility(View.VISIBLE);
        } else {
            payableHint.setVisibility(View.GONE);
        }

        double cashNeeded = payable;
        if (payMode == Db.PAY_SPLIT) {
            double vp = Ui.parseNumber(visaPart.getText().toString());
            double cp = Db.r2(payable - vp);
            if (amt <= 0) {
                splitHint.setText("اكتب إجمالي الأوردر الأول");
                splitHint.setTextColor(Ui.MUTED);
            } else if (vp <= 0 || vp >= payable) {
                splitHint.setText("جزء الفيزا لازم يكون أكبر من 0 وأقل من " + Ui.eg(payable));
                splitHint.setTextColor(Ui.DANGER);
            } else {
                splitHint.setText("الباقي كاش من العميل: " + Ui.eg(cp));
                splitHint.setTextColor(Ui.INFO);
            }
            cashNeeded = Math.max(0, cp);
        } else if (payMode == Db.PAY_VISA) {
            cashNeeded = 0;
        }

        double paid = Ui.parseNumber(paidByCustomer.getText().toString());
        if (paid > 0 && cashNeeded > 0) {
            double diff = Db.r2(paid - cashNeeded);
            if (diff >= 0) {
                changeHint.setText("الباقي للعميل: " + Ui.eg(diff));
                changeHint.setTextColor(Ui.GREEN);
            } else {
                changeHint.setText("ناقص من العميل: " + Ui.eg(-diff));
                changeHint.setTextColor(Ui.DANGER);
            }
            changeHint.setVisibility(View.VISIBLE);
        } else {
            changeHint.setVisibility(View.GONE);
        }
    }

    private void fill(Db.Order o) {
        shop = o.shop;
        payMode = o.payMode == Db.PAY_SPLIT ? Db.PAY_SPLIT : (o.payMode == Db.PAY_VISA || o.visa ? Db.PAY_VISA : Db.PAY_CASH);
        zone = o.zone > 0 ? o.zone - 1 : -1;
        invoice.setText(o.invoice);
        total.setText(Ui.money(o.total));
        discount.setText(o.discount > 0 ? Ui.money(o.discount) : "");
        fee.setText(Ui.money(o.fee));
        if (payMode == Db.PAY_SPLIT) {
            visaPart.setText(Ui.money(o.visaAmount));
        }
        note.setText(o.note == null ? "" : o.note);
    }

    private TextView tab(String text) {
        TextView t = Ui.pill(this, text, Ui.CARD, Ui.INK, 13.5f);
        t.setPadding(0, Ui.dp(11), 0, Ui.dp(11));
        return t;
    }

    private EditText field(String hint, int type) {
        EditText e = Ui.input(this, hint, type, 16f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(6);
        e.setLayoutParams(p);
        return e;
    }

    private void drawShop() {
        formShops.clear();
        boolean hasSelected = false;
        for (Db.Shop s : db.activeShops()) {
            formShops.add(s);
            if (s.id == shop) {
                hasSelected = true;
            }
        }
        if (!hasSelected) {
            for (Db.Shop s : db.allShops()) {
                if (s.id == shop) {
                    formShops.add(s);
                    break;
                }
            }
        }
        shopTabsWrap.removeAllViews();
        LinearLayout tabs = Ui.row(this);
        boolean scroll = formShops.size() > 2;
        for (int i = 0; i < formShops.size(); i++) {
            final Db.Shop s = formShops.get(i);
            TextView t = tab(s.name);
            if (scroll) {
                t.setPadding(Ui.dp(16), Ui.dp(11), Ui.dp(16), Ui.dp(11));
            }
            if (shop == s.id) {
                t.setBackground(Ui.ripple(Ui.shopColor(s.id), 14, 0, 0));
                t.setTextColor(Ui.ON_ACCENT);
            } else {
                t.setBackground(Ui.ripple(Ui.CARD, 14, Ui.LINE, 1));
                t.setTextColor(Ui.INK);
            }
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (shop != s.id) {
                        shop = s.id;
                        List<Db.Zone> zs = db.zonesOfShop(FormActivity.this, shop);
                        if (zone >= 0) {
                            if (zone < zs.size()) {
                                fee.setText(Ui.money(zs.get(zone).fee));
                            } else {
                                zone = -1;
                                fee.setText("");
                            }
                        }
                        drawShop();
                        drawZones();
                    }
                }
            });
            LinearLayout.LayoutParams lp = scroll
                    ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                tabs.addView(Ui.hgap(this, 8));
            }
            tabs.addView(t, lp);
        }
        if (scroll) {
            HorizontalScrollView hsv = new HorizontalScrollView(this);
            hsv.setHorizontalScrollBarEnabled(false);
            hsv.addView(tabs);
            shopTabsWrap.addView(hsv);
        } else {
            shopTabsWrap.addView(tabs);
        }
    }

    private void drawPay() {
        paintPay(payCash, payMode == Db.PAY_CASH, Ui.CASH);
        paintPay(payVisa, payMode == Db.PAY_VISA, Ui.VISA);
        paintPay(paySplit, payMode == Db.PAY_SPLIT, Ui.INFO);
        splitBox.setVisibility(payMode == Db.PAY_SPLIT ? View.VISIBLE : View.GONE);
        changeBox.setVisibility(payMode == Db.PAY_VISA ? View.GONE : View.VISIBLE);

        payCash.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                payMode = Db.PAY_CASH;
                drawPay();
                updateLiveHints();
            }
        });
        payVisa.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                payMode = Db.PAY_VISA;
                drawPay();
                updateLiveHints();
            }
        });
        paySplit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                payMode = Db.PAY_SPLIT;
                drawPay();
                updateLiveHints();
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

    private void drawZones() {
        zoneRow.removeAllViews();
        final List<Db.Zone> zs = db.zonesOfShop(this, shop);
        int accent = Ui.shopColor(shop);
        for (int i = 0; i < zs.size(); i++) {
            final int index = i;
            final Db.Zone z = zs.get(i);
            TextView chip = Ui.pill(this, z.chipText(), Ui.CARD, Ui.INK, 12f);
            chip.setBackground(Ui.box(zone == i ? accent : Ui.CARD, 12, zone == i ? accent : Ui.LINE, 1));
            if (zone == i) {
                chip.setTextColor(Ui.ON_ACCENT);
            }
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    zone = index;
                    fee.setText(Ui.money(z.fee));
                    drawZones();
                }
            });
            if (i > 0) {
                zoneRow.addView(Ui.hgap(this, 6));
            }
            zoneRow.addView(chip);
        }
    }

    private void save() {
        Ui.OrderDraft d = new Ui.OrderDraft();
        String err = Ui.validateOrder(
                invoice.getText().toString(),
                total.getText().toString(),
                discount.getText().toString(),
                fee.getText().toString(),
                payMode,
                visaPart.getText().toString(),
                note.getText().toString(),
                d);
        if (err != null) {
            Ui.toast(this, err);
            return;
        }
        saveButton.setEnabled(false);
        if (editing > 0) {
            if (db.updateOrder(editing, shop, d.invoice, d.total, d.discount, d.fee,
                    Math.max(0, zone + 1), d.payMode, d.visaAmount, d.note)) {
                Prefs.setShop(this, shop);
                Ui.toast(this, "اتعدل ✓");
                finish();
            } else {
                saveButton.setEnabled(true);
                Ui.toast(this, "التعديل ماتحفظش — جرّب تاني");
            }
            return;
        }
        long now = System.currentTimeMillis();
        Db.ShiftRow open = db.openShift();
        String day = open != null ? open.day : Shift.today();
        boolean dup = db.looksDuplicate(shop, d.invoice, day);
        long shift = db.ensureShift();
        db.addOrder(shift, shop, d.invoice, d.total, d.discount, d.fee, Math.max(0, zone + 1),
                d.payMode, d.visaAmount, now, dup ? Db.REVIEW : Db.NEW, d.note);
        Prefs.setShop(this, shop);
        Ui.toast(this, Ui.savedOrderToast(d, dup));
        finish();
    }
}
