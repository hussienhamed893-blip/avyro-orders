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

    /** "app" = the tone built into the app, "system" = the phone's own notification tone. */
    static String tone(Context c, int shop) {
        return p(c).getString(shop == Db.SHOP_Z ? "tone_z" : "tone_b", "app");
    }

    static void setTone(Context c, int shop, String which) {
        p(c).edit().putString(shop == Db.SHOP_Z ? "tone_z" : "tone_b", which).apply();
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
}
