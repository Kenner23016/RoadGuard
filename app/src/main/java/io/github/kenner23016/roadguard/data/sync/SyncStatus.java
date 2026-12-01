package io.github.kenner23016.roadguard.data.sync;

import android.content.Context;

/** Per-user status including failures that must keep local records pending. */
public final class SyncStatus {
    private SyncStatus() {}

    public static void write(Context context, String uid, String message) {
        context.getSharedPreferences("sync_status", Context.MODE_PRIVATE)
                .edit()
                .putString(uid, message)
                .apply();
    }

    public static String read(Context context, String uid) {
        return context.getSharedPreferences("sync_status", Context.MODE_PRIVATE).getString(uid, "");
    }
}
