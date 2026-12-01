package io.github.kenner23016.roadguard.data.sync;

import android.content.Context;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;

public final class MaintenanceSyncScheduler {
    private MaintenanceSyncScheduler() {}

    public static void schedule(Context context, String uid) {
        if (uid == null || uid.isEmpty()) return;
        Constraints constraints =
                new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
        OneTimeWorkRequest request =
                new OneTimeWorkRequest.Builder(MaintenanceSyncWorker.class)
                        .setConstraints(constraints)
                        .setInputData(new Data.Builder().putString("uid", uid).build())
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                        .build();
        WorkManager.getInstance(context)
                .enqueueUniqueWork(
                        "roadguard_sync_" + uid, ExistingWorkPolicy.APPEND_OR_REPLACE, request);
    }
}
