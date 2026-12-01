package io.github.kenner23016.roadguard.data.repository;

import android.content.Context;
import android.util.Log;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Source;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import io.github.kenner23016.roadguard.data.local.dao.UserDao;
import io.github.kenner23016.roadguard.data.local.database.RoadGuardDatabase;
import io.github.kenner23016.roadguard.data.local.entity.UserEntity;
import io.github.kenner23016.roadguard.data.sync.MaintenanceSyncScheduler;

/** Room primero; la contraseña permanece exclusivamente en Firebase Authentication. */
public final class UserRepository {
    public interface Callback {
        void onProfile(UserEntity user);
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final Context context;
    private final String uid;
    private final UserDao dao;
    private final FirebaseFirestore cloud = FirebaseFirestore.getInstance();

    public UserRepository(Context context, String uid) {
        this.context = context.getApplicationContext();
        this.uid = uid;
        dao = RoadGuardDatabase.get(this.context).userDao();
    }

    public void loadLocal(Callback callback) {
        IO.execute(() -> callback.onProfile(dao.find(uid)));
    }

    public void saveName(String name, String email, Runnable completed) {
        IO.execute(
                () -> {
                    UserEntity existing = dao.find(uid);
                    UserEntity user = existing == null ? new UserEntity() : existing;
                    user.id = uid;
                    user.nombreCompleto = name;
                    user.correo = email == null ? "" : email;
                    user.fechaActualizacion =
                            Math.max(System.currentTimeMillis(), user.fechaActualizacion + 1);
                    user.pendiente = true;
                    dao.save(user);
                    if (completed != null) completed.run();
                    MaintenanceSyncScheduler.schedule(context, uid);
                });
    }

    /** Importar el perfil inicial del registro para permitir su recuperación offline. */
    public void saveRegistration(String name, String email, Runnable completed) {
        saveName(name, email, completed);
    }

    /** Ejecutar en el Worker, nunca en el hilo principal. */
    public boolean synchronizeBlocking() {
        FirebaseUser auth = FirebaseAuth.getInstance().getCurrentUser();
        if (auth == null || !uid.equals(auth.getUid())) return false;
        try {
            UserEntity local = dao.find(uid);
            if (local != null && local.pendiente) {
                Map<String, Object> values = new HashMap<>();
                values.put("id", uid);
                values.put("nombreCompleto", local.nombreCompleto);
                values.put("correo", auth.getEmail());
                values.put("fechaActualizacion", FieldValue.serverTimestamp());
                // No sobrescribir fechaCreacion si el documento ya existe.
                DocumentSnapshot existing =
                        Tasks.await(
                                cloud.collection("usuarios").document(uid).get(Source.SERVER),
                                15,
                                TimeUnit.SECONDS);
                if (!existing.exists()) values.put("fechaCreacion", FieldValue.serverTimestamp());
                Tasks.await(
                        cloud.collection("usuarios").document(uid).set(values, SetOptions.merge()),
                        15,
                        TimeUnit.SECONDS);
                dao.markSynchronized(uid, local.fechaActualizacion);
            }
            // No reemplazar ediciones locales pendientes por una descarga antigua.
            DocumentSnapshot server =
                    Tasks.await(
                            cloud.collection("usuarios").document(uid).get(Source.SERVER),
                            15,
                            TimeUnit.SECONDS);
            UserEntity current = dao.find(uid);
            if (server.exists() && (current == null || !current.pendiente)) {
                String remoteName = server.getString("nombreCompleto");
                if (remoteName != null) {
                    UserEntity cached = current == null ? new UserEntity() : current;
                    cached.id = uid;
                    cached.nombreCompleto = remoteName;
                    cached.correo = auth.getEmail() == null ? "" : auth.getEmail();
                    cached.pendiente = false;
                    // Servidor es autoritativo después de sincronizar.
                    dao.save(cached);
                }
            }
            UserEntity remaining = dao.find(uid);
            return remaining == null || !remaining.pendiente;
        } catch (Exception e) {
            Log.w("RoadGuardUserSync", "Se reintentará sincronización de perfil", e);
            return false;
        }
    }
}
