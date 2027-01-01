package com.avyro.orders2;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * The whole record as CSV text, and a quiet copy of it on the phone at every closing.
 * There is no export button: the copy is the safety net, and the app itself is the record.
 */
final class Exporter {

    private static final int KEEP = 10;
    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private Exporter() {
    }

    private static String q(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        String safe = s;
        char first = safe.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@'
                || first == '\t' || first == '\r') {
            safe = "'" + safe;
        }
        if (safe.indexOf(',') < 0 && safe.indexOf('"') < 0
                && safe.indexOf('\n') < 0 && safe.indexOf('\r') < 0) {
            return safe;
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private static String n(double v) {
        return Db.num(v);
    }

    static String csv(Context c) {
        Db db = Db.get(c);
        StringBuilder sb = new StringBuilder();
        sb.append("الأوردرات\n");
        sb.append("التاريخ,اليوم,بداية الشفت,الوقت,المطعم,رقم الأوردر,الإجمالي,الخصم,المطلوب من العميل,التوصيل,المنطقة,الدفع,المطلوب للمطعم,ملاحظة\n");
        List<Db.Order> orders = db.allOrders();
        Db.Totals all = new Db.Totals();
        for (Db.Order o : orders) {
            all.add(o);
            sb.append(o.day).append(',');
            sb.append(q(Shift.weekday(o.day))).append(',');
            sb.append(q(Shift.time(o.shiftStart))).append(',');
            sb.append(q(Shift.time(o.ts))).append(',');
            sb.append(q(Db.name(o.shop))).append(',');
            sb.append(q(o.invoice)).append(',');
            sb.append(n(o.total)).append(',');
            sb.append(n(o.discount)).append(',');
            sb.append(n(o.payable())).append(',');
            sb.append(n(o.fee)).append(',');
            sb.append(o.zone > 0 ? q(Db.zoneDisplay(o.shop, o.zone)) : "").append(',');
            String payText = o.isSplit()
                    ? ("مقسّم (فيزا " + n(o.visaPart()) + " / كاش " + n(o.cashPart()) + ")")
                    : (o.payMode == Db.PAY_VISA || o.visa ? "فيزا" : "كاش");
            sb.append(q(payText)).append(',');
            sb.append(n(o.total - o.fee)).append(',');
            sb.append(q(o.note)).append('\n');
        }
        all.finish();
        sb.append("\nالإجمالي\n");
        sb.append(",,عدد الأوردرات,").append(all.n).append(",,,,,,,,,,\n");
        sb.append(",,المبيعات المطبوعة,").append(n(all.sales)).append(",,,,,,,,,,\n");
        sb.append(",,بروموكود (يتسوّى مع المطعم),").append(n(all.discount)).append(",,,,,,,,,,\n");
        sb.append(",,التوصيل,").append(n(all.fee)).append(",,,,,,,,,,\n");
        sb.append(",,الفيزا,").append(n(all.visa)).append(",,,,,,,,,,\n");
        sb.append(",,الكاش في إيدك,").append(n(all.cash)).append(",,,,,,,,,,\n");
        sb.append(",,المطلوب للمطعم,").append(n(all.net)).append(",,,,,,,,,,\n");

        sb.append("\nالتقفيلات\n");
        sb.append("التاريخ,وقت القفل,عدد الأوردرات,المبيعات,الخصم,التوصيل,الفيزا,الكاش,الصافي,المطلوب للمطعم,التسمية\n");
        List<Db.Closing> closings = db.allClosings();
        for (Db.Closing k : closings) {
            sb.append(k.day).append(',');
            sb.append(q(Shift.time(k.at))).append(',');
            sb.append(k.n).append(',');
            sb.append(n(k.sales)).append(',');
            sb.append(n(k.discount)).append(',');
            sb.append(n(k.fee)).append(',');
            sb.append(n(k.visa)).append(',');
            sb.append(n(k.cash)).append(',');
            sb.append(n(k.net)).append(',');
            sb.append(n(k.net)).append(',');
            sb.append(q(k.label)).append('\n');
        }
        if (closings.isEmpty()) {
            sb.append(",,,,,,,,,,\n");
        }
        return sb.toString();
    }

    /** Stores safety copies in app-private internal storage only (never shared external storage). */
    static void backup(Context c) {
        try {
            File dir = new File(c.getFilesDir(), "backups");
            if (!dir.exists() && !dir.mkdirs()) {
                return;
            }
            java.text.SimpleDateFormat stamp = new java.text.SimpleDateFormat("HHmmss", java.util.Locale.US);
            stamp.setTimeZone(Shift.TZ);
            String baseName = "backup-" + Shift.today() + "-" + stamp.format(new java.util.Date());
            File tmp = new File(dir, baseName + ".tmp");
            File file = new File(dir, baseName + ".csv");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(BOM);
                out.write(csv(c).getBytes("UTF-8"));
                out.getFD().sync();
            }
            if (!tmp.renameTo(file)) {
                tmp.delete();
                return;
            }
            // Remove any legacy unencrypted backups previously placed in shared app-external storage.
            cleanupLegacyExternalBackups(c);
            File[] all = dir.listFiles();
            if (all != null && all.length > KEEP) {
                Arrays.sort(all, new Comparator<File>() {
                    @Override
                    public int compare(File x, File y) {
                        return Long.valueOf(x.lastModified()).compareTo(y.lastModified());
                    }
                });
                for (int i = 0; i < all.length - KEEP; i++) {
                    all[i].delete();
                }
            }
        } catch (Exception ignored) {
            // A copy that fails never blocks the closing itself.
        }
    }

    private static void cleanupLegacyExternalBackups(Context c) {
        try {
            File ext = c.getExternalFilesDir("backups");
            if (ext == null || !ext.exists()) {
                return;
            }
            File[] old = ext.listFiles();
            if (old != null) {
                for (File f : old) {
                    if (f.isFile() && f.getName().endsWith(".csv")) {
                        f.delete();
                    }
                }
            }
            ext.delete();
        } catch (Throwable ignored) {
        }
    }
}
