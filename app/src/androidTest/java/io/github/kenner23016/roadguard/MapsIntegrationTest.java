package io.github.kenner23016.roadguard;

import android.graphics.Bitmap;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import io.github.kenner23016.roadguard.ui.maps.MapsActivity;
import io.github.kenner23016.roadguard.ui.maps.OfficeMap;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.maplibre.android.maps.MapView;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MapsIntegrationTest {
    @Test
    public void openStreetMapLoadsAtTheOriginalOfficeLocation() throws Exception {
        CountDownLatch rendered = new CountDownLatch(1);
        try (ActivityScenario<MapsActivity> scenario =
                ActivityScenario.launch(MapsActivity.class)) {
            scenario.onActivity(
                    activity -> {
                        MapView view = activity.findViewById(R.id.mapView);
                        view.addOnDidFinishRenderingMapListener(
                                fully -> {
                                    if (fully
                                            && activity.findViewById(R.id.mapStatusPanel)
                                                            .getVisibility()
                                                    == View.GONE) {
                                        rendered.countDown();
                                    }
                                });
                        if (activity.findViewById(R.id.mapStatusPanel).getVisibility()
                                == View.GONE) {
                            rendered.countDown();
                        }
                    });
            assertTrue("OpenStreetMap no terminó de cargar", rendered.await(45, TimeUnit.SECONDS));
            CountDownLatch checked = new CountDownLatch(1);
            scenario.onActivity(
                    activity -> {
                        MapView view = activity.findViewById(R.id.mapView);
                        view.getMapAsync(
                                map -> {
                                    assertEquals(0, map.getPrefetchZoomDelta());
                                    assertEquals(1, map.getMarkers().size());
                                    assertEquals(
                                            13.9924,
                                            map.getMarkers().get(0).getPosition().getLatitude(),
                                            0.00001);
                                    assertEquals(
                                            -89.5633,
                                            map.getMarkers().get(0).getPosition().getLongitude(),
                                            0.00001);
                                    assertEquals(
                                            OfficeMap.ZOOM, map.getCameraPosition().zoom, 0.01);
                                    assertNotNull(map.getStyle().getSource("osm"));
                                    assertEquals(
                                            View.VISIBLE,
                                            activity.findViewById(R.id.mapAttribution)
                                                    .getVisibility());
                                    checked.countDown();
                                });
                    });
            assertTrue(checked.await(10, TimeUnit.SECONDS));
            Bitmap screenshot =
                    InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
            assertNotNull(screenshot);
            File folder =
                    InstrumentationRegistry.getInstrumentation()
                            .getTargetContext()
                            .getExternalFilesDir("test-evidence");
            assertNotNull(folder);
            try (FileOutputStream output =
                    new FileOutputStream(new File(folder, "osm-office-map.png"))) {
                assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output));
            }
            scenario.recreate();
            CountDownLatch recreated = new CountDownLatch(1);
            scenario.onActivity(
                    activity -> {
                        MapView view = activity.findViewById(R.id.mapView);
                        view.getMapAsync(
                                map ->
                                        map.getStyle(
                                                style -> {
                                                    assertNotNull(style.getSource("osm"));
                                                    recreated.countDown();
                                                }));
                    });
            assertTrue(recreated.await(30, TimeUnit.SECONDS));
        }
    }
}
