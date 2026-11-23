package com.rk.lavadashboard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.SystemClock;

/** Receives snapshots from the USB collector in the overlay's own process. */
public final class CollectorSamples extends ContentProvider {
    private static String sample;
    private static long received;
    private static int publisher;

    public static synchronized String latest() {
        return SystemClock.elapsedRealtime() - received < 5000 ? sample : null;
    }

    @Override public boolean onCreate() { return true; }

    @Override public Bundle call(String method, String arg, Bundle extras) {
        int uid = Binder.getCallingUid();
        if (uid != 2000 && uid != 0) throw new SecurityException("ADB shell required");
        Bundle reply = new Bundle();
        synchronized (CollectorSamples.class) {
            if ("publish".equals(method)) {
                if (arg == null || arg.length() > 512 || !arg.startsWith("FPS:") || extras == null)
                    throw new IllegalArgumentException("Invalid sample");
                sample = arg;
                received = SystemClock.elapsedRealtime();
                publisher = extras.getInt("pid");
            } else if ("profile".equals(method)) {
                String message = extras == null ? null : extras.getString("message");
                if (arg == null || !arg.matches("[a-zA-Z0-9._]{1,255}") || message == null || message.length() > 160)
                    throw new IllegalArgumentException("Invalid profile result");
                getContext().getSharedPreferences("game_profiles", 0).edit().putString(arg, message).apply();
            } else if (!"status".equals(method)) throw new IllegalArgumentException("Unknown operation");
            reply.putInt("pid", latest() == null ? 0 : publisher);
            reply.putString("sample", latest());
        }
        return reply;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { throw new UnsupportedOperationException(); }
    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public String getType(Uri u) { return null; }
}
