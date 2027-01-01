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
                    double val = Double.parseDouble(parts[i].trim());
                    out[i] = (!Double.isNaN(val) && !Double.isInfinite(val) && val >= 0 && val <= 100000)
                            ? val : ZONES[i];
                } catch (Exception e) {
                    out[i] = ZONES[i];
                }
            }
        }
        return out;
    }

    static int target(Context c) {
        int t = p(c).getInt("target", 30);
        return Math.max(1, Math.min(1000, t));
    }

    static void setTarget(Context c, int t) {
        p(c).edit().putInt("target", Math.max(1, Math.min(1000, t))).apply();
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

    /** "indigo" (default), "oled", "amber", or "light". Legacy "dark" maps to "indigo". */
    static String theme(Context c) {
        String t = p(c).getString("theme", "indigo");
        if ("oled".equals(t) || "amber".equals(t) || "light".equals(t) || "indigo".equals(t)) {
            return t;
        }
        return "indigo";
    }

    static void setTheme(Context c, String mode) {
        String clean = ("oled".equals(mode) || "amber".equals(mode) || "light".equals(mode))
                ? mode : "indigo";
        p(c).edit().putString("theme", clean).apply();
    }
}
