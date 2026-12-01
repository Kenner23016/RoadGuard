package io.github.kenner23016.roadguard;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.work.WorkManager;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import io.github.kenner23016.roadguard.data.local.database.RoadGuardDatabase;
import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;
import io.github.kenner23016.roadguard.data.remote.ApiClients;
import io.github.kenner23016.roadguard.data.remote.RoadGuardApiClient;
import io.github.kenner23016.roadguard.data.repository.MaintenanceRepository;
import io.github.kenner23016.roadguard.data.repository.RecordRepository;
import io.github.kenner23016.roadguard.ui.home.HomeActivity;

/** Explicitly opt-in: a newly generated QA identity is required for live EC2 checks. */
@RunWith(AndroidJUnit4.class)
public class ApiSyncIntegrationTest {
    @Test
    public void offlineSaveThenLiveApiRoundTripAndLogicalDeletion() throws Exception {
        Bundle arguments = InstrumentationRegistry.getArguments();
        String customToken = arguments.getString("customToken");
        String uid = arguments.getString("testUid");
        Assume.assumeTrue(
                customToken != null && uid != null && uid.startsWith("roadguard-integration-"));
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        FirebaseAuth auth = FirebaseAuth.getInstance();
        Tasks.await(auth.signInWithCustomToken(customToken), 60, TimeUnit.SECONDS);
        assertEquals(uid, auth.getUid());
        RoadGuardDatabase database = RoadGuardDatabase.get(context);
        MaintenanceRepository maintenance = new MaintenanceRepository(context, uid);
        RecordRepository records = new RecordRepository(context, uid);
        RoadGuardApiClient api = ApiClients.forUser(uid);
        MaintenanceEntity service = new MaintenanceEntity();
        service.nombre = "Mantenimiento QA API";
        service.costoCentavos = 2500;
        RecordEntity fuel = new RecordEntity();
        fuel.tipo = "GASOLINA";
        fuel.nombre = "Gasolina QA API";
        fuel.fecha = System.currentTimeMillis();
        fuel.centavos = 1549;
        fuel.cantidad = 5.5;
        try {
            shell("svc wifi disable");
            shell("svc data disable");
            waitForNetwork(context, false);
            CountDownLatch localSaves = new CountDownLatch(2);
            maintenance.save(service, localSaves::countDown);
            records.save(fuel, localSaves::countDown);
            assertTrue(localSaves.await(15, TimeUnit.SECONDS));
            assertTrue(database.maintenanceDao().find(service.id, uid).pendiente);
            assertTrue(database.recordDao().find(uid, fuel.id).pendiente);
        } finally {
            shell("svc wifi enable");
            shell("svc data enable");
        }
        try {
            waitForNetwork(context, true);
            assertTrue(maintenance.synchronizeBlocking());
            assertTrue(records.synchronizeBlocking());
            assertFalse(database.maintenanceDao().find(service.id, uid).pendiente);
            assertFalse(database.recordDao().find(uid, fuel.id).pendiente);
            assertTrue(
                    api.maintenance().stream()
                            .anyMatch(
                                    item ->
                                            item.id.equals(service.id)
                                                    && item.costoCentavos == 2500));
            assertTrue(
                    api.records().stream()
                            .anyMatch(item -> item.id.equals(fuel.id) && item.centavos == 1549));

            // Confirmed deletion includes a revision update and reaches the cloud as a tombstone.
            CountDownLatch deletedLocally = new CountDownLatch(2);
            maintenance.remove(service, deletedLocally::countDown);
            fuel.eliminado = true;
            records.save(fuel, deletedLocally::countDown);
            assertTrue(deletedLocally.await(15, TimeUnit.SECONDS));
            assertTrue(maintenance.synchronizeBlocking());
            assertTrue(records.synchronizeBlocking());
            assertTrue(
                    api.maintenance().stream()
                            .anyMatch(item -> item.id.equals(service.id) && item.eliminado));
            assertTrue(
                    api.records().stream()
                            .anyMatch(item -> item.id.equals(fuel.id) && item.eliminado));
            assertFalse(database.maintenanceDao().find(service.id, uid).pendiente);
            assertFalse(database.recordDao().find(uid, fuel.id).pendiente);

            try (ActivityScenario<HomeActivity> scenario =
                    ActivityScenario.launch(HomeActivity.class)) {
                scenario.onActivity(
                        activity -> {
                            assertNotNull(activity.findViewById(R.id.btnMapa));
                            assertNotNull(activity.findViewById(R.id.btnMantenimientos));
                        });
            }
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

    private void shell(String command) throws Exception {
        ParcelFileDescriptor descriptor =
                InstrumentationRegistry.getInstrumentation()
                        .getUiAutomation()
                        .executeShellCommand(command);
        try (InputStream input = new ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
            while (input.read() != -1) {
                // Wait for the emulator network command to finish.
            }
        }
    }

    private void waitForNetwork(Context context, boolean expected) throws Exception {
        ConnectivityManager manager = context.getSystemService(ConnectivityManager.class);
        long deadline = System.currentTimeMillis() + 45000;
        do {
            NetworkCapabilities capabilities =
                    manager.getNetworkCapabilities(manager.getActiveNetwork());
            boolean available =
                    capabilities != null
                            && capabilities.hasCapability(
                                    NetworkCapabilities.NET_CAPABILITY_INTERNET);
            if (available == expected) {
                return;
            }
            Thread.sleep(500);
        } while (System.currentTimeMillis() < deadline);
        fail("El estado de la red no cambió al esperado");
    }
}
