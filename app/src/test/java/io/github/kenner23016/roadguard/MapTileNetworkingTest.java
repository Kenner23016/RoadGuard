package io.github.kenner23016.roadguard;

import io.github.kenner23016.roadguard.ui.maps.MapTileNetworking;
import java.io.File;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class MapTileNetworkingTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void tileRequestsIdentifyRoadGuardAndHonorServerCacheHeaders() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.start();
            server.enqueue(
                    new MockResponse()
                            .addHeader("Cache-Control", "public, max-age=604800")
                            .addHeader("Content-Type", "image/png")
                            .setBody("tile"));
            File directory = folder.newFolder("tiles");
            OkHttpClient client = MapTileNetworking.createClient(directory, "1.1.2");
            try {
                Request request =
                        new Request.Builder().url(server.url("/17/32927/60389.png")).build();
                try (Response response = client.newCall(request).execute()) {
                    assertEquals(200, response.code());
                    assertEquals("tile", response.body().string());
                }
                try (Response response = client.newCall(request).execute()) {
                    assertNotNull(response.cacheResponse());
                    assertEquals("tile", response.body().string());
                }
                assertEquals(1, server.getRequestCount());
                var sent = server.takeRequest();
                assertTrue(sent.getHeader("User-Agent").startsWith("RoadGuard/1.1.2"));
                assertNull(sent.getHeader("Cache-Control"));
                assertNull(sent.getHeader("Pragma"));
                assertNull(sent.getHeader("Authorization"));
            } finally {
                client.cache().close();
                client.connectionPool().evictAll();
                client.dispatcher().executorService().shutdown();
            }
        }
    }
}
