package io.github.kenner23016.roadguard;

import android.content.Context;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.work.WorkManager;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import io.github.kenner23016.roadguard.core.validation.VehicleStats;
import io.github.kenner23016.roadguard.data.local.database.RoadGuardDatabase;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;
import io.github.kenner23016.roadguard.data.remote.ApiClients;
import io.github.kenner23016.roadguard.data.repository.RecordRepository;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ApiRecordTypesIntegrationTest {
    @Test
    public void vehiclePreferencesTripsAndExpensesSynchronizeWithTheirOwnFields() throws Exception {
        Bundle arguments = InstrumentationRegistry.getArguments();
        String token = arguments.getString("customToken");
        String uid = arguments.getString("testUid");
        Assume.assumeTrue(token != null && uid != null && uid.startsWith("roadguard-integration-"));
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        FirebaseAuth auth = FirebaseAuth.getInstance();
        Tasks.await(auth.signInWithCustomToken(token), 60, TimeUnit.SECONDS);
        RecordRepository repository = new RecordRepository(context, uid);
        RoadGuardDatabase database = RoadGuardDatabase.get(context);
        long baseline = System.currentTimeMillis() - 10000;
        RecordEntity vehicle = row("VEHICULO", "Kia", baseline);
        vehicle.id = "vehicle_" + uid;
        vehicle.cantidad = 50000;
        RecordEntity preferences = row("PREFERENCIAS", "", baseline);
        preferences.id = "preferences_" + uid;
        preferences.cantidad = 7;
        preferences.distancia = 250;
        RecordEntity trip = row("VIAJE", "Viaje QA", baseline + 1000);
        trip.fin = baseline + 3000;
        trip.distancia = 10000;
        RecordEntity expense = row("GASTO", "Parqueo QA", baseline + 4000);
        expense.centavos = 250;
        RecordEntity fuel = row("GASOLINA", "Gasolina QA", baseline + 5000);
        fuel.centavos = 1234;
        fuel.cantidad = 4.25;
        RecordEntity[] records = {vehicle, preferences, trip, expense, fuel};
        try {
            CountDownLatch saved = new CountDownLatch(records.length);
            for (RecordEntity record : records) {
                repository.save(record, saved::countDown);
            }
            assertTrue(saved.await(15, TimeUnit.SECONDS));
            assertTrue(repository.synchronizeBlocking());
            List<RecordEntity> remote = ApiClients.forUser(uid).records();
            for (RecordEntity record : records) {
                assertFalse(database.recordDao().find(uid, record.id).pendiente);
                RecordEntity actual =
                        remote.stream()
                                .filter(item -> item.id.equals(record.id))
                                .findFirst()
                                .orElseThrow();
                assertEquals(record.tipo, actual.tipo);
                assertEquals(record.centavos, actual.centavos);
                assertEquals(record.cantidad, actual.cantidad, 0.001);
                assertEquals(record.distancia, actual.distancia, 0.001);
            }
            assertEquals(50010, VehicleStats.odometer(database.recordDao().list(uid)), 0.001);
            preferences.cantidad = -1;
            preferences.distancia = 100;
            CountDownLatch edited = new CountDownLatch(1);
            repository.save(preferences, edited::countDown);
            assertTrue(edited.await(15, TimeUnit.SECONDS));
            assertTrue(repository.synchronizeBlocking());
            RecordEntity updated =
                    ApiClients.forUser(uid).records().stream()
                            .filter(item -> item.id.equals(preferences.id))
                            .findFirst()
                            .orElseThrow();
            assertEquals(-1, updated.cantidad, 0.001);
            assertEquals(100, updated.distancia, 0.001);
            // A legacy invalid row remains editable; it must not block the valid rows.
            expense.nombre = "AB";
            fuel.centavos = 1235;
            CountDownLatch legacySaved = new CountDownLatch(2);
            repository.save(expense, legacySaved::countDown);
            repository.save(fuel, legacySaved::countDown);
            assertTrue(legacySaved.await(15, TimeUnit.SECONDS));
            io.github.kenner23016.roadguard.data.remote.ApiException invalid =
                    assertThrows(
                            io.github.kenner23016.roadguard.data.remote.ApiException.class,
                            repository::synchronizeBlocking);
            assertEquals(400, invalid.statusCode());
            assertTrue(database.recordDao().find(uid, expense.id).pendiente);
            assertFalse(database.recordDao().find(uid, fuel.id).pendiente);
            expense.nombre = "Parqueo corregido QA";
            CountDownLatch repaired = new CountDownLatch(1);
            repository.save(expense, repaired::countDown);
            assertTrue(repaired.await(15, TimeUnit.SECONDS));
            assertTrue(repository.synchronizeBlocking());
            assertFalse(database.recordDao().find(uid, expense.id).pendiente);

        } finally {
            WorkManager.getInstance(context)
                    .cancelUniqueWork("roadguard_sync_" + uid)
                    .getResult()
                    .get(10, TimeUnit.SECONDS);
            if (auth.getCurrentUser() != null && uid.equals(auth.getUid())) {
                Tasks.await(auth.getCurrentUser().delete(), 30, TimeUnit.SECONDS);
            }
        }
    }

    private RecordEntity row(String type, String name, long time) {
        RecordEntity item = new RecordEntity();
        item.tipo = type;
        item.nombre = name;
        item.fecha = time;
        return item;
    }
}
