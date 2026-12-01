package io.github.kenner23016.roadguard.data.sync;

import android.app.*;
import android.content.*;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.*;
import com.google.firebase.auth.FirebaseAuth;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;
import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.data.local.database.RoadGuardDatabase;
import io.github.kenner23016.roadguard.data.local.entity.*;
import io.github.kenner23016.roadguard.core.validation.VehicleStats;

public class ReminderWorker extends Worker {
    public ReminderWorker(@NonNull Context c, @NonNull WorkerParameters p) {
        super(c, p);
    }

    public static void schedule(Context c) {
        WorkManager.getInstance(c)
                .enqueueUniquePeriodicWork(
                        "maintenance_reminders",
                        ExistingPeriodicWorkPolicy.KEEP,
                        new PeriodicWorkRequest.Builder(ReminderWorker.class, 6, TimeUnit.HOURS)
                                .build());
    }

    public static void checkSoon(Context c) {
        WorkManager.getInstance(c)
                .enqueueUniqueWork(
                        "reminders_now",
                        ExistingWorkPolicy.REPLACE,
                        new OneTimeWorkRequest.Builder(ReminderWorker.class).build());
    }

    @NonNull
    @Override
    public Result doWork() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return Result.success();
        Context c = getApplicationContext();
        RoadGuardDatabase db = RoadGuardDatabase.get(c);
        List<RecordEntity> records = db.recordDao().list(uid);
        int days = 3, advance = 100;
        for (RecordEntity e : records)
            if (e.tipo.equals("PREFERENCIAS")) {
                days = (int) e.cantidad;
                advance = (int) e.distancia;
            }
        double odo = VehicleStats.odometer(records);
        c.getSystemService(NotificationManager.class)
                .createNotificationChannel(
                        new NotificationChannel(
                                "reminders",
                                "Próximos mantenimientos",
                                NotificationManager.IMPORTANCE_DEFAULT));
        if (!NotificationManagerCompat.from(c).areNotificationsEnabled()) return Result.success();
        android.content.SharedPreferences sent = c.getSharedPreferences("reminder_delivery", 0);
        for (MaintenanceEntity m : db.maintenanceDao().listVisible(uid)) {
            String key = uid + "_" + m.id;
            String version =
                    m.fechaProxima + "_" + m.kilometrajeProximo + "_" + days + "_" + advance;
            if (!VehicleStats.due(
                    m.fechaProxima, m.kilometrajeProximo, LocalDate.now(), odo, days, advance)) {
                sent.edit().remove(key).apply();
                continue;
            }
            if (version.equals(sent.getString(key, ""))) continue;
            Intent open =
                    new Intent(
                                    c,
                                    io.github.kenner23016.roadguard.ui.maintenance
                                            .MaintenanceFormActivity.class)
                            .putExtra("id", m.id);
            PendingIntent pending =
                    PendingIntent.getActivity(
                            c,
                            key.hashCode(),
                            open,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            try {
                NotificationManagerCompat.from(c)
                        .notify(
                                key.hashCode(),
                                new NotificationCompat.Builder(c, "reminders")
                                        .setSmallIcon(R.drawable.ic_notice)
                                        .setContentTitle("Mantenimiento próximo o vencido")
                                        .setContentText(m.nombre)
                                        .setContentIntent(pending)
                                        .setAutoCancel(true)
                                        .build());
                sent.edit().putString(key, version).apply();
            } catch (SecurityException ignored) {
            }
        }
        return Result.success();
    }
}
