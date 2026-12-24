package com.avyro.orders2;

import java.util.Locale;

/** Distance, Web Mercator tile math, and speed/duration formatting helpers. */
final class Geo {

    private static final double EARTH_KM = 6371.0088;

    private Geo() {
    }

    static double km(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_KM * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }

    static double lonToWorldX(double lon, int zoom) {
        return (lon + 180.0) / 360.0 * (1 << zoom);
    }

    static double latToWorldY(double lat, int zoom) {
        double clamped = Math.max(-85.0511, Math.min(85.0511, lat));
        double rad = Math.toRadians(clamped);
        return (1.0 - Math.log(Math.tan(rad) + 1.0 / Math.cos(rad)) / Math.PI) / 2.0 * (1 << zoom);
    }

    static double worldXToLon(double x, int zoom) {
        return x / (1 << zoom) * 360.0 - 180.0;
    }

    static double worldYToLat(double y, int zoom) {
        double n = Math.PI - 2.0 * Math.PI * y / (1 << zoom);
        return Math.toDegrees(Math.atan(0.5 * (Math.exp(n) - Math.exp(-n))));
    }

    /** Formats distance cleanly: e.g. 12.4 كم */
    static String fmtKm(double km) {
        double v = Math.max(0, km);
        if (v >= 100) {
            return String.format(Locale.US, "%.0f كم", v);
        }
        return String.format(Locale.US, "%.1f كم", v);
    }

    static String fmtSpeed(double kmh) {
        return Math.round(Math.max(0, kmh)) + " كم/س";
    }

    /** Compact Arabic duration: e.g. 1س 25د or 38د */
    static String fmtDur(long ms) {
        long min = Math.max(0, ms / 60000L);
        long h = min / 60;
        long m = min % 60;
        if (h > 0 && m > 0) {
            return h + "س " + m + "د";
        }
        if (h > 0) {
            return h + "س";
        }
        return m + "د";
    }
}
