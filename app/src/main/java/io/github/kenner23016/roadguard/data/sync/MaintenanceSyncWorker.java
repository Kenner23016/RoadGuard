package io.github.kenner23016.roadguard.data.sync;

import android.content.Context;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.io.IOException;
import io.github.kenner23016.roadguard.data.remote.ApiException;
import io.github.kenner23016.roadguard.data.repository.MaintenanceRepository;
import io.github.kenner23016.roadguard.data.repository.RecordRepository;
import io.github.kenner23016.roadguard.data.repository.UserRepository;

public class MaintenanceSyncWorker extends Worker {
    public MaintenanceSyncWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        String uid = getInputData().getString("uid");
        FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        if (uid == null || current == null || !uid.equals(current.getUid())) {
            return Result.failure();
        }
        Context context = getApplicationContext();
        SyncStatus.write(context, uid, "Sincronizando…");
        boolean profileOk = new UserRepository(context, uid).synchronizeBlocking();
        boolean complete = profileOk;
        boolean retry = !profileOk;
        String message = profileOk ? "" : "El perfil sigue pendiente de sincronizar.";
        try {
            complete &= new MaintenanceRepository(context, uid).synchronizeBlocking();
        } catch (IOException exception) {
            complete = false;
            retry |= retryable(exception);
            message = describe(exception);
        }
        try {
            complete &= new RecordRepository(context, uid).synchronizeBlocking();
        } catch (IOException exception) {
            complete = false;
            retry |= retryable(exception);
            message = describe(exception);
        }
        ReminderWorker.checkSoon(context);
        if (complete) {
            SyncStatus.write(context, uid, "Datos sincronizados");
            return Result.success();
        }
        if (message.isEmpty()) {
            message = "Hay cambios locales nuevos. Se reintentará la sincronización.";
            retry = true;
        }
        SyncStatus.write(context, uid, message);
        Data output = new Data.Builder().putString("message", message).build();
        return retry ? Result.retry() : Result.failure(output);
    }

    private boolean retryable(IOException exception) {
        Log.w(
                "RoadGuardSync",
                "Sincronización incompleta: " + exception.getClass().getSimpleName());
        return !(exception instanceof ApiException) || ((ApiException) exception).isRetryable();
    }

    private String describe(IOException exception) {
        if (exception instanceof ApiException) {
            return exception.getMessage();
        }
        return "Sin conexión con el servicio. Los cambios siguen guardados y se reintentarán.";
    }
}
