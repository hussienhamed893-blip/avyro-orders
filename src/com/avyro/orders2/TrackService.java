package com.avyro.orders2;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;

/**
 * Battery-friendly foreground GPS tracker. Keeps all points locally on the phone, filters GPS
 * drift/jumps, updates a quiet persistent notification, and lets the user stop anytime.
 */
public class TrackService extends Service implements LocationListener {

    private static final String CHANNEL = "track_live";
    private static final int NOTIF_ID = 4041;
    private static final String ACTION_STOP = "com.avyro.orders2.STOP_TRACK";

    static volatile boolean running;
    static volatile double liveSpeedKmh;
    static volatile double liveLat;
    static volatile double liveLon;
    static volatile long lastFixTs;

    private LocationManager lm;
    private Db db;
    private Db.Point lastSaved;
    private long lastNotifTs;
    private String lastDay = "";
    private double todayKm;

    static boolean hasLocationPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    static void start(Context c) {
        if (!hasLocationPermission(c)) {
            return;
        }
        try {
            Intent i = new Intent(c, TrackService.class);
            c.startForegroundService(i);
        } catch (Throwable ignored) {
            // Avoid crashing if background launch is restricted by OS policy.
        }
    }

    static void stop(Context c) {
        try {
            c.stopService(new Intent(c, TrackService.class));
        } catch (Throwable ignored) {
            // Already stopped.
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        db = Db.get(this);
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        lastSaved = db.lastPoint();
        lastDay = Shift.today();
        todayKm = db.tripStatsOn(lastDay).km;
        ensureChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!hasLocationPermission(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            Notification n = buildNotification("جاري البحث عن إشارة GPS…");
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            } else {
                startForeground(NOTIF_ID, n);
            }
        } catch (Throwable e) {
            stopSelf();
            return START_NOT_STICKY;
        }
        running = true;
        Prefs.setTrackingActive(this, true);
        startUpdates();
        return START_STICKY;
    }

    private void startUpdates() {
        if (lm == null || !hasLocationPermission(this)) {
            return;
        }
        try {
            lm.removeUpdates(this);
            // Battery-saving GPS sampling: 5s / 15m when moving.
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000L, 15f, this);
            } else if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 15000L, 40f, this);
            }
        } catch (SecurityException ignored) {
            stopSelf();
        } catch (Throwable ignored) {
            // Provider unavailable.
        }
    }

    @Override
    public void onLocationChanged(Location loc) {
        if (loc == null) {
            return;
        }
        // Smart GPS filter (#4): drop weak indoor fixes / network jumps.
        float acc = loc.hasAccuracy() ? loc.getAccuracy() : 999f;
        if (acc <= 0f || acc > 35f) {
            return;
        }
        long ts = loc.getTime() > 0 ? loc.getTime() : System.currentTimeMillis();
        double lat = loc.getLatitude();
        double lon = loc.getLongitude();

        String today = Shift.today();
        if (!today.equals(lastDay)) {
            db.syncTodayTripSummary();
            lastDay = today;
            todayKm = db.tripStatsOn(today).km;
        }

        double speedKmh = 0;
        if (loc.hasSpeed() && loc.getSpeed() >= 0f) {
            speedKmh = loc.getSpeed() * 3.6;
        }

        boolean shouldSave = true;
        double stepKm = 0;
        if (lastSaved != null) {
            long dt = ts - lastSaved.ts;
            if (dt < 2000L) {
                return;
            }
            stepKm = Geo.km(lastSaved.lat, lastSaved.lon, lat, lon);
            double derivedKmh = stepKm / (dt / 3600000.0);
            if (derivedKmh > 160.0) {
                // Impossible GPS jump — ignore fix completely.
                return;
            }
            if (speedKmh <= 0.1 && stepKm >= 0.015) {
                speedKmh = derivedKmh;
            }
            float minMoveM = Math.max(12f, acc * 0.6f);
            if (stepKm * 1000.0 < minMoveM) {
                // Stationary drift: keep speed at 0, save a heartbeat point every 25s for wait-time accuracy.
                speedKmh = 0;
                stepKm = 0;
                shouldSave = dt >= 25000L;
            }
        }

        if (speedKmh > 160.0) {
            speedKmh = 0;
        }
        liveLat = lat;
        liveLon = lon;
        liveSpeedKmh = speedKmh < Db.MIN_MOVE_KMH ? 0 : Db.r2(speedKmh);
        lastFixTs = ts;
        Prefs.setLastMapCenter(this, lat, lon);

        if (shouldSave) {
            db.addPoint(ts, lat, lon, acc, speedKmh);
            if (lastSaved != null && Shift.dayOf(lastSaved.ts).equals(today) && stepKm > 0) {
                todayKm = Db.r2(todayKm + stepKm);
            }
            Db.Point p = new Db.Point();
            p.ts = ts;
            p.lat = lat;
            p.lon = lon;
            p.acc = acc;
            p.spd = speedKmh;
            lastSaved = p;
        }

        if (ts - lastNotifTs >= 4000L) {
            lastNotifTs = ts;
            updateNotification(lat, lon);
        }
    }

    private void updateNotification(double lat, double lon) {
        Db.Place place = db.placeNear(lat, lon);
        StringBuilder sb = new StringBuilder();
        sb.append(Geo.fmtKm(todayKm)).append(" • ").append(Geo.fmtSpeed(liveSpeedKmh));
        if (place != null) {
            sb.append(" • ").append(place.name);
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(NOTIF_ID, buildNotification(sb.toString()));
        }
    }

    private Notification buildNotification(String text) {
        Intent open = new Intent(this, TrackActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int pFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open, pFlags);

        Intent stop = new Intent(this, TrackService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stop, pFlags);

        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("تتبع المسار شغال")
                .setContentText(text)
                .setContentIntent(openPi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(
                        null, "إيقاف", stopPi).build());
        return b.build();
    }

    private void ensureChannel() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        NotificationChannel ch = new NotificationChannel(CHANNEL, "تتبع المسار",
                NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("إشعار بسيط أثناء تسجيل الكيلومترات والسرعة");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    @Override
    public void onDestroy() {
        running = false;
        liveSpeedKmh = 0;
        Prefs.setTrackingActive(this, false);
        try {
            if (lm != null) {
                lm.removeUpdates(this);
            }
        } catch (Throwable ignored) {
            // Nothing to release.
        }
        try {
            db.syncTodayTripSummary();
            db.pruneOldPoints(Prefs.pruneDays(this));
        } catch (Throwable ignored) {
            // Never crash on teardown.
        }
        super.onDestroy();
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }

    @Override
    public void onProviderEnabled(String provider) {
        startUpdates();
    }

    @Override
    public void onProviderDisabled(String provider) {
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
