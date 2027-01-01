package com.avyro.orders2;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Process;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/**
 * Turns a crash into something readable on the screen: the exception, the message, and the first
 * frames. It writes the report to a file first, so it survives the process dying, and it opens the
 * report in its own process so a broken screen can never swallow the message.
 */
final class Crash {

    private static final String PREFIX = "crash-";
    private static final int FRAMES = 14;

    private Crash() {
    }

    static void install(final Context context) {
        final Context app = context.getApplicationContext();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable error) {
                report(app, error, true);
            }
        });
    }

    /** Shows the report on screen. {@code die} is true only when the app is already going down. */
    static void report(Context c, Throwable error, boolean die) {
        String text = describe(c, error);
        save(c, text);
        try {
            Intent i = new Intent(c, CrashActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            i.putExtra("text", text);
            c.startActivity(i);
        } catch (Throwable ignored) {
            // The file is still there; the next launch shows it.
        }
        if (die) {
            try {
                Thread.sleep(500L);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            Process.killProcess(Process.myPid());
        }
    }

    private static String describe(Context c, Throwable error) {
        StringBuilder sb = new StringBuilder();
        sb.append(error.getClass().getName());
        if (error.getMessage() != null) {
            sb.append("\n").append(error.getMessage());
        }
        sb.append("\n\n");
        sb.append("Android ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
        sb.append("التطبيق: ").append(version(c)).append("\n\n");
        frames(sb, error, FRAMES);
        Throwable cause = error.getCause();
        int depth = 0;
        while (cause != null && depth < 3) {
            sb.append("\nالسبب: ").append(cause.getClass().getName());
            if (cause.getMessage() != null) {
                sb.append("\n").append(cause.getMessage());
            }
            sb.append("\n");
            frames(sb, cause, 6);
            cause = cause.getCause();
            depth++;
        }
        return sb.toString();
    }

    private static void frames(StringBuilder sb, Throwable error, int limit) {
        StackTraceElement[] trace = error.getStackTrace();
        for (int i = 0; i < trace.length && i < limit; i++) {
            sb.append("  ").append(trace[i].toString()).append("\n");
        }
    }

    private static PackageInfo packageInfo(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
        } catch (Throwable e) {
            return null;
        }
    }

    private static String version(Context c) {
        PackageInfo info = packageInfo(c);
        return info == null ? "?" : info.versionName + " (" + info.getLongVersionCode() + ")";
    }

    /** One report per app version, so an old crash can never block a newer build. */
    private static File file(Context c) {
        PackageInfo info = packageInfo(c);
        long code = info == null ? 0 : info.getLongVersionCode();
        return new File(c.getFilesDir(), PREFIX + code + ".txt");
    }

    private static void save(Context c, String text) {
        try (FileOutputStream out = new FileOutputStream(file(c))) {
            out.write(text.getBytes("UTF-8"));
        } catch (Throwable ignored) {
            // Nothing left to do if even this fails.
        }
    }

    private static final int MAX_READ_BYTES = 64 * 1024;

    /** The last crash, if there is one waiting to be read. */
    static String pending(Context c) {
        File file = file(c);
        if (!file.exists()) {
            return null;
        }
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int total = 0;
            int read;
            while ((read = in.read(buffer)) > 0 && total < MAX_READ_BYTES) {
                int take = Math.min(read, MAX_READ_BYTES - total);
                out.write(buffer, 0, take);
                total += take;
            }
            return out.toString("UTF-8");
        } catch (Throwable e) {
            return null;
        }
    }

    static void clear(Context c) {
        File[] all = c.getFilesDir().listFiles();
        if (all == null) {
            return;
        }
        for (File f : all) {
            if (f.getName().startsWith(PREFIX)) {
                f.delete();
            }
        }
    }
}
