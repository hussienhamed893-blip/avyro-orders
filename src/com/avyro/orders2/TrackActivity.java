package com.avyro.orders2;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Full GPS & Trip dashboard: live speed, distance, max/min-moving/avg speeds, moving vs stopped
 * time, online/offline OSM map with speed-colored route & heatmap, oil counter only, fuel cost &
 * income/km, and saved places with waiting times.
 */
public class TrackActivity extends Activity {

    private static final int REQ_LOC = 201;

    private Db db;
    private LinearLayout root;
    private MapView mapView;
    private TextView speedText;
    private TextView kmText;
    private TextView statusPill;
    private TextView toggleBtn;
    private TextView placeNowText;
    private LinearLayout cacheRow;
    private boolean showRoute = true;
    private boolean showHeat;
    private boolean showPlaces = true;
    private boolean offlineOnly;
    private boolean downloading;
    private String downloadText = "";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            refreshLiveHeader();
            handler.postDelayed(this, 3000L);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.styleActivity(this);
        db = Db.get(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setVerticalScrollBarEnabled(false);

        root = Ui.column(this);
        root.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(26));
        scroll.addView(root);
        setContentView(scroll);

        mapView = new MapView(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.styleActivity(this);
        mapView.updateThemePaints();
        TrackService.seedLastKnownLocation(this);
        draw();
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 3000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    private void refreshLiveHeader() {
        if (speedText == null || kmText == null || statusPill == null || toggleBtn == null) {
            return;
        }
        String today = Shift.today();
        Db.TripStats st = db.tripStatsOn(today);
        speedText.setText(Geo.fmtSpeed(TrackService.liveSpeedKmh));
        kmText.setText(Geo.fmtKm(st.km));
        boolean on = TrackService.running;
        statusPill.setText(on ? "شغال ●" : "متوقف");
        statusPill.setBackground(Ui.box(on ? Ui.GREEN_SOFT : Ui.PANEL, 99, 0, 0));
        statusPill.setTextColor(on ? Ui.GREEN : Ui.MUTED);
        toggleBtn.setText(on ? "إيقاف التتبع" : "بدء التتبع");
        toggleBtn.setBackground(Ui.ripple(on ? Ui.DANGER_SOFT : Ui.GREEN, 12, 0, 0));
        toggleBtn.setTextColor(on ? Ui.DANGER : Ui.ON_ACCENT);

        double lat = TrackService.liveLat;
        double lon = TrackService.liveLon;
        if (lat == 0 && lon == 0) {
            Db.Point lp = db.lastPoint();
            if (lp != null) {
                lat = lp.lat;
                lon = lp.lon;
            }
        }
        mapView.setLive(lat, lon, on);
        if (placeNowText != null) {
            Db.Place cur = (lat != 0 || lon != 0) ? db.placeNear(lat, lon) : null;
            if (cur != null) {
                placeNowText.setText("مكانك الآن: " + cur.name);
                placeNowText.setVisibility(View.VISIBLE);
            } else {
                placeNowText.setVisibility(View.GONE);
            }
        }
    }

    private void draw() {
        root.removeAllViews();
        String today = Shift.today();
        Db.TripStats st = db.tripStatsOn(today);
        Db.Totals totals = db.totalsOfDay(today);

        // Header
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleCol = Ui.column(this);
        titleCol.addView(Ui.tv(this, "المسار والسرعة", 22f, Ui.INK, true));
        titleCol.addView(Ui.tv(this, Shift.label(today) + " • تتبع محلي", 12f, Ui.MUTED, false));
        head.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        statusPill = Ui.pill(this, "متوقف", Ui.PANEL, Ui.MUTED, 12f);
        statusPill.setClickable(false);
        head.addView(statusPill);
        root.addView(head);

        root.addView(Ui.gap(this, 12));

        // Hero live speed + km card
        LinearLayout hero = Ui.card(this);
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout left = Ui.column(this);
        left.addView(Ui.tv(this, "سرعتك الآن", 12f, Ui.MUTED, true));
        speedText = Ui.tv(this, Geo.fmtSpeed(TrackService.liveSpeedKmh), 28f, Ui.INK, true);
        left.addView(speedText);
        top.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout right = Ui.column(this);
        right.setGravity(Gravity.LEFT);
        TextView kmLbl = Ui.tv(this, "اليوم", 12f, Ui.MUTED, true);
        kmLbl.setGravity(Gravity.LEFT);
        right.addView(kmLbl);
        kmText = Ui.tv(this, Geo.fmtKm(st.km), 21f, Ui.GREEN, true);
        kmText.setGravity(Gravity.LEFT);
        right.addView(kmText);
        top.addView(right);
        hero.addView(top);

        placeNowText = Ui.tv(this, "", 12f, Ui.PURPLE, true);
        placeNowText.setPadding(0, Ui.dp(4), 0, 0);
        placeNowText.setVisibility(View.GONE);
        hero.addView(placeNowText);

        hero.addView(Ui.gap(this, 10));
        String maxVal = st.maxSpd > 0
                ? Math.round(st.maxSpd) + " كم/س" + (st.maxTs > 0 ? " (" + Shift.time(st.maxTs) + ")" : "")
                : "—";
        String minVal = st.minMovingSpd > 0 ? Geo.fmtSpeed(st.minMovingSpd) : "—";
        String avgVal = st.avgMovingSpd > 0 ? Geo.fmtSpeed(st.avgMovingSpd) : "—";

        LinearLayout r1 = Ui.row(this);
        r1.addView(statTile("القصوى", maxVal, Ui.DANGER),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r1.addView(Ui.hgap(this, 6));
        r1.addView(statTile("أقل سرعة حركة", minVal, Ui.VISA),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(r1);
        hero.addView(Ui.gap(this, 6));

        LinearLayout r2 = Ui.row(this);
        r2.addView(statTile("متوسط الحركة", avgVal, Ui.INFO),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r2.addView(Ui.hgap(this, 6));
        r2.addView(statTile("حركة / وقوف",
                Geo.fmtDur(st.moveMs) + " • " + Geo.fmtDur(st.stopMs), Ui.WARN),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(r2);

        hero.addView(Ui.gap(this, 12));
        toggleBtn = Ui.button(this, TrackService.running ? "إيقاف التتبع" : "بدء التتبع",
                TrackService.running ? Ui.DANGER_SOFT : Ui.GREEN,
                TrackService.running ? Ui.DANGER : Ui.ON_ACCENT, 14f);
        toggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleTracking();
            }
        });
        hero.addView(toggleBtn);
        root.addView(hero);

        root.addView(Ui.gap(this, 12));

        // Interactive Map Card (#10, #13, online + offline)
        buildMapCard(today);

        root.addView(Ui.gap(this, 12));

        // Income/km & Fuel Cost Card (#15, #16)
        buildFuelCard(st, totals);

        root.addView(Ui.gap(this, 12));

        // Oil Change Counter ONLY Card (#14)
        buildOilCard();

        root.addView(Ui.gap(this, 12));

        // Saved Places & Waiting Time Card (#11, #12)
        buildPlacesCard(today);

        root.addView(Ui.gap(this, 12));
        LinearLayout privacy = Ui.card(this);
        privacy.addView(Ui.tv(this,
                "كل إحداثياتك وسرعتك محفوظة على موبايلك فقط. الإنترنت يُستخدم فقط لتحميل بلاطات خريطة OpenStreetMap.",
                11.5f, Ui.MUTED, false));
        root.addView(privacy);

        refreshLiveHeader();
    }

    private void buildMapCard(String today) {
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(12), Ui.dp(12), Ui.dp(12), Ui.dp(12));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "الخريطة والمسار", 14f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(head);
        card.addView(Ui.gap(this, 4));

        // Clean dot legend (avoids RTL '<' / '>' bidi flip)
        LinearLayout legend = Ui.row(this);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        legend.addView(legendDot(Ui.GREEN, "أقل من 30"));
        legend.addView(Ui.hgap(this, 10));
        legend.addView(legendDot(Ui.WARN, "30 – 60"));
        legend.addView(Ui.hgap(this, 10));
        legend.addView(legendDot(Ui.DANGER, "فوق 60 كم/س"));
        card.addView(legend);
        card.addView(Ui.gap(this, 8));

        // Layer chips
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout layers = Ui.row(this);
        layers.addView(layerChip("المسار", showRoute, Ui.GREEN, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRoute = !showRoute;
                mapView.setLayers(showRoute, showHeat, showPlaces);
                draw();
            }
        }));
        layers.addView(Ui.hgap(this, 6));
        layers.addView(layerChip("حرارية", showHeat, Ui.CASH, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHeat = !showHeat;
                mapView.setLayers(showRoute, showHeat, showPlaces);
                draw();
            }
        }));
        layers.addView(Ui.hgap(this, 6));
        layers.addView(layerChip("الأماكن", showPlaces, Ui.PURPLE, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPlaces = !showPlaces;
                mapView.setLayers(showRoute, showHeat, showPlaces);
                draw();
            }
        }));
        layers.addView(Ui.hgap(this, 6));
        layers.addView(layerChip("أوفلاين فقط", offlineOnly, Ui.INFO, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                offlineOnly = !offlineOnly;
                mapView.setOfflineOnly(offlineOnly);
                draw();
            }
        }));
        hsv.addView(layers);
        card.addView(hsv);
        card.addView(Ui.gap(this, 8));

        // Update map data
        List<Db.Point> todayPts = db.pointsOn(today);
        List<Db.Point> heatPts = showHeat ? db.heatPoints(14, 900) : new ArrayList<Db.Point>();
        List<Db.Place> savedPlaces = db.places();
        mapView.setOfflineOnly(offlineOnly);
        mapView.setLayers(showRoute, showHeat, showPlaces);
        mapView.setData(todayPts, heatPts, savedPlaces);
        if (TrackService.liveLat != 0 || TrackService.liveLon != 0) {
            mapView.setLive(TrackService.liveLat, TrackService.liveLon, TrackService.running);
        }

        // Detach mapView if previously attached before re-adding
        if (mapView.getParent() instanceof ViewGroup) {
            ((ViewGroup) mapView.getParent()).removeView(mapView);
        }

        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(Ui.box(Ui.PANEL, 16, Ui.LINE, 1));
        frame.setClipToOutline(true);
        frame.addView(mapView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(320)));
        card.addView(frame);
        card.addView(Ui.gap(this, 8));

        // Always-visible map controls bar directly below the map (never clipped or hidden)
        LinearLayout ctrlRow = Ui.row(this);
        ctrlRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView myLoc = Ui.pill(this, "◎ موقعي الآن", Ui.INFO, Ui.ON_ACCENT, 12.5f);
        myLoc.setBackground(Ui.ripple(Ui.INFO, 12, 0, 0));
        myLoc.setPadding(Ui.dp(12), Ui.dp(8), Ui.dp(12), Ui.dp(8));
        myLoc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                jumpToMyLocation();
            }
        });
        ctrlRow.addView(myLoc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ctrlRow.addView(Ui.hgap(this, 6));

        TextView fitBtn = Ui.pill(this, "المسار", Ui.PANEL, Ui.INK, 12f);
        fitBtn.setPadding(Ui.dp(11), Ui.dp(8), Ui.dp(11), Ui.dp(8));
        fitBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mapView.fitRouteOrCenter(Prefs.lastMapLat(TrackActivity.this),
                        Prefs.lastMapLon(TrackActivity.this));
            }
        });
        ctrlRow.addView(fitBtn);
        ctrlRow.addView(Ui.hgap(this, 6));

        TextView zIn = Ui.pill(this, "+", Ui.PANEL, Ui.INK, 16f);
        zIn.setPadding(Ui.dp(13), Ui.dp(5), Ui.dp(13), Ui.dp(5));
        zIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mapView.setZoom(mapView.getZoom() + 1);
            }
        });
        ctrlRow.addView(zIn);
        ctrlRow.addView(Ui.hgap(this, 6));

        TextView zOut = Ui.pill(this, "−", Ui.PANEL, Ui.INK, 16f);
        zOut.setPadding(Ui.dp(13), Ui.dp(5), Ui.dp(13), Ui.dp(5));
        zOut.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mapView.setZoom(mapView.getZoom() - 1);
            }
        });
        ctrlRow.addView(zOut);
        card.addView(ctrlRow);
        card.addView(Ui.gap(this, 8));

        // Offline download controls
        cacheRow = Ui.row(this);
        cacheRow.setGravity(Gravity.CENTER_VERTICAL);
        fillCacheRow();
        card.addView(cacheRow);
        root.addView(card);
    }

    private LinearLayout statTile(String label, String value, int valueColor) {
        LinearLayout box = Ui.column(this);
        box.setBackground(Ui.box(Ui.PANEL, 12, 0, 0));
        box.setPadding(Ui.dp(10), Ui.dp(8), Ui.dp(10), Ui.dp(8));
        box.addView(Ui.tv(this, label, 11.5f, Ui.MUTED, false));
        box.addView(Ui.gap(this, 2));
        box.addView(Ui.tv(this, value, 13.5f, valueColor, true));
        return box;
    }

    private LinearLayout legendDot(int color, String text) {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(Ui.box(color, 99, 0, 0));
        LinearLayout.LayoutParams dpDot = new LinearLayout.LayoutParams(Ui.dp(8), Ui.dp(8));
        dpDot.setMargins(0, 0, Ui.dp(4), 0);
        r.addView(dot, dpDot);
        r.addView(Ui.tv(this, text, 11f, Ui.MUTED, false));
        return r;
    }

    private void jumpToMyLocation() {
        if (!TrackService.hasLocationPermission(this)) {
            toggleTracking();
            return;
        }
        if (!TrackService.isAnyProviderEnabled(this)) {
            Ui.toast(this, "فعّل زر الموقع (GPS) في إعدادات الموبايل الأول");
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            } catch (Throwable ignored) {
                // Settings unavailable.
            }
            return;
        }
        TrackService.seedLastKnownLocation(this);
        double lat = TrackService.liveLat;
        double lon = TrackService.liveLon;
        if (lat == 0 && lon == 0) {
            Db.Point lp = db.lastPoint();
            if (lp != null) {
                lat = lp.lat;
                lon = lp.lon;
            }
        }
        if (lat != 0 || lon != 0) {
            mapView.setLive(lat, lon, true);
            mapView.centerOnLive();
            Ui.toast(this, "تم التمركز على موقعك ✓");
            return;
        }
        if (!TrackService.running) {
            TrackService.start(this);
        }
        Ui.toast(this, "جاري تحديد موقعك… انتظر لحظة في مكان مكشوف");
    }

    private void fillCacheRow() {
        if (cacheRow == null) {
            return;
        }
        cacheRow.removeAllViews();
        if (downloading) {
            cacheRow.addView(Ui.tv(this, downloadText, 12f, Ui.INFO, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView cancel = Ui.pill(this, "إلغاء", Ui.DANGER_SOFT, Ui.DANGER, 11.5f);
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    TileCache.cancelDownloads();
                }
            });
            cacheRow.addView(cancel);
            return;
        }
        double mb = TileCache.cacheBytes(this) / (1024.0 * 1024.0);
        String sizeLabel = String.format(Locale.US, "محفوظ أوفلاين: %.1f MB", mb);
        cacheRow.addView(Ui.tv(this, sizeLabel, 11.5f, Ui.MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView dl = Ui.pill(this, "تحميل المنطقة", Ui.GREEN_SOFT, Ui.GREEN, 11.5f);
        dl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startOfflineDownload();
            }
        });
        cacheRow.addView(dl);
        if (mb >= 0.1) {
            cacheRow.addView(Ui.hgap(this, 6));
            TextView clear = Ui.pill(this, "مسح", Ui.PANEL, Ui.MUTED, 11.5f);
            clear.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    TileCache.clearCache(TrackActivity.this);
                    mapView.invalidate();
                    fillCacheRow();
                    Ui.toast(TrackActivity.this, "اتمسحت بلاطات الخريطة المحفوظة");
                }
            });
            cacheRow.addView(clear);
        }
    }

    private void startOfflineDownload() {
        downloading = true;
        downloadText = "جاري تحميل الخريطة…";
        fillCacheRow();
        double lat = mapView.getCenterLat();
        double lon = mapView.getCenterLon();
        Prefs.setLastMapCenter(this, lat, lon);
        TileCache.downloadArea(this, lat, lon, new TileCache.DownloadProgress() {
            @Override
            public void progress(final int done, final int total) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        downloadText = "جاري التحميل: " + done + " / " + total;
                        fillCacheRow();
                    }
                });
            }

            @Override
            public void finish(final int downloaded, final int skipped, final boolean cancelled) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        downloading = false;
                        mapView.invalidate();
                        fillCacheRow();
                        if (cancelled) {
                            Ui.toast(TrackActivity.this, "اتوقف التحميل (" + downloaded + " بلاطة)");
                        } else {
                            Ui.toast(TrackActivity.this, "تم حفظ الخريطة أوفلاين ✓ (" + downloaded + " جديدة)");
                        }
                    }
                });
            }
        });
    }

    private TextView layerChip(String label, boolean on, int color, View.OnClickListener click) {
        TextView ch = Ui.pill(this, label, on ? color : Ui.PANEL, on ? Ui.ON_ACCENT : Ui.INK, 11.5f);
        ch.setOnClickListener(click);
        return ch;
    }

    private void buildFuelCard(Db.TripStats st, Db.Totals totals) {
        double kml = Prefs.fuelKmPerLiter(this);
        double price = Prefs.fuelPrice(this);
        boolean configured = price > 0 && kml > 0;
        double liters = st.km / Math.max(1.0, kml);
        double fuelCost = configured ? Db.r2(liters * price) : 0;
        double incomePerKm = st.km >= 0.2 ? Db.r2(totals.fee / st.km) : 0;
        double netAfterFuel = Db.r2(totals.fee - fuelCost);

        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "البنزين والدخل لكل كيلو", 13.5f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView editBtn = Ui.pill(this, "تعديل", Ui.PANEL, Ui.INFO, 11.5f);
        editBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showFuelSheet();
            }
        });
        head.addView(editBtn);
        card.addView(head);
        card.addView(Ui.gap(this, 8));

        LinearLayout r1 = Ui.row(this);
        r1.addView(Ui.tile(this, "الدخل / كم", incomePerKm > 0 ? Ui.eg(incomePerKm) : "—", Ui.GREEN),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r1.addView(Ui.hgap(this, 6));
        r1.addView(Ui.tile(this, "البنزين التقريبي", configured ? Ui.eg(fuelCost) : "—", Ui.CASH),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(r1);
        card.addView(Ui.gap(this, 6));
        card.addView(Ui.line(this, "التوصيل النهاردة", Ui.eg(totals.fee), Ui.INK, false));
        if (configured) {
            card.addView(Ui.line(this, "الصافي بعد البنزين", Ui.eg(netAfterFuel),
                    netAfterFuel >= 0 ? Ui.GREEN : Ui.DANGER, true));
            card.addView(Ui.tv(this, "اللتر بيمشي " + Db.num(kml) + " كم • سعر اللتر "
                    + Db.num(price) + " ج.م", 11.5f, Ui.MUTED, false));
        } else {
            card.addView(Ui.tv(this, "اضغط «تعديل» واكتب سعر اللتر واللتر بيمشي كام كيلو.",
                    11.5f, Ui.MUTED, false));
        }
        root.addView(card);
    }

    private void showFuelSheet() {
        LinearLayout content = Ui.column(this);
        final android.app.Dialog[] ref = new android.app.Dialog[1];

        content.addView(Ui.tv(this, "إعدادات البنزين", 17f, Ui.INK, true));
        content.addView(Ui.tv(this, "اكتب سعر اللتر والاستهلاك الحقيقي لموتوسيكلك (0 لإيقاف حساب البنزين).",
                12f, Ui.MUTED, false));
        content.addView(Ui.gap(this, 12));

        content.addView(Ui.tv(this, "سعر لتر البنزين (ج.م)", 12f, Ui.MUTED, true));
        final EditText priceEt = sheetInput(Db.num(Prefs.fuelPrice(this)), "مثال 15.25");
        content.addView(priceEt);
        content.addView(Ui.gap(this, 10));

        content.addView(Ui.tv(this, "اللتر بيمشي كام كيلو؟ (كم / لتر)", 12f, Ui.MUTED, true));
        final EditText kmlEt = sheetInput(Db.num(Prefs.fuelKmPerLiter(this)), "مثال 35");
        content.addView(kmlEt);
        content.addView(Ui.gap(this, 14));

        LinearLayout btns = Ui.row(this);
        TextView save = Ui.button(this, "حفظ", Ui.GREEN, Ui.ON_ACCENT, 14.5f);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String pRaw = Ui.cleanNumber(priceEt.getText().toString().trim());
                String kRaw = Ui.cleanNumber(kmlEt.getText().toString().trim());
                double p;
                double k;
                try {
                    p = pRaw.length() == 0 ? 0 : Double.parseDouble(pRaw);
                    k = kRaw.length() == 0 ? 0 : Double.parseDouble(kRaw);
                } catch (Exception e) {
                    Ui.toast(TrackActivity.this, "اكتب أرقام صحيحة");
                    return;
                }
                if (p < 0 || k <= 0) {
                    Ui.toast(TrackActivity.this, "اكتب عدد كم/لتر أكبر من 0 وسعر غير سالب");
                    return;
                }
                Prefs.setFuelPrice(TrackActivity.this, p);
                Prefs.setFuelKmPerLiter(TrackActivity.this, k);
                if (ref[0] != null) ref[0].dismiss();
                Ui.toast(TrackActivity.this, "اتحفظت بيانات البنزين ✓");
                draw();
            }
        });
        btns.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btns.addView(Ui.hgap(this, 8));
        TextView clear = Ui.button(this, "إيقاف الحساب", Ui.PANEL, Ui.MUTED, 13f);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setFuelPrice(TrackActivity.this, 0);
                if (ref[0] != null) ref[0].dismiss();
                Ui.toast(TrackActivity.this, "اتوقف حساب البنزين");
                draw();
            }
        });
        btns.addView(clear);
        content.addView(btns);

        ref[0] = Ui.sheet(this, content, true);
        ref[0].show();
    }

    private void buildOilCard() {
        LinearLayout card = Ui.card(this);
        if (!Prefs.oilEnabled(this)) {
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(Ui.tv(this, "عداد غيار الزيت محذوف حالياً", 13f, Ui.MUTED, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView add = Ui.pill(this, "+ إضافة عداد زيت", Ui.GREEN_SOFT, Ui.GREEN, 11.5f);
            add.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showOilSheet(true);
                }
            });
            row.addView(add);
            card.addView(row);
            root.addView(card);
            return;
        }

        double totalKm = db.totalKmAllTime();
        double startKm = Prefs.oilStartTotalKm(this);
        double interval = Prefs.oilIntervalKm(this);
        double driven = Math.max(0, Db.r2(totalKm - startKm));
        double rem = Db.r2(interval - driven);
        boolean warn = rem <= 150;
        int color = rem <= 0 ? Ui.DANGER : (warn ? Ui.WARN : Ui.GREEN);

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "عداد غيار الزيت", 13.5f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView edit = Ui.pill(this, "تعديل", Ui.PANEL, Ui.INFO, 11.5f);
        edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showOilSheet(false);
            }
        });
        head.addView(edit);
        card.addView(head);
        card.addView(Ui.gap(this, 6));

        LinearLayout subRow = Ui.row(this);
        subRow.addView(Ui.tv(this, Geo.fmtKm(driven) + " من " + Geo.fmtKm(interval), 12f, Ui.MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        subRow.addView(Ui.tv(this, rem <= 0 ? "ميعاد الغيار الآن!" : "باقي " + Geo.fmtKm(rem),
                12f, color, true));
        card.addView(subRow);
        card.addView(Ui.gap(this, 6));

        float done = Math.min(1f, interval <= 0 ? 0f : (float) (driven / interval));
        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.box(Ui.PANEL, 99, 0, 0));
        if (done > 0) {
            View fill = new View(this);
            fill.setBackground(Ui.box(color, 99, 0, 0));
            bar.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(7), done));
        }
        if (done < 1f) {
            bar.addView(new View(this), new LinearLayout.LayoutParams(0, Ui.dp(7), 1f - done));
        }
        card.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(7)));
        card.addView(Ui.gap(this, 10));

        LinearLayout actions = Ui.row(this);
        TextView reset = Ui.pill(this, "تم تغيير الزيت — تصفير", Ui.PANEL, Ui.INK, 12f);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlertDialog.Builder b = Ui.dialog(TrackActivity.this, "تصفير عداد الزيت؟");
                b.setMessage("هيبدأ يحسب " + Db.num(interval) + " كم جديدة من دلوقتي.");
                b.setPositiveButton("صفّر", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        Prefs.setOilStartTotalKm(TrackActivity.this, db.totalKmAllTime());
                        Ui.toast(TrackActivity.this, "اتصفّر عداد الزيت ✓");
                        draw();
                    }
                });
                b.setNegativeButton("لأ", null);
                b.show();
            }
        });
        actions.addView(reset, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        actions.addView(Ui.hgap(this, 8));

        TextView del = Ui.pill(this, "حذف العداد", Ui.DANGER_SOFT, Ui.DANGER, 12f);
        del.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlertDialog.Builder b = Ui.dialog(TrackActivity.this, "تحذف عداد غيار الزيت؟");
                b.setMessage("تقدر ترجّعه تاني في أي وقت من زرار «+ إضافة عداد زيت».");
                b.setPositiveButton("احذف", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        Prefs.setOilEnabled(TrackActivity.this, false);
                        Ui.toast(TrackActivity.this, "اتحذف عداد الزيت");
                        draw();
                    }
                });
                b.setNegativeButton("لأ", null);
                b.show();
            }
        });
        actions.addView(del);
        card.addView(actions);
        root.addView(card);
    }

    private void showOilSheet(final boolean enabling) {
        final double totalKm = db.totalKmAllTime();
        final double curDriven = enabling ? 0 : Math.max(0, Db.r2(totalKm - Prefs.oilStartTotalKm(this)));
        LinearLayout content = Ui.column(this);
        final android.app.Dialog[] ref = new android.app.Dialog[1];

        content.addView(Ui.tv(this, enabling ? "إضافة عداد غيار زيت" : "تعديل عداد غيار الزيت",
                17f, Ui.INK, true));
        content.addView(Ui.tv(this, "حدد المسافة اللي بتغيّر عندها الزيت (مثلاً 800 أو 1000 أو 2000 أو 3000 كم).",
                12f, Ui.MUTED, false));
        content.addView(Ui.gap(this, 12));

        content.addView(Ui.tv(this, "تغيير الزيت كل (كم)", 12f, Ui.MUTED, true));
        final EditText intEt = sheetInput(Db.num(Prefs.oilIntervalKm(this)), "مثال 1000");
        content.addView(intEt);
        content.addView(Ui.gap(this, 10));

        content.addView(Ui.tv(this, "مشيت كام كيلو بالفعل من آخر غيار؟ (اختياري)", 12f, Ui.MUTED, true));
        final EditText drvEt = sheetInput(Db.num(curDriven), "0");
        content.addView(drvEt);
        content.addView(Ui.gap(this, 14));

        TextView save = Ui.button(this, "حفظ", Ui.GREEN, Ui.ON_ACCENT, 14.5f);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String iRaw = Ui.cleanNumber(intEt.getText().toString().trim());
                String dRaw = Ui.cleanNumber(drvEt.getText().toString().trim());
                double interval;
                double driven;
                try {
                    interval = iRaw.length() == 0 ? 0 : Double.parseDouble(iRaw);
                    driven = dRaw.length() == 0 ? 0 : Double.parseDouble(dRaw);
                } catch (Exception e) {
                    Ui.toast(TrackActivity.this, "اكتب أرقام صحيحة");
                    return;
                }
                if (interval < 50) {
                    Ui.toast(TrackActivity.this, "اكتب مسافة غيار الزيت 50 كم أو أكتر");
                    return;
                }
                if (driven < 0) {
                    driven = 0;
                }
                Prefs.setOilIntervalKm(TrackActivity.this, interval);
                Prefs.setOilStartTotalKm(TrackActivity.this, totalKm - driven);
                Prefs.setOilEnabled(TrackActivity.this, true);
                if (ref[0] != null) ref[0].dismiss();
                Ui.toast(TrackActivity.this, "اتحفظ عداد الزيت ✓");
                draw();
            }
        });
        content.addView(save);

        ref[0] = Ui.sheet(this, content, true);
        ref[0].show();
    }

    private EditText sheetInput(String val, String hint) {
        EditText e = new EditText(this);
        e.setText(val);
        e.setHint(hint);
        e.setHintTextColor(Ui.MUTED);
        e.setTextColor(Ui.INK);
        e.setTypeface(Ui.font(false));
        e.setFontFeatureSettings("tnum");
        e.setTextSize(16f);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        e.setTextDirection(View.TEXT_DIRECTION_RTL);
        e.setBackground(Ui.box(Ui.FIELD, 12, Ui.LINE, 1));
        e.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(5);
        e.setLayoutParams(lp);
        return e;
    }

    private void buildPlacesCard(String today) {
        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(this, "الأماكن المحفوظة والانتظار", 13.5f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = Ui.pill(this, "+ حفظ مكاني", Ui.PURPLE_SOFT, Ui.PURPLE, 11.5f);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askAddPlace();
            }
        });
        head.addView(add);
        card.addView(head);
        card.addView(Ui.gap(this, 8));

        List<Db.Place> places = db.places();
        List<Db.PlaceWait> waits = db.waitsOn(today);
        if (places.isEmpty()) {
            card.addView(Ui.tv(this, "احفظ البيت أو Benino أو The Bun أو البنزينة عشان التطبيق يحسبلك وقت الانتظار جوه كل مكان تلقائي.",
                    12f, Ui.MUTED, false));
        } else {
            for (final Db.Place pl : places) {
                long waitMs = 0;
                for (Db.PlaceWait pw : waits) {
                    if (pw.placeId == pl.id) {
                        waitMs = pw.waitMs;
                        break;
                    }
                }
                LinearLayout row = Ui.row(this);
                row.setBackground(Ui.ripple(Ui.PANEL, 12, 0, 0));
                row.setPadding(Ui.dp(10), Ui.dp(8), Ui.dp(10), Ui.dp(8));
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.addView(Ui.tv(this, pl.name, 13f, Ui.INK, true),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(Ui.tv(this, waitMs > 0 ? "انتظار: " + Geo.fmtDur(waitMs) : "0د",
                        12f, waitMs > 0 ? Ui.PURPLE : Ui.MUTED, waitMs > 0));
                row.addView(Ui.hgap(this, 8));
                TextView del = Ui.tv(this, "حذف", 11.5f, Ui.DANGER, true);
                del.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        db.deletePlace(pl.id);
                        draw();
                    }
                });
                row.addView(del);
                card.addView(row);
                card.addView(Ui.gap(this, 6));
            }
        }
        root.addView(card);
    }

    private void askAddPlace() {
        double lat = TrackService.liveLat;
        double lon = TrackService.liveLon;
        if (lat == 0 && lon == 0) {
            Db.Point lp = db.lastPoint();
            if (lp != null) {
                lat = lp.lat;
                lon = lp.lon;
            }
        }
        if (lat == 0 && lon == 0) {
            Ui.toast(this, "شغّل التتبع الأول عشان يلقط مكانك الحالي");
            return;
        }
        final double fLat = lat;
        final double fLon = lon;
        final EditText input = new EditText(this);
        input.setHint("مثال: البيت / Benino / The Bun");
        input.setTypeface(Ui.font(false));
        input.setTextColor(Ui.INK);
        input.setHintTextColor(Ui.MUTED);
        input.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));

        AlertDialog.Builder b = Ui.dialog(this, "حفظ المكان الحالي");
        b.setView(input);
        b.setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                String name = input.getText().toString().trim();
                if (name.length() == 0) {
                    Ui.toast(TrackActivity.this, "اكتب اسم المكان");
                    return;
                }
                db.addPlace(name, fLat, fLon, 0.15);
                Ui.toast(TrackActivity.this, "اتحفظ مكان «" + name + "» ✓");
                draw();
            }
        });
        b.setNegativeButton("إلغاء", null);
        b.show();
    }

    private void toggleTracking() {
        if (TrackService.running) {
            TrackService.stop(this);
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    draw();
                }
            }, 300L);
            return;
        }
        if (!TrackService.hasLocationPermission(this)) {
            List<String> perms = new ArrayList<>();
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION);
            perms.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            if (Build.VERSION.SDK_INT >= 33) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS);
            }
            requestPermissions(perms.toArray(new String[0]), REQ_LOC);
            return;
        }
        TrackService.start(this);
        Ui.toast(this, "بدأ تتبع المسار والسرعة ✓");
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                refreshLiveHeader();
            }
        }, 400L);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_LOC) {
            if (TrackService.hasLocationPermission(this)) {
                TrackService.start(this);
                Ui.toast(this, "بدأ التتبع ✓");
            } else {
                Ui.toast(this, "لازم توافق على صلاحية الموقع لتشغيل التتبع");
            }
            refreshLiveHeader();
        }
    }
}
