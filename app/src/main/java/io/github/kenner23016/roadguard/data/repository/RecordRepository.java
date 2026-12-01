package io.github.kenner23016.roadguard.data.repository;

import android.content.Context;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;
import io.github.kenner23016.roadguard.data.local.dao.RecordDao;
import io.github.kenner23016.roadguard.data.local.database.RoadGuardDatabase;
import io.github.kenner23016.roadguard.data.remote.ApiClients;
import io.github.kenner23016.roadguard.data.remote.ApiException;
import io.github.kenner23016.roadguard.data.remote.RoadGuardApiClient;
import io.github.kenner23016.roadguard.data.sync.MaintenanceSyncScheduler;

public class RecordRepository {
    public interface Result {
        void done(List<RecordEntity> values);
    }

    public static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final RoadGuardDatabase database;
    private final RecordDao dao;
    private final String uid;
    private final Context context;

    public RecordRepository(Context context, String uid) {
        this.context = context.getApplicationContext();
        this.uid = uid;
        database = RoadGuardDatabase.get(this.context);
        dao = database.recordDao();
    }

    public void list(Result callback) {
        IO.execute(() -> callback.done(dao.list(uid)));
    }

    public void save(RecordEntity item, Runnable completed) {
        IO.execute(
                () -> {
                    saveBlocking(item);
                    MaintenanceSyncScheduler.schedule(context, uid);
                    if (completed != null) {
                        completed.run();
                    }
                });
    }

    public void saveBlocking(RecordEntity item) {
        item.usuarioId = uid;
        if (item.id.isEmpty()) {
            item.id = UUID.randomUUID().toString();
        }
        item.revision = Math.max(System.currentTimeMillis(), item.revision + 1);
        item.pendiente = true;
        dao.save(item);
    }

    public boolean synchronizeBlocking() throws IOException {
        RoadGuardApiClient api = ApiClients.forUser(uid);
        ApiException pendingFailure = null;
        for (RecordEntity item : dao.pending(uid)) {
            if (item.tipo.equals("VIAJE_ACTIVO")) {
                continue;
            }
            try {
                api.saveRecord(item);
                dao.ack(uid, item.id, item.revision);
            } catch (ApiException exception) {
                if (exception.isRetryable() || exception.statusCode() == 401) {
                    throw exception;
                }
                pendingFailure = exception;
            }
        }
        for (RecordEntity remote : api.records()) {
            api.requireCurrentUser();
            database.runInTransaction(
                    () -> {
                        RecordEntity local = dao.find(uid, remote.id);
                        if (local != null
                                && (local.pendiente || local.revision > remote.revision)) {
                            return;
                        }
                        remote.pendiente = false;
                        dao.save(remote);
                    });
        }
        if (pendingFailure != null) {
            throw pendingFailure;
        }
        for (RecordEntity item : dao.pending(uid)) {
            if (!item.tipo.equals("VIAJE_ACTIVO")) {
                return false;
            }
        }
        return true;
    }
}
