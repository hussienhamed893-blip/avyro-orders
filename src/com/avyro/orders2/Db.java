package com.avyro.orders2;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Active data lives in shifts, orders, closings, and edits. A shift is a stretch of work; every
 * order belongs to one shift, and a closing is a snapshot of a shift's numbers. Nothing is ever
 * deleted by a closing, so an order can never be lost: the home screen simply shows the shift that
 * is open now. Legacy tables (trips, places, work_shifts) stay in the schema so existing databases
 * open cleanly without migration risk.
 */
final class Db extends SQLiteOpenHelper {

    static final int SHOP_B = 0;
    static final int SHOP_Z = 1;
    static final int NEW = 0;
    static final int REVIEW = 1;

    /** The names he chose for the two restaurants, spelled the same everywhere. */
    static String name(int shop) {
        return shop == SHOP_Z ? "The Bun" : "Benino";
    }

    static final class ShiftRow {
        long id;
        String day = "";
        long started;
        long closed;
        long keep;
        long paidB;
        long paidZ;

        boolean paid(int shop) {
            return (shop == SHOP_Z ? paidZ : paidB) > 0;
        }
    }

    static final class Order {
        long id;
        long shift;
        int shop;
        String invoice = "";
        double total;
        double fee;
        int zone;
        boolean visa;
        long ts;
        int state;
        String day = "";
        long shiftStart;
    }

    static final class Totals {
        int n;
        double sales;
        double fee;
        double visa;
        double net;
        double cash;

        void add(Order o) {
            n++;
            sales += o.total;
            fee += o.fee;
            if (o.visa) {
                visa += o.total;
            }
        }

        void finish() {
            sales = r2(sales);
            fee = r2(fee);
            visa = r2(visa);
            net = r2(sales - fee);
            cash = r2(net - visa);
        }
    }

    static final class Closing {
        long id;
        long shift;
        String day = "";
        long at;
        int n;
        double sales;
        double fee;
        double visa;
        double cash;
        double net;
        String label = "";
    }

    private static Db one;

    static synchronized Db get(Context c) {
        if (one == null) {
            one = new Db(c.getApplicationContext());
        }
        return one;
    }

    private Db(Context c) {
        super(c, "orders2.db", null, 6);
    }

    @Override
    public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE shifts (id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL,"
                + " started INTEGER NOT NULL, closed INTEGER NOT NULL DEFAULT 0,"
                + " keepalive INTEGER NOT NULL DEFAULT 0,"
                + " paid_b INTEGER NOT NULL DEFAULT 0, paid_z INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE TABLE orders (id INTEGER PRIMARY KEY AUTOINCREMENT, shift INTEGER NOT NULL,"
                + " shop INTEGER NOT NULL, invoice TEXT NOT NULL, total REAL NOT NULL DEFAULT 0,"
                + " fee REAL NOT NULL DEFAULT 0, zone INTEGER NOT NULL DEFAULT 0,"
                + " visa INTEGER NOT NULL DEFAULT 0, ts INTEGER NOT NULL,"
                + " state INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE INDEX orders_shift ON orders(shift)");
        d.execSQL("CREATE INDEX orders_invoice ON orders(shop, invoice)");
        d.execSQL("CREATE TABLE trips (id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER NOT NULL,"
                + " lat REAL NOT NULL, lon REAL NOT NULL, acc REAL NOT NULL DEFAULT 0,"
                + " spd REAL NOT NULL DEFAULT 0)");
        d.execSQL("CREATE INDEX trips_ts ON trips(ts)");
        d.execSQL(TRIP_DAYS);
        d.execSQL("CREATE TABLE edits (id INTEGER PRIMARY KEY AUTOINCREMENT, ord INTEGER NOT NULL,"
                + " at INTEGER NOT NULL, text TEXT NOT NULL)");
        d.execSQL("CREATE INDEX edits_ord ON edits(ord)");
        d.execSQL(PLACES);
        d.execSQL(WORK_SHIFTS);
        d.execSQL("CREATE TABLE closings (id INTEGER PRIMARY KEY AUTOINCREMENT, shift INTEGER NOT NULL,"
                + " day TEXT NOT NULL, at INTEGER NOT NULL, n INTEGER NOT NULL DEFAULT 0,"
                + " sales REAL NOT NULL DEFAULT 0, fee REAL NOT NULL DEFAULT 0,"
                + " visa REAL NOT NULL DEFAULT 0, cash REAL NOT NULL DEFAULT 0,"
                + " net REAL NOT NULL DEFAULT 0, label TEXT NOT NULL DEFAULT '')");
    }

    @Override
    public void onUpgrade(SQLiteDatabase d, int a, int b) {
        if (a < 2) {
            d.execSQL("ALTER TABLE shifts ADD COLUMN paid_b INTEGER NOT NULL DEFAULT 0");
            d.execSQL("ALTER TABLE shifts ADD COLUMN paid_z INTEGER NOT NULL DEFAULT 0");
        }
        if (a < 3) {
            d.execSQL("CREATE TABLE IF NOT EXISTS edits (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " ord INTEGER NOT NULL, at INTEGER NOT NULL, text TEXT NOT NULL)");
            d.execSQL("CREATE INDEX IF NOT EXISTS edits_ord ON edits(ord)");
        }
        if (a < 4) {
            d.execSQL("CREATE TABLE IF NOT EXISTS trips (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " ts INTEGER NOT NULL, lat REAL NOT NULL, lon REAL NOT NULL,"
                    + " acc REAL NOT NULL DEFAULT 0, spd REAL NOT NULL DEFAULT 0)");
            d.execSQL("CREATE INDEX IF NOT EXISTS trips_ts ON trips(ts)");
        }
        if (a < 5) {
            d.execSQL(PLACES);
            d.execSQL(WORK_SHIFTS);
        }
        if (a < 6) {
            try {
                d.execSQL("ALTER TABLE trips ADD COLUMN spd REAL NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
                // Column already exists if created at v4+ above.
            }
            d.execSQL(TRIP_DAYS);
        }
    }

    private static final String TRIP_DAYS = "CREATE TABLE IF NOT EXISTS trip_days ("
            + "day TEXT PRIMARY KEY, km REAL NOT NULL DEFAULT 0,"
            + " max_spd REAL NOT NULL DEFAULT 0, max_ts INTEGER NOT NULL DEFAULT 0,"
            + " min_spd REAL NOT NULL DEFAULT 0, avg_spd REAL NOT NULL DEFAULT 0,"
            + " move_ms INTEGER NOT NULL DEFAULT 0, stop_ms INTEGER NOT NULL DEFAULT 0)";
    private static final String PLACES = "CREATE TABLE IF NOT EXISTS places ("
            + "id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL,"
            + " lat REAL NOT NULL, lon REAL NOT NULL, radius REAL NOT NULL DEFAULT 0.15)";
    private static final String WORK_SHIFTS = "CREATE TABLE IF NOT EXISTS work_shifts ("
            + "id INTEGER PRIMARY KEY AUTOINCREMENT, started INTEGER NOT NULL, ended INTEGER NOT NULL)";

    static double r2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    /** A number the way a person writes it: 120, not 120.0. */
    static String num(double v) {
        double r = r2(v);
        if (r == Math.rint(r)) {
            return String.valueOf((long) r);
        }
        return String.valueOf(r);
    }

    // ---- shifts ----

    ShiftRow openShift() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, day, started, closed, keepalive, paid_b, paid_z FROM shifts"
                        + " WHERE closed = 0"
                        + " ORDER BY id DESC LIMIT 1", null);
        ShiftRow s = c.moveToFirst() ? shift(c) : null;
        c.close();
        return s;
    }

    private static ShiftRow shift(Cursor c) {
        ShiftRow s = new ShiftRow();
        s.id = c.getLong(0);
        s.day = c.getString(1);
        s.started = c.getLong(2);
        s.closed = c.getLong(3);
        s.keep = c.getLong(4);
        s.paidB = c.getLong(5);
        s.paidZ = c.getLong(6);
        return s;
    }

    ShiftRow shift(long id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, day, started, closed, keepalive, paid_b, paid_z FROM shifts WHERE id = ?", new String[]{String.valueOf(id)});
        ShiftRow s = c.moveToFirst() ? shift(c) : null;
        c.close();
        return s;
    }

    long startShift() {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("day", Shift.dayOf(now));
        v.put("started", now);
        v.put("closed", 0);
        v.put("keepalive", 0);
        v.put("paid_b", 0);
        v.put("paid_z", 0);
        return getWritableDatabase().insert("shifts", null, v);
    }

    /** An order is never refused: if no shift is open, one starts with it. */
    long ensureShift() {
        ShiftRow s = openShift();
        return s != null ? s.id : startShift();
    }

    void setPaid(long shiftId, int shop, boolean paid) {
        ContentValues v = new ContentValues();
        v.put(shop == SHOP_Z ? "paid_z" : "paid_b", paid ? System.currentTimeMillis() : 0);
        getWritableDatabase().update("shifts", v, "id = ?", new String[]{String.valueOf(shiftId)});
    }

    /** Marks the shift as still active so the idle banner and auto-close timer reset. */
    void keepAlive(long shiftId) {
        ContentValues v = new ContentValues();
        v.put("keepalive", System.currentTimeMillis());
        getWritableDatabase().update("shifts", v, "id = ?", new String[]{String.valueOf(shiftId)});
    }

    /** The closing row and the closed flag land together or not at all. */
    void closeShift(long shiftId, Totals t, String label) {
        SQLiteDatabase d = getWritableDatabase();
        long now = System.currentTimeMillis();
        d.beginTransaction();
        try {
            closeShiftInside(d, shiftId, t, label, now);
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    private void closeShiftInside(SQLiteDatabase d, long shiftId, Totals t, String label, long now) {
        if (t != null && t.n > 0) {
            ContentValues v = new ContentValues();
            v.put("shift", shiftId);
            ShiftRow s = shift(shiftId);
            v.put("day", s == null ? Shift.today() : s.day);
            v.put("at", now);
            v.put("n", t.n);
            v.put("sales", t.sales);
            v.put("fee", t.fee);
            v.put("visa", t.visa);
            v.put("cash", t.cash);
            v.put("net", t.net);
            v.put("label", label == null ? "" : label);
            d.insert("closings", null, v);
        }
        ContentValues u = new ContentValues();
        u.put("closed", now);
        d.update("shifts", u, "id = ?", new String[]{String.valueOf(shiftId)});
    }

    // ---- orders ----

    long addOrder(long shiftId, int shop, String invoice, double total, double fee, int zone, boolean visa, long ts, int state) {
        ContentValues v = new ContentValues();
        v.put("shift", shiftId);
        v.put("shop", shop);
        v.put("invoice", invoice);
        v.put("total", r2(total));
        v.put("fee", r2(fee));
        v.put("zone", zone);
        v.put("visa", visa ? 1 : 0);
        v.put("ts", ts);
        v.put("state", state);
        return getWritableDatabase().insert("orders", null, v);
    }

    private static final String COLS =
            "o.id, o.shift, o.shop, o.invoice, o.total, o.fee, o.zone, o.visa, o.ts, o.state,"
                    + " s.day, s.started";

    private static Order order(Cursor c) {
        Order o = new Order();
        o.id = c.getLong(0);
        o.shift = c.getLong(1);
        o.shop = c.getInt(2);
        o.invoice = c.getString(3);
        o.total = c.getDouble(4);
        o.fee = c.getDouble(5);
        o.zone = c.getInt(6);
        o.visa = c.getInt(7) == 1;
        o.ts = c.getLong(8);
        o.state = c.getInt(9);
        o.day = c.getString(10);
        o.shiftStart = c.getLong(11);
        return o;
    }

    Order order(long id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + COLS + " FROM orders o JOIN shifts s ON s.id = o.shift WHERE o.id = ?", new String[]{String.valueOf(id)});
        Order o = c.moveToFirst() ? order(c) : null;
        c.close();
        return o;
    }

    List<Order> ordersOfShift(long shiftId, int state) {
        List<Order> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + COLS + " FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE o.shift = ? AND o.state = ? ORDER BY o.ts ASC, o.id ASC", new String[]{String.valueOf(shiftId), String.valueOf(state)});
        while (c.moveToNext()) {
            out.add(order(c));
        }
        c.close();
        return out;
    }

    List<Order> ordersOfDay(String day) {
        List<Order> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + COLS + " FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE s.day = ? AND o.state = ? ORDER BY o.ts ASC, o.id ASC", new String[]{day, String.valueOf(NEW)});
        while (c.moveToNext()) {
            out.add(order(c));
        }
        c.close();
        return out;
    }

    List<Order> allOrders() {
        List<Order> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + COLS + " FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE o.state = ? ORDER BY o.ts ASC, o.id ASC", new String[]{String.valueOf(NEW)});
        while (c.moveToNext()) {
            out.add(order(c));
        }
        c.close();
        return out;
    }

    List<Order> pending() {
        List<Order> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + COLS + " FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE o.state = ? ORDER BY o.ts DESC", new String[]{String.valueOf(REVIEW)});
        while (c.moveToNext()) {
            out.add(order(c));
        }
        c.close();
        return out;
    }

    /** Only the orders waiting in one shift, so an old one can never block a new closing. */
    int pendingCount(long shiftId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM orders WHERE state = ? AND shift = ?",
                new String[]{String.valueOf(REVIEW), String.valueOf(shiftId)});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    int pendingCount() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM orders WHERE state = ?", new String[]{String.valueOf(REVIEW)});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    boolean updateOrder(long id, int shop, String invoice, double total, double fee, int zone,
                        boolean visa) {
        Order before = order(id);
        if (before == null) {
            return false;
        }
        ContentValues v = new ContentValues();
        v.put("shop", shop);
        v.put("invoice", invoice);
        v.put("total", r2(total));
        v.put("fee", r2(fee));
        v.put("zone", zone);
        v.put("visa", visa ? 1 : 0);
        int rows = getWritableDatabase().update("orders", v, "id = ?",
                new String[]{String.valueOf(id)});
        if (rows <= 0) {
            return false;
        }
        String changes = changes(before, shop, invoice, total, fee, zone, visa);
        if (changes.length() > 0) {
            logEdit(id, changes);
        }
        syncClosing(before.shift);
        return true;
    }

    private static String changes(Order before, int shop, String invoice, double total, double fee,
                                  int zone, boolean visa) {
        StringBuilder sb = new StringBuilder();
        add(sb, "المطعم", name(before.shop), name(shop));
        add(sb, "رقم الأوردر", before.invoice, invoice);
        add(sb, "الإجمالي", num(before.total) + " ج.م", num(total) + " ج.م");
        add(sb, "التوصيل", num(before.fee) + " ج.م", num(fee) + " ج.م");
        add(sb, "المنطقة", before.zone > 0 ? before.zone + "" : "بدون",
                zone > 0 ? zone + "" : "بدون");
        add(sb, "الدفع", before.visa ? "فيزا" : "كاش", visa ? "فيزا" : "كاش");
        return sb.toString();
    }

    private static void add(StringBuilder sb, String field, String from, String to) {
        if (from.equals(to)) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(" • ");
        }
        sb.append(field).append(": ").append(from).append(" ← ").append(to);
    }

    /** Finds an order by its number in the recent past. */
    List<Order> search(String invoice) {
        List<Order> out = new ArrayList<>();
        if (invoice == null || invoice.trim().length() == 0) {
            return out;
        }
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + COLS + " FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE o.invoice LIKE ? ORDER BY o.ts DESC LIMIT 60", new String[]{"%" + invoice.trim() + "%"});
        while (c.moveToNext()) {
            out.add(order(c));
        }
        c.close();
        return out;
    }

    /** A closing keeps the numbers it was saved with; an edit afterwards moves them with it. */
    void syncClosing(long shiftId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM closings WHERE shift = ?", new String[]{String.valueOf(shiftId)});
        boolean exists = c.moveToFirst() && c.getInt(0) > 0;
        c.close();
        if (!exists) {
            return;
        }
        Totals t = totalsOfShift(shiftId);
        ContentValues v = new ContentValues();
        v.put("n", t.n);
        v.put("sales", t.sales);
        v.put("fee", t.fee);
        v.put("visa", t.visa);
        v.put("cash", t.cash);
        v.put("net", t.net);
        getWritableDatabase().update("closings", v, "shift = ?", new String[]{String.valueOf(shiftId)});
    }

    void confirmOrder(long id) {
        Order o = order(id);
        ContentValues v = new ContentValues();
        v.put("state", NEW);
        getWritableDatabase().update("orders", v, "id = ?", new String[]{String.valueOf(id)});
        if (o != null) {
            syncClosing(o.shift);
        }
    }

    void deleteOrder(long id) {
        Order o = order(id);
        getWritableDatabase().delete("orders", "id = ?", new String[]{String.valueOf(id)});
        if (o != null) {
            syncClosing(o.shift);
        }
    }

    /**
     * Same shop and same order number on the same day: worth a second look, not a refusal.
     * Another day is another day, so its orders never make this one look repeated.
     */
    boolean looksDuplicate(int shop, String invoice, String day) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE o.shop = ? AND o.invoice = ? AND s.day = ?",
                new String[]{String.valueOf(shop), invoice, day});
        boolean dup = c.moveToFirst() && c.getInt(0) > 0;
        c.close();
        return dup;
    }

    /**
     * An order parked in «المراجعة» because its number only matched another day was never a
     * duplicate. This puts it back where it belongs and returns how many came back.
     */
    int releaseFalseDuplicates() {
        int released = 0;
        for (Order o : pending()) {
            if (duplicateInDay(o)) {
                continue;
            }
            confirmOrder(o.id);
            released++;
        }
        return released;
    }

    private boolean duplicateInDay(Order o) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE o.shop = ? AND o.invoice = ? AND s.day = ? AND o.id <> ?",
                new String[]{String.valueOf(o.shop), o.invoice, o.day, String.valueOf(o.id)});
        boolean dup = c.moveToFirst() && c.getInt(0) > 0;
        c.close();
        return dup;
    }

    long lastOrderTs(long shiftId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MAX(ts) FROM orders WHERE shift = ? AND state = ?", new String[]{String.valueOf(shiftId), String.valueOf(NEW)});
        long v = c.moveToFirst() ? c.getLong(0) : 0;
        c.close();
        return v;
    }

    // ---- totals ----

    Totals totalsOfShift(long shiftId) {
        Totals t = new Totals();
        for (Order o : ordersOfShift(shiftId, NEW)) {
            t.add(o);
        }
        t.finish();
        return t;
    }

    Totals totalsOfDay(String day) {
        Totals t = new Totals();
        for (Order o : ordersOfDay(day)) {
            t.add(o);
        }
        t.finish();
        return t;
    }

    static final class Compare {
        int nNow;
        int nThen;
        double now;
        double then;
        String thenDay = "";
    }

    Compare todayVsLastWeek() {
        Compare c = new Compare();
        String today = Shift.today();
        c.thenDay = Shift.minusDays(today, 7);
        Totals a = totalsOfDay(today);
        Totals b = totalsOfDay(c.thenDay);
        c.nNow = a.n;
        c.now = a.net;
        c.nThen = b.n;
        c.then = b.net;
        return c;
    }

    // ---- GPS trips, speed stats, saved places, and summaries ----

    static final double MIN_MOVE_KMH = 5.0;
    private static final long MAX_GAP_MS = 180000L; // Ignore >3min gaps when splitting moving/stopped time.

    static final class Point {
        long ts;
        double lat;
        double lon;
        float acc;
        double spd; // km/h
    }

    static final class Place {
        long id;
        String name = "";
        double lat;
        double lon;
        double radius; // km
    }

    static final class TripStats {
        String day = "";
        double km;
        double maxSpd;
        long maxTs;
        double minMovingSpd;
        double avgMovingSpd;
        long moveMs;
        long stopMs;
    }

    static final class PlaceWait {
        long placeId;
        String name = "";
        long waitMs;
    }

    void addPoint(long ts, double lat, double lon, float acc, double spdKmh) {
        ContentValues v = new ContentValues();
        v.put("ts", ts);
        v.put("lat", lat);
        v.put("lon", lon);
        v.put("acc", acc);
        v.put("spd", Math.max(0, spdKmh));
        getWritableDatabase().insert("trips", null, v);
    }

    Point lastPoint() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT ts, lat, lon, acc, spd FROM trips ORDER BY ts DESC LIMIT 1", null);
        Point p = c.moveToFirst() ? point(c) : null;
        c.close();
        return p;
    }

    private static Point point(Cursor c) {
        Point p = new Point();
        p.ts = c.getLong(0);
        p.lat = c.getDouble(1);
        p.lon = c.getDouble(2);
        p.acc = c.getFloat(3);
        p.spd = c.getDouble(4);
        return p;
    }

    List<Point> pointsOn(String day) {
        return pointsBetween(Shift.dayStart(day), Shift.dayEnd(day));
    }

    List<Point> pointsBetween(long from, long to) {
        List<Point> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT ts, lat, lon, acc, spd FROM trips WHERE ts >= ? AND ts <= ? ORDER BY ts ASC",
                new String[]{String.valueOf(from), String.valueOf(to)});
        while (c.moveToNext()) {
            out.add(point(c));
        }
        c.close();
        return out;
    }

    /** Recent points capped for smooth heatmap rendering. */
    List<Point> heatPoints(int daysBack, int maxPoints) {
        String today = Shift.today();
        long from = Shift.dayStart(Shift.minusDays(today, Math.max(0, daysBack - 1)));
        List<Point> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT ts, lat, lon, acc, spd FROM trips WHERE ts >= ? ORDER BY ts DESC LIMIT ?",
                new String[]{String.valueOf(from), String.valueOf(Math.max(100, maxPoints))});
        while (c.moveToNext()) {
            out.add(point(c));
        }
        c.close();
        return out;
    }

    /** Computes distance, max/min-moving/avg speeds, and moving vs stopped time for a day. */
    TripStats tripStatsOn(String day) {
        List<Point> pts = pointsOn(day);
        if (!pts.isEmpty()) {
            return computeStats(day, pts);
        }
        TripStats saved = savedTripDay(day);
        return saved != null ? saved : new TripStats();
    }

    private TripStats computeStats(String day, List<Point> pts) {
        TripStats s = new TripStats();
        s.day = day;
        double minMove = Double.MAX_VALUE;
        double spdSum = 0;
        int spdCount = 0;

        for (int i = 0; i < pts.size(); i++) {
            Point cur = pts.get(i);
            double curSpd = cur.spd;
            if (i > 0) {
                Point prev = pts.get(i - 1);
                long dt = cur.ts - prev.ts;
                double dKm = Geo.km(prev.lat, prev.lon, cur.lat, cur.lon);
                if (dt > 0 && dt <= MAX_GAP_MS) {
                    double derived = dKm / (dt / 3600000.0);
                    if (derived <= 160.0) {
                        s.km += dKm;
                        if (curSpd <= 0.1 && dKm >= 0.015) {
                            curSpd = derived;
                        }
                    }
                    if (curSpd >= MIN_MOVE_KMH || dKm >= 0.025) {
                        s.moveMs += dt;
                    } else {
                        s.stopMs += dt;
                    }
                } else if (dt > MAX_GAP_MS && dKm <= 1.0 && dt <= 900000L) {
                    // Parked/stopped cleanly between GPS sleep gaps up to 15 min
                    s.stopMs += dt;
                }
            }
            if (curSpd > s.maxSpd && curSpd <= 160.0) {
                s.maxSpd = curSpd;
                s.maxTs = cur.ts;
            }
            if (curSpd >= MIN_MOVE_KMH && curSpd <= 160.0) {
                if (curSpd < minMove) {
                    minMove = curSpd;
                }
                spdSum += curSpd;
                spdCount++;
            }
        }
        s.km = r2(s.km);
        s.maxSpd = r2(s.maxSpd);
        s.minMovingSpd = minMove < Double.MAX_VALUE ? r2(minMove) : 0;
        s.avgMovingSpd = spdCount > 0 ? r2(spdSum / spdCount) : 0;
        return s;
    }

    private TripStats savedTripDay(String day) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT day, km, max_spd, max_ts, min_spd, avg_spd, move_ms, stop_ms"
                        + " FROM trip_days WHERE day = ?",
                new String[]{day});
        TripStats s = null;
        if (c.moveToFirst()) {
            s = new TripStats();
            s.day = c.getString(0);
            s.km = c.getDouble(1);
            s.maxSpd = c.getDouble(2);
            s.maxTs = c.getLong(3);
            s.minMovingSpd = c.getDouble(4);
            s.avgMovingSpd = c.getDouble(5);
            s.moveMs = c.getLong(6);
            s.stopMs = c.getLong(7);
        }
        c.close();
        return s;
    }

    void saveTripDay(TripStats s) {
        if (s == null || s.day == null || s.day.length() == 0) {
            return;
        }
        ContentValues v = new ContentValues();
        v.put("day", s.day);
        v.put("km", r2(s.km));
        v.put("max_spd", r2(s.maxSpd));
        v.put("max_ts", s.maxTs);
        v.put("min_spd", r2(s.minMovingSpd));
        v.put("avg_spd", r2(s.avgMovingSpd));
        v.put("move_ms", s.moveMs);
        v.put("stop_ms", s.stopMs);
        getWritableDatabase().insertWithOnConflict("trip_days", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Summarizes and deletes raw GPS points older than keepDays while preserving daily km forever. */
    void pruneOldPoints(int keepDays) {
        String cutoffDay = Shift.minusDays(Shift.today(), Math.max(7, keepDays));
        long cutoffTs = Shift.dayStart(cutoffDay);
        Set<String> oldDays = new HashSet<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT ts FROM trips WHERE ts < ? ORDER BY ts ASC",
                new String[]{String.valueOf(cutoffTs)});
        while (c.moveToNext()) {
            oldDays.add(Shift.dayOf(c.getLong(0)));
        }
        c.close();
        for (String day : oldDays) {
            List<Point> pts = pointsOn(day);
            if (!pts.isEmpty()) {
                saveTripDay(computeStats(day, pts));
            }
        }
        if (!oldDays.isEmpty()) {
            getWritableDatabase().delete("trips", "ts < ?", new String[]{String.valueOf(cutoffTs)});
        }
    }

    /** Syncs today's summary row so oil counter and monthly/calendar queries stay accurate. */
    void syncTodayTripSummary() {
        String today = Shift.today();
        List<Point> pts = pointsOn(today);
        if (!pts.isEmpty()) {
            saveTripDay(computeStats(today, pts));
        }
    }

    /** All-time total km across saved trip_days plus live today points (never drops on prune). */
    double totalKmAllTime() {
        syncTodayTripSummary();
        Cursor c = getReadableDatabase().rawQuery("SELECT SUM(km) FROM trip_days", null);
        double total = c.moveToFirst() ? c.getDouble(0) : 0;
        c.close();
        return r2(total);
    }

    /** day -> km map for one month ("yyyy-MM") used by CalendarActivity. */
    Map<String, Double> kmMapForMonth(String prefix) {
        syncTodayTripSummary();
        Map<String, Double> out = new LinkedHashMap<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT day, km FROM trip_days WHERE day LIKE ? AND km > 0",
                new String[]{prefix + "%"});
        while (c.moveToNext()) {
            out.put(c.getString(0), r2(c.getDouble(1)));
        }
        c.close();
        return out;
    }

    /** Summary km and max speed across a date range [fromDay, toDay]. */
    TripStats tripRangeStats(String fromDay, String toDay) {
        syncTodayTripSummary();
        TripStats s = new TripStats();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(km), MAX(max_spd), SUM(move_ms), SUM(stop_ms), AVG(NULLIF(avg_spd, 0))"
                        + " FROM trip_days WHERE day >= ? AND day <= ?",
                new String[]{fromDay, toDay});
        if (c.moveToFirst()) {
            s.km = r2(c.getDouble(0));
            s.maxSpd = r2(c.getDouble(1));
            s.moveMs = c.getLong(2);
            s.stopMs = c.getLong(3);
            s.avgMovingSpd = r2(c.getDouble(4));
        }
        c.close();
        return s;
    }

    /** Best distance day in a month prefix ("yyyy-MM"). */
    TripStats bestKmDay(String prefix) {
        syncTodayTripSummary();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT day, km, max_spd, max_ts, min_spd, avg_spd, move_ms, stop_ms"
                        + " FROM trip_days WHERE day LIKE ? AND km > 0 ORDER BY km DESC LIMIT 1",
                new String[]{prefix + "%"});
        TripStats s = null;
        if (c.moveToFirst()) {
            s = new TripStats();
            s.day = c.getString(0);
            s.km = c.getDouble(1);
            s.maxSpd = c.getDouble(2);
            s.maxTs = c.getLong(3);
            s.minMovingSpd = c.getDouble(4);
            s.avgMovingSpd = c.getDouble(5);
            s.moveMs = c.getLong(6);
            s.stopMs = c.getLong(7);
        }
        c.close();
        return s;
    }

    // ---- Saved places & waiting time ----

    List<Place> places() {
        List<Place> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, name, lat, lon, radius FROM places ORDER BY id ASC", null);
        while (c.moveToNext()) {
            Place p = new Place();
            p.id = c.getLong(0);
            p.name = c.getString(1);
            p.lat = c.getDouble(2);
            p.lon = c.getDouble(3);
            p.radius = c.getDouble(4);
            out.add(p);
        }
        c.close();
        return out;
    }

    long addPlace(String name, double lat, double lon, double radiusKm) {
        ContentValues v = new ContentValues();
        v.put("name", name.trim());
        v.put("lat", lat);
        v.put("lon", lon);
        v.put("radius", Math.max(0.05, radiusKm));
        return getWritableDatabase().insert("places", null, v);
    }

    void deletePlace(long id) {
        getWritableDatabase().delete("places", "id = ?", new String[]{String.valueOf(id)});
    }

    Place placeNear(double lat, double lon) {
        Place best = null;
        double bestKm = 0;
        for (Place p : places()) {
            double km = Geo.km(lat, lon, p.lat, p.lon);
            if (km <= p.radius && (best == null || km < bestKm)) {
                best = p;
                bestKm = km;
            }
        }
        return best;
    }

    /** Calculates total waiting time spent inside each saved place during one day. */
    List<PlaceWait> waitsOn(String day) {
        List<Place> allPlaces = places();
        List<PlaceWait> out = new ArrayList<>();
        if (allPlaces.isEmpty()) {
            return out;
        }
        List<Point> pts = pointsOn(day);
        if (pts.size() < 2) {
            return out;
        }
        Map<Long, PlaceWait> map = new LinkedHashMap<>();
        for (Place p : allPlaces) {
            PlaceWait pw = new PlaceWait();
            pw.placeId = p.id;
            pw.name = p.name;
            map.put(p.id, pw);
        }
        for (int i = 1; i < pts.size(); i++) {
            Point prev = pts.get(i - 1);
            Point cur = pts.get(i);
            long dt = cur.ts - prev.ts;
            if (dt <= 0 || dt > 1200000L) { // cap individual sleep gap at 20 min
                continue;
            }
            Place at = placeNear(prev.lat, prev.lon, allPlaces);
            if (at != null) {
                Place next = placeNear(cur.lat, cur.lon, allPlaces);
                if (next != null && next.id == at.id) {
                    PlaceWait pw = map.get(at.id);
                    if (pw != null) {
                        pw.waitMs += dt;
                    }
                }
            }
        }
        for (PlaceWait pw : map.values()) {
            if (pw.waitMs >= 60000L) { // show waits >= 1 min
                out.add(pw);
            }
        }
        return out;
    }

    private static Place placeNear(double lat, double lon, List<Place> places) {
        Place best = null;
        double bestKm = 0;
        for (Place p : places) {
            double km = Geo.km(lat, lon, p.lat, p.lon);
            if (km <= p.radius && (best == null || km < bestKm)) {
                best = p;
                bestKm = km;
            }
        }
        return best;
    }

    static final class Edit {
        long at;
        String text = "";
    }

    void logEdit(long orderId, String text) {
        ContentValues v = new ContentValues();
        v.put("ord", orderId);
        v.put("at", System.currentTimeMillis());
        v.put("text", text);
        getWritableDatabase().insert("edits", null, v);
    }

    List<Edit> editsOf(long orderId) {
        List<Edit> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT at, text FROM edits WHERE ord = ? ORDER BY at DESC",
                new String[]{String.valueOf(orderId)});
        while (c.moveToNext()) {
            Edit e = new Edit();
            e.at = c.getLong(0);
            e.text = c.getString(1);
            out.add(e);
        }
        c.close();
        return out;
    }

    /** Puts a deleted order back exactly as it was, and keeps the closing in step. */
    long restoreOrder(Order o) {
        ContentValues v = new ContentValues();
        v.put("shift", o.shift);
        v.put("shop", o.shop);
        v.put("invoice", o.invoice);
        v.put("total", o.total);
        v.put("fee", o.fee);
        v.put("zone", o.zone);
        v.put("visa", o.visa ? 1 : 0);
        v.put("ts", o.ts);
        v.put("state", o.state);
        long id = getWritableDatabase().insert("orders", null, v);
        if (id > 0) {
            syncClosing(o.shift);
        }
        return id;
    }

    static final class Month {
        int n;
        double sales;
        double fee;
        double net;
        String bestDay = "";
        double bestTotal;
        int bestCount;
    }

    /** One month of work: how much, how many, and the day that carried it. */
    Month monthStats(String prefix) {
        Month m = new Month();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT s.day, COUNT(o.id), SUM(o.total), SUM(o.fee) FROM orders o"
                        + " JOIN shifts s ON s.id = o.shift WHERE s.day LIKE ? AND o.state = ?"
                        + " GROUP BY s.day", new String[]{prefix + "%", String.valueOf(NEW)});
        while (c.moveToNext()) {
            String day = c.getString(0);
            int n = c.getInt(1);
            double total = c.getDouble(2);
            m.n += n;
            m.sales += total;
            m.fee += c.getDouble(3);
            if (total > m.bestTotal) {
                m.bestTotal = total;
                m.bestCount = n;
                m.bestDay = day;
            }
        }
        c.close();
        m.sales = r2(m.sales);
        m.fee = r2(m.fee);
        m.net = r2(m.sales - m.fee);
        m.bestTotal = r2(m.bestTotal);
        return m;
    }

    // ---- closings ----

    private static Closing closing(Cursor c) {
        Closing k = new Closing();
        k.id = c.getLong(0);
        k.shift = c.getLong(1);
        k.day = c.getString(2);
        k.at = c.getLong(3);
        k.n = c.getInt(4);
        k.sales = c.getDouble(5);
        k.fee = c.getDouble(6);
        k.visa = c.getDouble(7);
        k.cash = c.getDouble(8);
        k.net = c.getDouble(9);
        k.label = c.getString(10);
        return k;
    }

    private static final String CLOSING_COLS =
            "id, shift, day, at, n, sales, fee, visa, cash, net, label";

    List<Closing> closingsOfDay(String day) {
        List<Closing> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + CLOSING_COLS + " FROM closings WHERE day = ? ORDER BY at ASC", new String[]{day});
        while (c.moveToNext()) {
            out.add(closing(c));
        }
        c.close();
        return out;
    }

    List<Closing> allClosings() {
        List<Closing> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + CLOSING_COLS + " FROM closings ORDER BY at ASC", null);
        while (c.moveToNext()) {
            out.add(closing(c));
        }
        c.close();
        return out;
    }

    Closing lastClosing() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + CLOSING_COLS + " FROM closings ORDER BY at DESC LIMIT 1", null);
        Closing k = c.moveToFirst() ? closing(c) : null;
        c.close();
        return k;
    }

    // ---- calendar ----

    /** day -> {orders, closedShift} for the month that starts with prefix «yyyy-MM». */
    Map<String, int[]> month(String prefix) {
        Map<String, int[]> out = new LinkedHashMap<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT s.day, COUNT(o.id) FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE s.day LIKE ? AND o.state = ? GROUP BY s.day", new String[]{prefix + "%", String.valueOf(NEW)});
        while (c.moveToNext()) {
            out.put(c.getString(0), new int[]{c.getInt(1), 0});
        }
        c.close();
        Cursor k = getReadableDatabase().rawQuery(
                "SELECT day, COUNT(*) FROM closings WHERE day LIKE ? GROUP BY day", new String[]{prefix + "%"});
        while (k.moveToNext()) {
            String day = k.getString(0);
            int[] v = out.get(day);
            if (v == null) {
                v = new int[]{0, 0};
                out.put(day, v);
            }
            v[1] = k.getInt(1);
        }
        k.close();
        return out;
    }

    List<String> days() {
        List<String> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT DISTINCT s.day FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE o.state = ? ORDER BY s.day DESC", new String[]{String.valueOf(NEW)});
        while (c.moveToNext()) {
            out.add(c.getString(0));
        }
        c.close();
        return out;
    }

    /** Consecutive days before today where the target was met. */
    int streak(int target) {
        String today = Shift.today();
        String earliest = Shift.minusDays(today, 90);
        Set<String> hit = new HashSet<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT s.day FROM orders o JOIN shifts s ON s.id = o.shift"
                        + " WHERE o.state = ? AND s.day >= ? AND s.day < ?"
                        + " GROUP BY s.day HAVING COUNT(o.id) >= ?",
                new String[]{String.valueOf(NEW), earliest, today, String.valueOf(target)});
        while (c.moveToNext()) {
            hit.add(c.getString(0));
        }
        c.close();
        int streak = 0;
        String day = today;
        for (int i = 0; i < 90; i++) {
            day = Shift.minusDays(day, 1);
            if (!hit.contains(day)) {
                break;
            }
            streak++;
        }
        return streak;
    }
}
