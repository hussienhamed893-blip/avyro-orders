package com.avyro.orders2;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Dates and times, always Cairo time, always the same formats. */
final class Shift {

    static final TimeZone TZ = TimeZone.getTimeZone("Africa/Cairo");
    private static final Locale AR = new Locale("ar", "EG");

    private Shift() {
    }

    private static SimpleDateFormat f(String pattern, Locale l) {
        SimpleDateFormat s = new SimpleDateFormat(pattern, l);
        s.setTimeZone(TZ);
        return s;
    }

    static String dayOf(long ms) {
        return f("yyyy-MM-dd", Locale.US).format(new Date(ms));
    }

    static String today() {
        return dayOf(System.currentTimeMillis());
    }

    static boolean isValidDay(String day) {
        if (day == null || !day.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return false;
        }
        try {
            SimpleDateFormat s = f("yyyy-MM-dd", Locale.US);
            s.setLenient(false);
            s.parse(day);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static Date parse(String day) {
        if (day == null) {
            return new Date();
        }
        try {
            SimpleDateFormat s = f("yyyy-MM-dd", Locale.US);
            s.setLenient(false);
            return s.parse(day);
        } catch (Exception e) {
            return new Date();
        }
    }

    /** «الجمعة 18 ديسمبر» */
    static String label(String day) {
        return f("EEEE d MMMM", AR).format(parse(day));
    }

    static String weekday(String day) {
        return f("EEEE", AR).format(parse(day));
    }

    static String monthTitle(int year, int month) {
        Calendar c = Calendar.getInstance(TZ, AR);
        c.clear();
        c.set(year, month - 1, 1);
        return f("MMMM yyyy", AR).format(c.getTime());
    }

    /** «6:20 م» */
    static String time(long ms) {
        if (ms <= 0) {
            return "";
        }
        int h;
        try {
            h = Integer.parseInt(f("H", Locale.US).format(new Date(ms)));
        } catch (Exception e) {
            h = 0;
        }
        return f("h:mm", Locale.US).format(new Date(ms)) + (h < 12 ? " ص" : " م");
    }

    static String dayKey(int year, int month, int day) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day);
    }

    static long dayStart(String day) {
        Calendar c = Calendar.getInstance(TZ);
        c.setTime(parse(day));
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static long dayEnd(String day) {
        Calendar c = Calendar.getInstance(TZ);
        c.setTime(parse(day));
        c.set(Calendar.HOUR_OF_DAY, 23);
        c.set(Calendar.MINUTE, 59);
        c.set(Calendar.SECOND, 59);
        c.set(Calendar.MILLISECOND, 999);
        return c.getTimeInMillis();
    }

    static String minusDays(String day, int n) {
        Calendar c = Calendar.getInstance(TZ);
        c.setTime(parse(day));
        c.add(Calendar.DAY_OF_MONTH, -n);
        return dayOf(c.getTimeInMillis());
    }

    static int[] now() {
        Calendar c = Calendar.getInstance(TZ, AR);
        return new int[]{c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1};
    }

    /** 0 = Saturday … 6 = Friday, the way a week reads here. */
    static int weekColumn(int year, int month, int day) {
        Calendar c = Calendar.getInstance(TZ);
        c.clear();
        c.set(year, month - 1, day);
        return c.get(Calendar.DAY_OF_WEEK) % 7;
    }

    static int daysInMonth(int year, int month) {
        Calendar c = Calendar.getInstance(TZ);
        c.clear();
        c.set(year, month - 1, 1);
        return c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }
}
