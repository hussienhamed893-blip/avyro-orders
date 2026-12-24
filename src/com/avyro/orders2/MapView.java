package com.avyro.orders2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight Slippy Map view built purely on Android Canvas. Supports online + cached offline
 * OpenStreetMap tiles, dark-mode night tinting, pan & pinch zoom, speed-colored route polyline,
 * heatmap clusters, saved place pins, and live GPS dot.
 */
final class MapView extends View {

    private static final int TILE = 256;

    private double centerLat = 30.0444;
    private double centerLon = 31.2357;
    private int zoom = 14;
    private boolean offlineOnly;
    private boolean showRoute = true;
    private boolean showHeat;
    private boolean showPlaces = true;

    private List<Db.Point> route = new ArrayList<>();
    private List<Db.Point> heat = new ArrayList<>();
    private List<Db.Place> places = new ArrayList<>();
    private double liveLat;
    private double liveLon;
    private boolean hasLive;
    private boolean userPanned;
    private boolean autoCenteredOnce;

    private final Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint routePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint heatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint livePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect srcRect = new Rect(0, 0, TILE, TILE);
    private final Rect dstRect = new Rect();

    private final ScaleGestureDetector scaleDetector;
    private float lastTouchX;
    private float lastTouchY;
    private boolean dragging;

    private final Runnable invalidator = new Runnable() {
        @Override
        public void run() {
            invalidate();
        }
    };

    private final TileCache.OnTileReady onTile = new TileCache.OnTileReady() {
        @Override
        public void ready() {
            post(invalidator);
        }
    };

    MapView(Context c) {
        super(c);
        centerLat = Prefs.lastMapLat(c);
        centerLon = Prefs.lastMapLon(c);
        updateThemePaints();

        routePaint.setStyle(Paint.Style.STROKE);
        routePaint.setStrokeCap(Paint.Cap.ROUND);
        routePaint.setStrokeJoin(Paint.Join.ROUND);
        routePaint.setStrokeWidth(Ui.dp(4));

        heatPaint.setStyle(Paint.Style.FILL);
        pinPaint.setStyle(Paint.Style.FILL);
        labelBg.setStyle(Paint.Style.FILL);
        labelTxt.setTextSize(Ui.dp(10.5f));
        labelTxt.setTypeface(Ui.font(true));
        labelTxt.setTextAlign(Paint.Align.CENTER);

        scaleDetector = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private float acc = 1f;

            @Override
            public boolean onScale(ScaleGestureDetector d) {
                acc *= d.getScaleFactor();
                if (acc > 1.35f) {
                    setZoom(zoom + 1);
                    acc = 1f;
                } else if (acc < 0.72f) {
                    setZoom(zoom - 1);
                    acc = 1f;
                }
                return true;
            }
        });
    }

    void updateThemePaints() {
        if (Ui.isLight()) {
            tilePaint.setColorFilter(null);
        } else {
            // Subtle dark-mode inversion tint so OSM streets stay calm & easy on the eyes at night.
            ColorMatrix cm = new ColorMatrix(new float[]{
                    -0.78f, 0, 0, 0, 215,
                    0, -0.78f, 0, 0, 218,
                    0, 0, -0.72f, 0, 224,
                    0, 0, 0, 1, 0
            });
            tilePaint.setColorFilter(new ColorMatrixColorFilter(cm));
        }
        gridPaint.setColor(Ui.LINE);
        gridPaint.setStrokeWidth(1f);
        labelBg.setColor(Ui.CARD);
        labelTxt.setColor(Ui.INK);
    }

    void setCenter(double lat, double lon) {
        centerLat = Math.max(-85, Math.min(85, lat));
        centerLon = Math.max(-180, Math.min(180, lon));
        invalidate();
    }

    double getCenterLat() {
        return centerLat;
    }

    double getCenterLon() {
        return centerLon;
    }

    void setZoom(int z) {
        int nz = Math.max(10, Math.min(17, z));
        if (nz != zoom) {
            zoom = nz;
            invalidate();
        }
    }

    int getZoom() {
        return zoom;
    }

    void setOfflineOnly(boolean off) {
        offlineOnly = off;
        invalidate();
    }

    void setLayers(boolean routeOn, boolean heatOn, boolean placesOn) {
        showRoute = routeOn;
        showHeat = heatOn;
        showPlaces = placesOn;
        invalidate();
    }

    void setData(List<Db.Point> todayRoute, List<Db.Point> recentHeat, List<Db.Place> savedPlaces) {
        route = todayRoute != null ? todayRoute : new ArrayList<Db.Point>();
        heat = recentHeat != null ? recentHeat : new ArrayList<Db.Point>();
        places = savedPlaces != null ? savedPlaces : new ArrayList<Db.Place>();
        invalidate();
    }

    void setLive(double lat, double lon, boolean active) {
        liveLat = lat;
        liveLon = lon;
        boolean valid = (lat != 0 || lon != 0);
        hasLive = valid;
        if (valid && !userPanned && !autoCenteredOnce) {
            centerLat = lat;
            centerLon = lon;
            if (zoom < 15) zoom = 15;
            autoCenteredOnce = true;
        }
        invalidate();
    }

    boolean centerOnLive() {
        if (liveLat == 0 && liveLon == 0) {
            return false;
        }
        userPanned = false;
        autoCenteredOnce = true;
        centerLat = liveLat;
        centerLon = liveLon;
        zoom = 16;
        invalidate();
        return true;
    }

    void fitRouteOrCenter(double fallbackLat, double fallbackLon) {
        if (route.size() >= 2) {
            double minLat = 90, maxLat = -90, minLon = 180, maxLon = -180;
            for (Db.Point p : route) {
                minLat = Math.min(minLat, p.lat);
                maxLat = Math.max(maxLat, p.lat);
                minLon = Math.min(minLon, p.lon);
                maxLon = Math.max(maxLon, p.lon);
            }
            centerLat = (minLat + maxLat) / 2.0;
            centerLon = (minLon + maxLon) / 2.0;
            double span = Math.max(maxLat - minLat, maxLon - minLon);
            if (span > 0.12) zoom = 12;
            else if (span > 0.06) zoom = 13;
            else if (span > 0.03) zoom = 14;
            else zoom = 15;
        } else if (hasLive) {
            centerLat = liveLat;
            centerLon = liveLon;
            zoom = 15;
        } else {
            centerLat = fallbackLat;
            centerLon = fallbackLon;
        }
        invalidate();
    }

    private float tilePx() {
        return Math.round(TILE * Math.max(1f, getResources().getDisplayMetrics().density * 0.85f));
    }

    private float toScreenX(double lon, double cWorldX, float ts, float w) {
        return (float) (w / 2.0 + (Geo.lonToWorldX(lon, zoom) - cWorldX) * ts);
    }

    private float toScreenY(double lat, double cWorldY, float ts, float h) {
        return (float) (h / 2.0 + (Geo.latToWorldY(lat, zoom) - cWorldY) * ts);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        canvas.drawColor(Ui.PANEL);

        float ts = tilePx();
        double cWX = Geo.lonToWorldX(centerLon, zoom);
        double cWY = Geo.latToWorldY(centerLat, zoom);
        int maxTile = 1 << zoom;

        int minX = (int) Math.floor(cWX - (w / 2.0) / ts) - 1;
        int maxX = (int) Math.floor(cWX + (w / 2.0) / ts) + 1;
        int minY = (int) Math.floor(cWY - (h / 2.0) / ts) - 1;
        int maxY = (int) Math.floor(cWY + (h / 2.0) / ts) + 1;

        for (int tx = minX; tx <= maxX; tx++) {
            for (int ty = minY; ty <= maxY; ty++) {
                int wx = ((tx % maxTile) + maxTile) % maxTile;
                float left = (float) (w / 2.0 + (tx - cWX) * ts);
                float top = (float) (h / 2.0 + (ty - cWY) * ts);
                dstRect.set(Math.round(left), Math.round(top), Math.round(left + ts), Math.round(top + ts));
                Bitmap bmp = (ty >= 0 && ty < maxTile)
                        ? TileCache.get(getContext(), zoom, wx, ty, !offlineOnly, onTile)
                        : null;
                if (bmp != null) {
                    canvas.drawBitmap(bmp, srcRect, dstRect, tilePaint);
                } else {
                    canvas.drawRect(dstRect, gridPaint);
                }
            }
        }

        // Heatmap overlay (#13)
        if (showHeat && !heat.isEmpty()) {
            float rad = Ui.dp(zoom >= 15 ? 20 : (zoom >= 13 ? 14 : 10));
            heatPaint.setColor(Ui.isLight() ? 0x16EA580C : 0x1FF59E0B);
            int step = Math.max(1, heat.size() / 650);
            for (int i = 0; i < heat.size(); i += step) {
                Db.Point p = heat.get(i);
                float sx = toScreenX(p.lon, cWX, ts, w);
                float sy = toScreenY(p.lat, cWY, ts, h);
                if (sx >= -rad && sx <= w + rad && sy >= -rad && sy <= h + rad) {
                    canvas.drawCircle(sx, sy, rad, heatPaint);
                }
            }
        }

        // Speed-colored route polyline (#10)
        if (showRoute && route.size() >= 2) {
            for (int i = 1; i < route.size(); i++) {
                Db.Point a = route.get(i - 1);
                Db.Point b = route.get(i);
                if (b.ts - a.ts > 300000L) {
                    continue; // don't connect across big GPS sleep gaps
                }
                float ax = toScreenX(a.lon, cWX, ts, w);
                float ay = toScreenY(a.lat, cWY, ts, h);
                float bx = toScreenX(b.lon, cWX, ts, w);
                float by = toScreenY(b.lat, cWY, ts, h);
                routePaint.setColor(speedColor(b.spd));
                canvas.drawLine(ax, ay, bx, by, routePaint);
            }
            Db.Point first = route.get(0);
            livePaint.setStyle(Paint.Style.FILL);
            livePaint.setColor(Ui.GREEN);
            canvas.drawCircle(toScreenX(first.lon, cWX, ts, w),
                    toScreenY(first.lat, cWY, ts, h), Ui.dp(5), livePaint);
        }

        // Saved place pins (#11)
        if (showPlaces && !places.isEmpty()) {
            for (Db.Place pl : places) {
                float px = toScreenX(pl.lon, cWX, ts, w);
                float py = toScreenY(pl.lat, cWY, ts, h);
                if (px < -60 || px > w + 60 || py < -60 || py > h + 60) {
                    continue;
                }
                pinPaint.setColor(0x289E8CFA);
                canvas.drawCircle(px, py, Ui.dp(15), pinPaint);
                pinPaint.setColor(Ui.PURPLE);
                canvas.drawCircle(px, py, Ui.dp(6), pinPaint);
                pinPaint.setColor(Color.WHITE);
                canvas.drawCircle(px, py, Ui.dp(2.5f), pinPaint);

                float tw = labelTxt.measureText(pl.name) + Ui.dp(12);
                float th = Ui.dp(19);
                RectF r = new RectF(px - tw / 2f, py - Ui.dp(29), px + tw / 2f, py - Ui.dp(29) + th);
                canvas.drawRoundRect(r, Ui.dp(7), Ui.dp(7), labelBg);
                canvas.drawText(pl.name, px, r.centerY() + Ui.dp(3.5f), labelTxt);
            }
        }

        // Live rider marker
        if (hasLive) {
            float lx = toScreenX(liveLon, cWX, ts, w);
            float ly = toScreenY(liveLat, cWY, ts, h);
            livePaint.setStyle(Paint.Style.FILL);
            livePaint.setColor(0x3338BDF8);
            canvas.drawCircle(lx, ly, Ui.dp(16), livePaint);
            livePaint.setColor(0xFFFFFFFF);
            canvas.drawCircle(lx, ly, Ui.dp(8), livePaint);
            livePaint.setColor(0xFF0EA5E9);
            canvas.drawCircle(lx, ly, Ui.dp(5.5f), livePaint);
        }
    }

    private int speedColor(double kmh) {
        if (kmh >= 60) return Ui.DANGER;
        if (kmh >= 30) return Ui.WARN;
        return Ui.GREEN;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        scaleDetector.onTouchEvent(e);
        if (scaleDetector.isInProgress()) {
            dragging = false;
            return true;
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                lastTouchX = e.getX();
                lastTouchY = e.getY();
                dragging = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    float dx = e.getX() - lastTouchX;
                    float dy = e.getY() - lastTouchY;
                    lastTouchX = e.getX();
                    lastTouchY = e.getY();
                    float ts = tilePx();
                    double cWX = Geo.lonToWorldX(centerLon, zoom) - dx / ts;
                    double cWY = Geo.latToWorldY(centerLat, zoom) - dy / ts;
                    centerLon = Math.max(-180, Math.min(180, Geo.worldXToLon(cWX, zoom)));
                    centerLat = Math.max(-85, Math.min(85, Geo.worldYToLat(cWY, zoom)));
                    userPanned = true;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        return super.onTouchEvent(e);
    }
}
