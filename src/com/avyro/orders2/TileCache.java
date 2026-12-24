package com.avyro.orders2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Persistent OpenStreetMap tile cache (disk + RAM) with respectful background fetching
 * and offline area download so the map works even with weak or zero mobile data.
 */
final class TileCache {

    private static final String UA = "AvyroOrders/4.0 (Android; personal-delivery-tracker)";
    private static final int MAX_MEM_KB = 8 * 1024;
    private static final LruCache<String, Bitmap> MEM = new LruCache<String, Bitmap>(MAX_MEM_KB) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };
    private static final Set<String> IN_FLIGHT = Collections.synchronizedSet(new HashSet<String>());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);

    private static volatile boolean cancelDownload;

    interface OnTileReady {
        void ready();
    }

    interface DownloadProgress {
        void progress(int done, int total);
        void finish(int downloaded, int skipped, boolean cancelled);
    }

    private TileCache() {
    }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "osm_tiles");
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    private static File fileFor(Context c, int z, int x, int y) {
        return new File(dir(c), z + "/" + x + "/" + y + ".png");
    }

    static Bitmap get(final Context c, final int z, final int x, final int y,
                      boolean allowNetwork, final OnTileReady cb) {
        int max = 1 << z;
        if (z < 2 || z > 18 || x < 0 || x >= max || y < 0 || y >= max) {
            return null;
        }
        final String key = z + "/" + x + "/" + y;
        Bitmap cached = MEM.get(key);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        final File f = fileFor(c, z, x, y);
        if (f.exists() && f.length() > 100) {
            if (IN_FLIGHT.add(key)) {
                POOL.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
                            if (bmp != null) {
                                MEM.put(key, bmp);
                                if (cb != null) cb.ready();
                            }
                        } catch (Throwable ignored) {
                            // Corrupt tile ignored.
                        } finally {
                            IN_FLIGHT.remove(key);
                        }
                    }
                });
            }
            return null;
        }
        if (!allowNetwork || !IN_FLIGHT.add(key)) {
            return null;
        }
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    byte[] data = fetch(z, x, y);
                    if (data != null && data.length > 100) {
                        save(f, data);
                        Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                        if (bmp != null) {
                            MEM.put(key, bmp);
                            if (cb != null) cb.ready();
                        }
                    }
                } catch (Throwable ignored) {
                    // Offline or rate-limited; grid placeholder stays cleanly.
                } finally {
                    IN_FLIGHT.remove(key);
                }
            }
        });
        return null;
    }

    private static byte[] fetch(int z, int x, int y) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", UA);
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            if (conn.getResponseCode() != 200) {
                return null;
            }
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
            return out.toByteArray();
        } catch (Throwable e) {
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static void save(File f, byte[] data) {
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try {
            FileOutputStream out = new FileOutputStream(f);
            out.write(data);
            out.close();
        } catch (Throwable ignored) {
            // Disk full or unavailable.
        }
    }

    static void cancelDownloads() {
        cancelDownload = true;
    }

    /** Downloads tiles around (lat, lon) for zoom 12..15 (~2.5km radius at z15, capped at ~220 tiles). */
    static void downloadArea(final Context c, final double lat, final double lon, final DownloadProgress cb) {
        cancelDownload = false;
        new Thread(new Runnable() {
            @Override
            public void run() {
                int[] zooms = {12, 13, 14, 15};
                double[] radiiKm = {6.0, 4.0, 3.0, 2.2};
                int total = 0;
                int[][] bounds = new int[zooms.length][4];
                for (int i = 0; i < zooms.length; i++) {
                    int z = zooms[i];
                    double dLat = radiiKm[i] / 111.0;
                    double dLon = radiiKm[i] / Math.max(20.0, 111.0 * Math.cos(Math.toRadians(lat)));
                    int x1 = Math.max(0, (int) Math.floor(Geo.lonToWorldX(lon - dLon, z)));
                    int x2 = Math.min((1 << z) - 1, (int) Math.floor(Geo.lonToWorldX(lon + dLon, z)));
                    int y1 = Math.max(0, (int) Math.floor(Geo.latToWorldY(lat + dLat, z)));
                    int y2 = Math.min((1 << z) - 1, (int) Math.floor(Geo.latToWorldY(lat - dLat, z)));
                    bounds[i] = new int[]{x1, x2, y1, y2};
                    total += (x2 - x1 + 1) * (y2 - y1 + 1);
                }
                int done = 0;
                int downloaded = 0;
                int skipped = 0;
                for (int i = 0; i < zooms.length; i++) {
                    int z = zooms[i];
                    int[] b = bounds[i];
                    for (int x = b[0]; x <= b[1]; x++) {
                        for (int y = b[2]; y <= b[3]; y++) {
                            if (cancelDownload) {
                                cb.finish(downloaded, skipped, true);
                                return;
                            }
                            File f = fileFor(c, z, x, y);
                            if (f.exists() && f.length() > 100) {
                                skipped++;
                            } else {
                                byte[] data = fetch(z, x, y);
                                if (data != null && data.length > 100) {
                                    save(f, data);
                                    downloaded++;
                                }
                                try {
                                    Thread.sleep(60L);
                                } catch (InterruptedException ignored) {
                                    Thread.currentThread().interrupt();
                                    cb.finish(downloaded, skipped, true);
                                    return;
                                }
                            }
                            done++;
                            cb.progress(done, total);
                        }
                    }
                }
                cb.finish(downloaded, skipped, false);
            }
        }).start();
    }

    static long cacheBytes(Context c) {
        return folderSize(dir(c));
    }

    private static long folderSize(File f) {
        if (f == null || !f.exists()) {
            return 0;
        }
        if (f.isFile()) {
            return f.length();
        }
        long sum = 0;
        File[] list = f.listFiles();
        if (list != null) {
            for (File child : list) {
                sum += folderSize(child);
            }
        }
        return sum;
    }

    static void clearCache(Context c) {
        MEM.evictAll();
        deleteTree(dir(c));
    }

    private static void deleteTree(File f) {
        if (f == null || !f.exists()) {
            return;
        }
        if (f.isDirectory()) {
            File[] list = f.listFiles();
            if (list != null) {
                for (File child : list) {
                    deleteTree(child);
                }
            }
        }
        f.delete();
    }
}
