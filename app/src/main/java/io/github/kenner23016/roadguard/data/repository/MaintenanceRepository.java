package io.github.kenner23016.roadguard.data.repository;

import android.content.Context;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import io.github.kenner23016.roadguard.data.local.database.RoadGuardDatabase;
import io.github.kenner23016.roadguard.data.local.dao.MaintenanceDao;
import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;
import io.github.kenner23016.roadguard.data.remote.ApiClients;
import io.github.kenner23016.roadguard.data.remote.ApiException;
import io.github.kenner23016.roadguard.data.remote.RoadGuardApiClient;
import io.github.kenner23016.roadguard.data.sync.MaintenanceSyncScheduler;
import io.github.kenner23016.roadguard.data.sync.ReminderWorker;

public class MaintenanceRepository {
    public interface Result<T> {
        void done(T result);
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final Context context;
    private final RoadGuardDatabase database;
    private final MaintenanceDao dao;
    private final String uid;

    public MaintenanceRepository(Context context, String uid) {
        this.context = context.getApplicationContext();
        this.uid = uid;
        database = RoadGuardDatabase.get(this.context);
        dao = database.maintenanceDao();
    }

    public void list(Result<List<MaintenanceEntity>> callback) {
        IO.execute(() -> callback.done(dao.listVisible(uid)));
    }

    public void save(MaintenanceEntity item, Runnable completed) {
        IO.execute(
                () -> {
                    item.usuarioId = uid;
                    if (item.id == null || item.id.isEmpty()) {
                        item.id = UUID.randomUUID().toString();
                    }
                    long now = System.currentTimeMillis();
                    if (item.fechaCreacion == 0) {
                        item.fechaCreacion = now;
                    }
                    item.fechaActualizacion =
                            Math.max(
                                    item.fechaCreacion, Math.max(now, item.fechaActualizacion + 1));
                    item.pendiente = true;
                    dao.save(item);
                    ReminderWorker.checkSoon(context);
                    if (completed != null) {
                        completed.run();
                    }
                    requestSync();
                });
    }

    public void remove(MaintenanceEntity item, Runnable completed) {
        item.eliminado = true;
        save(item, completed);
    }

    public void requestSync() {
        MaintenanceSyncScheduler.schedule(context, uid);
    }

    /** The pending revision is cleared only after an API acknowledgement. */
    public boolean synchronizeBlocking() throws IOException {
        RoadGuardApiClient api = ApiClients.forUser(uid);
        ApiException pendingFailure = null;
        for (MaintenanceEntity item : dao.listPending(uid)) {
            try {
                api.saveMaintenance(item);
                dao.markSynchronized(item.id, uid, item.fechaActualizacion);
            } catch (ApiException exception) {
                if (exception.isRetryable() || exception.statusCode() == 401) {
                    throw exception;
                }
                // Preserve this row while allowing other records to synchronize.
                pendingFailure = exception;
            }
        }
        for (MaintenanceEntity remote : api.maintenance()) {
            api.requireCurrentUser();
            database.runInTransaction(
                    () -> {
                        MaintenanceEntity local = dao.find(remote.id, uid);
                        if (local != null
                                && (local.pendiente
                                        || local.fechaActualizacion > remote.fechaActualizacion)) {
                            return;
                        }
                        remote.pendiente = false;
                        dao.save(remote);
                    });
        }
        if (pendingFailure != null) {
            throw pendingFailure;
        }
        return dao.listPending(uid).isEmpty();
    }

    public void syncPending(Runnable done) {
        requestSync();
        if (done != null) {
            done.run();
        }
    }

    public void loadRemote(Runnable done) {
        requestSync();
        if (done != null) {
            done.run();
        }
    }
}
