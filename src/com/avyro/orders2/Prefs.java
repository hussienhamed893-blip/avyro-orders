package com.avyro.orders2;

import android.content.Context;
import android.content.SharedPreferences;

/** The few settings the app keeps: delivery prices, the daily target, the counts toggle. */
final class Prefs {

    static final double[] ZONES = {20, 22, 25, 27, 32, 45, 60, 65, 75, 80, 95, 105, 125};

    private Prefs() {
    }

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("app", Context.MODE_PRIVATE);
    }

    static double[] zones(Context c) {
        double[] out = ZONES.clone();
        String raw = p(c).getString("zones", "");
        if (raw != null && raw.length() > 0) {
            String[] parts = raw.split(",");
            for (int i = 0; i < out.length && i < parts.length; i++) {
                try {
                    out[i] = Double.parseDouble(parts[i].trim());
                } catch (Exception e) {
                    out[i] = ZONES[i];
                }
            }
        }
        return out;
    }

    static void setZones(Context c, double[] z) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < z.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(Db.num(Math.max(0, z[i])));
        }
        p(c).edit().putString("zones", sb.toString()).apply();
    }

    static int target(Context c) {
        return p(c).getInt("target", 30);
    }

    static void setTarget(Context c, int t) {
        p(c).edit().putInt("target", Math.max(1, t)).apply();
    }

    static boolean counts(Context c) {
        return p(c).getBoolean("counts", false);
    }

    static void setCounts(Context c, boolean on) {
        p(c).edit().putBoolean("counts", on).apply();
    }

    /** The restaurant last selected in the order form, used as the default next time. */
    static int shop(Context c) {
        return p(c).getInt("shop", Db.SHOP_B);
    }

    static void setShop(Context c, int shop) {
        p(c).edit().putInt("shop", shop).apply();
    }

    /** "dark" = Obsidian Calm (default), "light" = Daylight high-contrast. */
    static String theme(Context c) {
        return p(c).getString("theme", "dark");
    }

    static void setTheme(Context c, String mode) {
        p(c).edit().putString("theme", "light".equals(mode) ? "light" : "dark").apply();
    }

    static boolean autoTrack(Context c) {
        return p(c).getBoolean("auto_track", true);
    }

    static void setAutoTrack(Context c, boolean on) {
        p(c).edit().putBoolean("auto_track", on).apply();
    }

    static boolean trackingActive(Context c) {
        return p(c).getBoolean("tracking_active", false);
    }

    static void setTrackingActive(Context c, boolean on) {
        p(c).edit().putBoolean("tracking_active", on).apply();
    }

    static double fuelKmPerLiter(Context c) {
        return Double.longBitsToDouble(p(c).getLong("fuel_kml", Double.doubleToLongBits(35.0)));
    }

    static void setFuelKmPerLiter(Context c, double v) {
        p(c).edit().putLong("fuel_kml", Double.doubleToLongBits(Math.max(1.0, v))).apply();
    }

    static double fuelPrice(Context c) {
        return Double.longBitsToDouble(p(c).getLong("fuel_price", Double.doubleToLongBits(15.25)));
    }

    static void setFuelPrice(Context c, double v) {
        p(c).edit().putLong("fuel_price", Double.doubleToLongBits(Math.max(0.0, v))).apply();
    }

    /** Oil change counter only (user request #14). */
    static double oilIntervalKm(Context c) {
        return Double.longBitsToDouble(p(c).getLong("oil_interval", Double.doubleToLongBits(1000.0)));
    }

    static void setOilIntervalKm(Context c, double v) {
        p(c).edit().putLong("oil_interval", Double.doubleToLongBits(Math.max(50.0, v))).apply();
    }

    static double oilStartTotalKm(Context c) {
        return Double.longBitsToDouble(p(c).getLong("oil_start_km", Double.doubleToLongBits(0.0)));
    }

    static void setOilStartTotalKm(Context c, double totalKm) {
        p(c).edit().putLong("oil_start_km", Double.doubleToLongBits(Math.max(0.0, totalKm))).apply();
    }

    static boolean oilEnabled(Context c) {
        return p(c).getBoolean("oil_enabled", true);
    }

    static void setOilEnabled(Context c, boolean on) {
        p(c).edit().putBoolean("oil_enabled", on).apply();
    }

    static int pruneDays(Context c) {
        return p(c).getInt("prune_days", 60);
    }

    static void setPruneDays(Context c, int days) {
        p(c).edit().putInt("prune_days", Math.max(7, days)).apply();
    }

    static double lastMapLat(Context c) {
        return Double.longBitsToDouble(p(c).getLong("map_lat", Double.doubleToLongBits(30.0444)));
    }

    static double lastMapLon(Context c) {
        return Double.longBitsToDouble(p(c).getLong("map_lon", Double.doubleToLongBits(31.2357)));
    }

    static void setLastMapCenter(Context c, double lat, double lon) {
        p(c).edit()
                .putLong("map_lat", Double.doubleToLongBits(lat))
                .putLong("map_lon", Double.doubleToLongBits(lon))
                .apply();
    }
}
