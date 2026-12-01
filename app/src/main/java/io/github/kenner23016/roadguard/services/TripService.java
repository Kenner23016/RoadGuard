package io.github.kenner23016.roadguard.services;

import android.app.*;
import android.content.*;
import android.location.*;
import android.os.*;
import androidx.core.app.NotificationCompat;
import com.google.firebase.auth.FirebaseAuth;
import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;
import io.github.kenner23016.roadguard.data.local.database.RoadGuardDatabase;
import io.github.kenner23016.roadguard.data.repository.RecordRepository;
import io.github.kenner23016.roadguard.data.sync.*;
import java.util.Locale;

/** Mantiene la captura GPS con una notificación y guarda avances del viaje en Room. */
public class TripService extends Service implements LocationListener {
    private LocationManager manager;
    private Location previous;
    private RecordEntity trip;
    private String uid;
    private RecordRepository repo;
    private boolean stopping;

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        if (i == null) return START_NOT_STICKY;
        String owner = i.getStringExtra("uid");
        if (owner == null || !owner.equals(FirebaseAuth.getInstance().getUid())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        boolean stop = "STOP".equals(i.getAction());
        if (uid != null && !uid.equals(owner)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        uid = owner;
        if (stop) {
            finishTrip();
            return START_NOT_STICKY;
        }
        if (repo != null) return START_NOT_STICKY;
        // Android requiere una notificación visible mientras se captura la ubicación.
        getSystemService(NotificationManager.class)
                .createNotificationChannel(
                        new NotificationChannel(
                                "trip", "Viaje en curso", NotificationManager.IMPORTANCE_LOW));
        startForeground(42, notification("Esperando una posición GPS precisa…"));
        repo = new RecordRepository(this, uid);

        // Recupera el avance local o crea el registro del nuevo viaje.
        RecordRepository.IO.execute(
                () -> {
                    trip = RoadGuardDatabase.get(this).recordDao().find(uid, "active_" + uid);
                    if (trip == null || !trip.tipo.equals("VIAJE_ACTIVO") || trip.eliminado) {
                        trip = new RecordEntity();
                        trip.id = "active_" + uid;
                        trip.tipo = "VIAJE_ACTIVO";
                        trip.fecha = System.currentTimeMillis();
                        trip.nombre = "Viaje";
                    }
                    repo.saveBlocking(trip);
                    new Handler(Looper.getMainLooper())
                            .post(
                                    () -> {
                                        if (stopping) return;
                                        manager =
                                                (LocationManager)
                                                        getSystemService(LOCATION_SERVICE);
                                        try {
                                            manager.requestLocationUpdates(
                                                    LocationManager.GPS_PROVIDER, 3000, 3, this);
                                        } catch (SecurityException e) {
                                            finishTrip();
                                        }
                                    });
                });
        return START_NOT_STICKY;
    }

    // La notificación permite volver a la app o terminar el viaje.
    private Notification notification(String message) {
        Intent open =
                new Intent(this, io.github.kenner23016.roadguard.ui.modules.ModulesActivity.class)
                        .putExtra("module", 3);
        PendingIntent content =
                PendingIntent.getActivity(
                        this,
                        42,
                        open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, TripService.class).setAction("STOP").putExtra("uid", uid);
        PendingIntent end =
                PendingIntent.getService(
                        this,
                        43,
                        stop,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, "trip")
                .setSmallIcon(R.drawable.ic_trip)
                .setContentTitle("RoadGuard · Viaje en curso")
                .setContentText(message)
                .setOngoing(true)
                .setContentIntent(content)
                .addAction(R.drawable.ic_trip, "Terminar viaje", end)
                .build();
    }

    // Valida cada posición y acumula únicamente desplazamientos GPS aceptables.
    @Override
    public void onLocationChanged(Location value) {
        if (stopping || !uid.equals(FirebaseAuth.getInstance().getUid())) {
            finishTrip();
            return;
        }
        Location point = new Location(value);
        if (!point.hasAccuracy()
                || point.getAccuracy() > 35
                || SystemClock.elapsedRealtimeNanos() - point.getElapsedRealtimeNanos()
                        > 15000000000L) return;
        RecordRepository.IO.execute(
                () -> {
                    if (trip == null) return;
                    if (previous != null) {
                        double seconds =
                                (point.getElapsedRealtimeNanos()
                                                - previous.getElapsedRealtimeNanos())
                                        / 1e9;
                        double distance = previous.distanceTo(point);
                        // Ignore long signal gaps, GPS jumps and stationary jitter; accuracy is
                        // approximate.
                        if (seconds > 0
                                && seconds <= 60
                                && distance / seconds <= 65
                                && distance
                                        >= Math.max(
                                                5,
                                                Math.min(
                                                        15,
                                                        (previous.getAccuracy()
                                                                        + point.getAccuracy())
                                                                / 2))) {
                            trip.distancia += distance;
                        } else if (seconds > 0
                                && seconds <= 60
                                && distance
                                        < Math.max(
                                                5,
                                                Math.min(
                                                        15,
                                                        (previous.getAccuracy()
                                                                        + point.getAccuracy())
                                                                / 2))) return;
                    }
                    previous = point;
                    trip.fin = System.currentTimeMillis();
                    repo.saveBlocking(trip);
                    getSystemService(NotificationManager.class)
                            .notify(
                                    42,
                                    notification(
                                            String.format(
                                                    Locale.US,
                                                    "%.2f km · Capturando con GPS",
                                                    trip.distancia / 1000)));
                });
    }

    // Archiva el viaje, programa su sincronización y detiene el servicio.
    private void finishTrip() {
        if (stopping) return;
        stopping = true;
        if (manager != null) manager.removeUpdates(this);
        final String owner = uid;
        RecordRepository.IO.execute(
                () -> {
                    RecordRepository repository =
                            repo == null ? new RecordRepository(this, owner) : repo;
                    RecordEntity active =
                            trip == null
                                    ? RoadGuardDatabase.get(this)
                                            .recordDao()
                                            .find(owner, "active_" + owner)
                                    : trip;
                    if (active != null && active.tipo.equals("VIAJE_ACTIVO") && !active.eliminado) {
                        // Archive under a new id; keep a local tombstone for the reusable active
                        // checkpoint.
                        RecordEntity finished = new RecordEntity();
                        finished.tipo = "VIAJE";
                        finished.nombre =
                                "Viaje del "
                                        + java.time.Instant.ofEpochMilli(active.fecha)
                                                .atZone(java.time.ZoneId.systemDefault())
                                                .toLocalDate();
                        finished.fecha = active.fecha;
                        finished.fin = Math.max(active.fecha, System.currentTimeMillis());
                        finished.distancia = active.distancia;
                        repository.saveBlocking(finished);
                        active.eliminado = true;
                        repository.saveBlocking(active);
                        MaintenanceSyncScheduler.schedule(this, owner);
                        ReminderWorker.checkSoon(this);
                    }
                    new Handler(Looper.getMainLooper())
                            .post(
                                    () -> {
                                        stopForeground(STOP_FOREGROUND_REMOVE);
                                        stopSelf();
                                    });
                });
    }

    @Override
    public void onProviderDisabled(String provider) {
        getSystemService(NotificationManager.class)
                .notify(
                        42,
                        notification(
                                "GPS desactivado. Actívalo para continuar o termina el viaje."));
        previous = null;
    }

    @Override
    public void onDestroy() {
        if (manager != null) manager.removeUpdates(this);
        super.onDestroy();
    }
}
