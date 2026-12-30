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

    static final class Shop {
        int id;
        String name = "";
        int colorIdx;
        int sortOrder;
        boolean active = true;
    }

    private static final Map<Integer, Shop> SHOP_MAP = new LinkedHashMap<>();
    private static List<Shop> SHOP_LIST = new ArrayList<>();

    static String name(int shop) {
        synchronized (SHOP_MAP) {
            Shop s = SHOP_MAP.get(shop);
            if (s != null && s.name != null && s.name.length() > 0) {
                return s.name;
            }
        }
        return shop == SHOP_Z ? "The Bun" : (shop == SHOP_B ? "Benino" : "مطعم " + (shop + 1));
    }

    static int colorIdx(int shop) {
        synchronized (SHOP_MAP) {
            Shop s = SHOP_MAP.get(shop);
            if (s != null) {
                return s.colorIdx;
            }
        }
        return shop == SHOP_Z ? 1 : (shop == SHOP_B ? 0 : Math.abs(shop));
    }

    static int shopOrder(int shop) {
        synchronized (SHOP_MAP) {
            Shop s = SHOP_MAP.get(shop);
            if (s != null) {
                return s.sortOrder;
            }
        }
        return 1000 + shop;
    }

    static final class Zone {
        int idx;
        String label = "";
        double fee;

        Zone(int idx, String label, double fee) {
            this.idx = idx;
            this.label = label == null ? "" : label.trim();
            this.fee = fee;
        }

        String chipText() {
            if (label.length() > 0) {
                return idx + " • " + label + " • " + Ui.money(fee);
            }
            return idx + " • " + Ui.money(fee);
        }
    }

    private static final Map<Integer, List<Zone>> ZONE_MAP = new LinkedHashMap<>();

    /** Returns formatted zone text for order cards (includes custom zone name when configured). */
    static String zoneDisplay(int shop, int zoneIdx) {
        if (zoneIdx <= 0) {
            return "";
        }
        synchronized (ZONE_MAP) {
            List<Zone> list = ZONE_MAP.get(shop);
            if (list != null) {
                for (Zone z : list) {
                    if (z.idx == zoneIdx && z.label.length() > 0) {
                        return "منطقة " + zoneIdx + " (" + z.label + ")";
                    }
                }
            }
        }
        return "منطقة " + zoneIdx;
    }

    static final class ShiftRow {
        long id;
        String day = "";
        long started;
        long closed;
        long keep;
        long paidB;
        long paidZ;
        final Set<Integer> paidShops = new HashSet<>();

        boolean paid(int shop) {
            if (paidShops.contains(shop)) {
                return true;
            }
            return (shop == SHOP_Z ? paidZ : (shop == SHOP_B ? paidB : 0)) > 0;
        }
    }

    static final class Order {
        long id;
        long shift;
        int shop;
        String invoice = "";
        double total;
        double discount;
        double fee;
        int zone;
        boolean visa;
        long ts;
        int state;
        String note = "";
        String day = "";
        long shiftStart;

        double payable() {
            return r2(Math.max(0, total - discount));
        }
    }

    static final class Totals {
        int n;
        double sales;
        double discount;
        double fee;
        double visa;
        double net;
        double cash;

        void add(Order o) {
            n++;
            sales += o.total;
            discount += o.discount;
            fee += o.fee;
            if (o.visa) {
                visa += o.payable();
            }
        }

        void finish() {
            sales = r2(sales);
            discount = r2(discount);
            fee = r2(fee);
            net = r2(sales - fee);
            cash = r2(net - discount - visa);
        }
    }

    static final class Closing {
        long id;
        long shift;
        String day = "";
        long at;
        int n;
        double sales;
        double discount;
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
            one.ensureShopsReady();
        }
        return one;
    }

    private Db(Context c) {
        super(c, "orders2.db", null, 9);
    }

    @Override
    public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE shifts (id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL,"
                + " started INTEGER NOT NULL, closed INTEGER NOT NULL DEFAULT 0,"
                + " keepalive INTEGER NOT NULL DEFAULT 0,"
                + " paid_b INTEGER NOT NULL DEFAULT 0, paid_z INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE TABLE orders (id INTEGER PRIMARY KEY AUTOINCREMENT, shift INTEGER NOT NULL,"
                + " shop INTEGER NOT NULL, invoice TEXT NOT NULL, total REAL NOT NULL DEFAULT 0,"
                + " discount REAL NOT NULL DEFAULT 0, fee REAL NOT NULL DEFAULT 0,"
                + " zone INTEGER NOT NULL DEFAULT 0, visa INTEGER NOT NULL DEFAULT 0,"
                + " ts INTEGER NOT NULL, state INTEGER NOT NULL DEFAULT 0,"
                + " note TEXT NOT NULL DEFAULT '')");
        d.execSQL("CREATE INDEX orders_shift ON orders(shift)");
        d.execSQL("CREATE INDEX orders_invoice ON orders(shop, invoice)");
        d.execSQL("CREATE TABLE trips (id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER NOT NULL,"
                + " lat REAL NOT NULL, lon REAL NOT NULL, acc REAL NOT NULL DEFAULT 0)");
        d.execSQL("CREATE INDEX trips_ts ON trips(ts)");
        d.execSQL("CREATE TABLE edits (id INTEGER PRIMARY KEY AUTOINCREMENT, ord INTEGER NOT NULL,"
                + " at INTEGER NOT NULL, text TEXT NOT NULL)");
        d.execSQL("CREATE INDEX edits_ord ON edits(ord)");
        d.execSQL(PLACES);
        d.execSQL(WORK_SHIFTS);
        d.execSQL("CREATE TABLE closings (id INTEGER PRIMARY KEY AUTOINCREMENT, shift INTEGER NOT NULL,"
                + " day TEXT NOT NULL, at INTEGER NOT NULL, n INTEGER NOT NULL DEFAULT 0,"
                + " sales REAL NOT NULL DEFAULT 0, discount REAL NOT NULL DEFAULT 0,"
                + " fee REAL NOT NULL DEFAULT 0, visa REAL NOT NULL DEFAULT 0,"
                + " cash REAL NOT NULL DEFAULT 0, net REAL NOT NULL DEFAULT 0,"
                + " label TEXT NOT NULL DEFAULT '')");
        ensureShopsTables(d);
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
                    + " acc REAL NOT NULL DEFAULT 0)");
            d.execSQL("CREATE INDEX IF NOT EXISTS trips_ts ON trips(ts)");
        }
        if (a < 5) {
            d.execSQL(PLACES);
            d.execSQL(WORK_SHIFTS);
        }
        if (a < 7) {
            safeExec(d, "ALTER TABLE orders ADD COLUMN discount REAL NOT NULL DEFAULT 0");
            safeExec(d, "ALTER TABLE orders ADD COLUMN note TEXT NOT NULL DEFAULT ''");
            safeExec(d, "ALTER TABLE closings ADD COLUMN discount REAL NOT NULL DEFAULT 0");
        }
        if (a < 9) {
            ensureShopsTables(d);
        }
    }

    private static void ensureShopsTables(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE IF NOT EXISTS shops ("
                + "id INTEGER PRIMARY KEY, name TEXT NOT NULL,"
                + " color_idx INTEGER NOT NULL DEFAULT 0,"
                + " sort_order INTEGER NOT NULL DEFAULT 0,"
                + " active INTEGER NOT NULL DEFAULT 1)");
        d.execSQL("CREATE TABLE IF NOT EXISTS shift_paid ("
                + "shift INTEGER NOT NULL, shop INTEGER NOT NULL,"
                + " paid_at INTEGER NOT NULL DEFAULT 0,"
                + " PRIMARY KEY (shift, shop))");
        d.execSQL("CREATE TABLE IF NOT EXISTS shop_zones ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " shop INTEGER NOT NULL, idx INTEGER NOT NULL,"
                + " label TEXT NOT NULL DEFAULT '',"
                + " fee REAL NOT NULL DEFAULT 0)");
        d.execSQL("CREATE INDEX IF NOT EXISTS shop_zones_shop ON shop_zones(shop)");
        safeExec(d, "INSERT OR IGNORE INTO shops (id, name, color_idx, sort_order, active) VALUES (0, 'Benino', 0, 0, 1)");
        safeExec(d, "INSERT OR IGNORE INTO shops (id, name, color_idx, sort_order, active) VALUES (1, 'The Bun', 1, 1, 1)");
    }

    private void ensureShopsReady() {
        SQLiteDatabase d = getWritableDatabase();
        ensureShopsTables(d);
        reloadShops(d);
        reloadZones(d);
    }

    private static void reloadZones(SQLiteDatabase d) {
        Map<Integer, List<Zone>> map = new LinkedHashMap<>();
        Cursor c = d.rawQuery(
                "SELECT shop, idx, label, fee FROM shop_zones ORDER BY shop ASC, idx ASC, id ASC", null);
        while (c.moveToNext()) {
            int shopId = c.getInt(0);
            List<Zone> list = map.get(shopId);
            if (list == null) {
                list = new ArrayList<>();
                map.put(shopId, list);
            }
            list.add(new Zone(c.getInt(1), c.getString(2), c.getDouble(3)));
        }
        c.close();
        synchronized (ZONE_MAP) {
            ZONE_MAP.clear();
            ZONE_MAP.putAll(map);
        }
    }

    boolean hasCustomZones(int shopId) {
        synchronized (ZONE_MAP) {
            List<Zone> list = ZONE_MAP.get(shopId);
            return list != null && !list.isEmpty();
        }
    }

    List<Zone> zonesOfShop(Context c, int shopId) {
        List<Zone> out = new ArrayList<>();
        synchronized (ZONE_MAP) {
            List<Zone> list = ZONE_MAP.get(shopId);
            if (list != null && !list.isEmpty()) {
                for (Zone z : list) {
                    out.add(new Zone(z.idx, z.label, z.fee));
                }
                return out;
            }
        }
        double[] def = Prefs.zones(c);
        for (int i = 0; i < def.length; i++) {
            out.add(new Zone(i + 1, "", def[i]));
        }
        return out;
    }

    void saveZonesOfShop(int shopId, List<Zone> zones) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            d.delete("shop_zones", "shop = ?", new String[]{String.valueOf(shopId)});
            for (int i = 0; i < zones.size(); i++) {
                Zone z = zones.get(i);
                ContentValues v = new ContentValues();
                v.put("shop", shopId);
                v.put("idx", i + 1);
                v.put("label", z.label == null ? "" : z.label.trim());
                v.put("fee", Math.max(0, r2(z.fee)));
                d.insert("shop_zones", null, v);
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        reloadZones(d);
    }

    void copyZones(Context c, int fromShopId, int toShopId) {
        List<Zone> src = zonesOfShop(c, fromShopId);
        saveZonesOfShop(toShopId, src);
    }

    private static void reloadShops(SQLiteDatabase d) {
        List<Shop> list = new ArrayList<>();
        Map<Integer, Shop> map = new LinkedHashMap<>();
        Cursor c = d.rawQuery(
                "SELECT id, name, color_idx, sort_order, active FROM shops ORDER BY sort_order ASC, id ASC", null);
        while (c.moveToNext()) {
            Shop s = new Shop();
            s.id = c.getInt(0);
            s.name = c.getString(1);
            s.colorIdx = c.getInt(2);
            s.sortOrder = c.getInt(3);
            s.active = c.getInt(4) != 0;
            list.add(s);
            map.put(s.id, s);
        }
        c.close();
        synchronized (SHOP_MAP) {
            SHOP_MAP.clear();
            SHOP_MAP.putAll(map);
            SHOP_LIST = list;
        }
    }

    List<Shop> allShops() {
        synchronized (SHOP_MAP) {
            return new ArrayList<>(SHOP_LIST);
        }
    }

    List<Shop> activeShops() {
        List<Shop> out = new ArrayList<>();
        synchronized (SHOP_MAP) {
            for (Shop s : SHOP_LIST) {
                if (s.active) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    int firstActiveShopId() {
        synchronized (SHOP_MAP) {
            for (Shop s : SHOP_LIST) {
                if (s.active) {
                    return s.id;
                }
            }
        }
        return SHOP_B;
    }

    boolean isShopActive(int id) {
        synchronized (SHOP_MAP) {
            Shop s = SHOP_MAP.get(id);
            return s != null && s.active;
        }
    }

    int addShop(String name, int colorIdx) {
        SQLiteDatabase d = getWritableDatabase();
        int nextId = 0;
        int nextSort = 0;
        Cursor c = d.rawQuery("SELECT COALESCE(MAX(id), -1), COALESCE(MAX(sort_order), -1) FROM shops", null);
        if (c.moveToFirst()) {
            nextId = c.getInt(0) + 1;
            nextSort = c.getInt(1) + 1;
        }
        c.close();
        ContentValues v = new ContentValues();
        v.put("id", nextId);
        v.put("name", name.trim());
        v.put("color_idx", colorIdx);
        v.put("sort_order", nextSort);
        v.put("active", 1);
        d.insert("shops", null, v);
        reloadShops(d);
        return nextId;
    }

    void updateShop(int id, String name, int colorIdx) {
        SQLiteDatabase d = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("name", name.trim());
        v.put("color_idx", colorIdx);
        d.update("shops", v, "id = ?", new String[]{String.valueOf(id)});
        reloadShops(d);
    }

    void setShopActive(int id, boolean active) {
        SQLiteDatabase d = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("active", active ? 1 : 0);
        d.update("shops", v, "id = ?", new String[]{String.valueOf(id)});
        reloadShops(d);
    }

    int countOrdersOfShop(int id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM orders WHERE shop = ?", new String[]{String.valueOf(id)});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    void deleteShopPermanent(int id) {
        SQLiteDatabase d = getWritableDatabase();
        d.delete("shop_zones", "shop = ?", new String[]{String.valueOf(id)});
        d.delete("shops", "id = ?", new String[]{String.valueOf(id)});
        reloadShops(d);
        reloadZones(d);
    }

    private static void safeExec(SQLiteDatabase d, String sql) {
        try {
            d.execSQL(sql);
        } catch (Throwable ignored) {
            // Column already exists
        }
    }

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
        if (s != null) {
            loadPaidShops(s);
        }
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

    private void loadPaidShops(ShiftRow s) {
        if (s.paidB > 0) {
            s.paidShops.add(SHOP_B);
        }
        if (s.paidZ > 0) {
            s.paidShops.add(SHOP_Z);
        }
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT shop, paid_at FROM shift_paid WHERE shift = ?",
                new String[]{String.valueOf(s.id)});
        while (c.moveToNext()) {
            int shopId = c.getInt(0);
            if (c.getLong(1) > 0) {
                s.paidShops.add(shopId);
            } else {
                s.paidShops.remove(shopId);
            }
        }
        c.close();
    }

    ShiftRow shift(long id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, day, started, closed, keepalive, paid_b, paid_z FROM shifts WHERE id = ?", new String[]{String.valueOf(id)});
        ShiftRow s = c.moveToFirst() ? shift(c) : null;
        c.close();
        if (s != null) {
            loadPaidShops(s);
        }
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
        long ts = paid ? System.currentTimeMillis() : 0;
        SQLiteDatabase d = getWritableDatabase();
        ContentValues pv = new ContentValues();
        pv.put("shift", shiftId);
        pv.put("shop", shop);
        pv.put("paid_at", ts);
        d.insertWithOnConflict("shift_paid", null, pv, SQLiteDatabase.CONFLICT_REPLACE);
        if (shop == SHOP_B || shop == SHOP_Z) {
            ContentValues v = new ContentValues();
            v.put(shop == SHOP_Z ? "paid_z" : "paid_b", ts);
            d.update("shifts", v, "id = ?", new String[]{String.valueOf(shiftId)});
        }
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
            v.put("discount", t.discount);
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

    long addOrder(long shiftId, int shop, String invoice, double total, double discount, double fee,
                  int zone, boolean visa, long ts, int state, String note) {
        ContentValues v = new ContentValues();
        v.put("shift", shiftId);
        v.put("shop", shop);
        v.put("invoice", invoice);
        v.put("total", r2(total));
        v.put("discount", r2(Math.max(0, Math.min(total, discount))));
        v.put("fee", r2(fee));
        v.put("zone", zone);
        v.put("visa", visa ? 1 : 0);
        v.put("ts", ts);
        v.put("state", state);
        v.put("note", note == null ? "" : note.trim());
        return getWritableDatabase().insert("orders", null, v);
    }

    private static final String COLS =
            "o.id, o.shift, o.shop, o.invoice, o.total, o.discount, o.fee, o.zone, o.visa, o.ts, o.state, o.note,"
                    + " s.day, s.started";

    private static Order order(Cursor c) {
        Order o = new Order();
        o.id = c.getLong(0);
        o.shift = c.getLong(1);
        o.shop = c.getInt(2);
        o.invoice = c.getString(3);
        o.total = c.getDouble(4);
        o.discount = c.getDouble(5);
        o.fee = c.getDouble(6);
        o.zone = c.getInt(7);
        o.visa = c.getInt(8) == 1;
        o.ts = c.getLong(9);
        o.state = c.getInt(10);
        String nt = c.getString(11);
        o.note = nt == null ? "" : nt;
        o.day = c.getString(12);
        o.shiftStart = c.getLong(13);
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

    boolean updateOrder(long id, int shop, String invoice, double total, double discount, double fee,
                        int zone, boolean visa, String note) {
        Order before = order(id);
        if (before == null) {
            return false;
        }
        double disc = r2(Math.max(0, Math.min(total, discount)));
        String cleanNote = note == null ? "" : note.trim();
        ContentValues v = new ContentValues();
        v.put("shop", shop);
        v.put("invoice", invoice);
        v.put("total", r2(total));
        v.put("discount", disc);
        v.put("fee", r2(fee));
        v.put("zone", zone);
        v.put("visa", visa ? 1 : 0);
        v.put("note", cleanNote);
        int rows = getWritableDatabase().update("orders", v, "id = ?",
                new String[]{String.valueOf(id)});
        if (rows <= 0) {
            return false;
        }
        String changes = changes(before, shop, invoice, total, disc, fee, zone, visa, cleanNote);
        if (changes.length() > 0) {
            logEdit(id, changes);
        }
        syncClosing(before.shift);
        return true;
    }

    private static String changes(Order before, int shop, String invoice, double total, double discount,
                                  double fee, int zone, boolean visa, String note) {
        StringBuilder sb = new StringBuilder();
        add(sb, "المطعم", name(before.shop), name(shop));
        add(sb, "رقم الأوردر", before.invoice, invoice);
        add(sb, "الإجمالي", num(before.total) + " ج.م", num(total) + " ج.م");
        add(sb, "الخصم", num(before.discount) + " ج.م", num(discount) + " ج.م");
        add(sb, "التوصيل", num(before.fee) + " ج.م", num(fee) + " ج.م");
        add(sb, "المنطقة", before.zone > 0 ? before.zone + "" : "بدون",
                zone > 0 ? zone + "" : "بدون");
        add(sb, "الدفع", before.visa ? "فيزا" : "كاش", visa ? "فيزا" : "كاش");
        add(sb, "ملاحظة", before.note.length() == 0 ? "بدون" : before.note,
                note.length() == 0 ? "بدون" : note);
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
        v.put("discount", t.discount);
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
        v.put("discount", o.discount);
        v.put("fee", o.fee);
        v.put("zone", o.zone);
        v.put("visa", o.visa ? 1 : 0);
        v.put("ts", o.ts);
        v.put("state", o.state);
        v.put("note", o.note == null ? "" : o.note);
        long id = getWritableDatabase().insert("orders", null, v);
        if (id > 0) {
            syncClosing(o.shift);
        }
        return id;
    }

    static final class Month {
        int n;
        double sales;
        double discount;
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
                "SELECT s.day, COUNT(o.id), SUM(o.total), SUM(o.discount), SUM(o.fee) FROM orders o"
                        + " JOIN shifts s ON s.id = o.shift WHERE s.day LIKE ? AND o.state = ?"
                        + " GROUP BY s.day", new String[]{prefix + "%", String.valueOf(NEW)});
        while (c.moveToNext()) {
            String day = c.getString(0);
            int n = c.getInt(1);
            double total = c.getDouble(2);
            double disc = c.getDouble(3);
            double fee = c.getDouble(4);
            m.n += n;
            m.sales += total;
            m.discount += disc;
            m.fee += fee;
            double payable = Math.max(0, total - disc);
            if (total > m.bestTotal) {
                m.bestTotal = total;
                m.bestCount = n;
                m.bestDay = day;
            }
        }
        c.close();
        m.sales = r2(m.sales);
        m.discount = r2(m.discount);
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
        k.discount = c.getDouble(6);
        k.fee = c.getDouble(7);
        k.visa = c.getDouble(8);
        k.cash = c.getDouble(9);
        k.net = c.getDouble(10);
        k.label = c.getString(11);
        return k;
    }

    private static final String CLOSING_COLS =
            "id, shift, day, at, n, sales, discount, fee, visa, cash, net, label";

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
