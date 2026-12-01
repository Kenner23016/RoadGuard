package io.github.kenner23016.roadguard.data.remote;

import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class RoadGuardApiClientTest {
    private MockWebServer server;
    private TestTokens tokens;
    private RoadGuardApiClient client;

    @Before
    public void setup() throws Exception {
        server = new MockWebServer();
        server.start();
        tokens = new TestTokens();
        client =
                new RoadGuardApiClient(
                        RoadGuardApiClient.service(server.url("/api/v1/roadguard/").toString()),
                        tokens,
                        "alice");
    }

    @After
    public void cleanup() throws Exception {
        server.shutdown();
    }

    @Test
    public void expensePayloadUsesIntegerCentsAndOmitsLocalAndOwnershipFields() throws Exception {
        RecordEntity item = expense();
        server.enqueue(json(record("r1", "alice", 10, false)));
        client.saveRecord(item);
        RecordedRequest request = server.takeRequest();
        assertEquals("PUT", request.getMethod());
        assertEquals("/api/v1/roadguard/registros/r1", request.getPath());
        assertEquals("Bearer cached-token", request.getHeader("Authorization"));
        JsonObject payload = JsonParser.parseString(request.getBody().readUtf8()).getAsJsonObject();
        assertEquals(1549L, payload.get("centavos").getAsLong());
        assertFalse(payload.has("id"));
        assertFalse(payload.has("usuarioId"));
        assertFalse(payload.has("pendiente"));
        assertEquals(0, tokens.refreshes);
    }

    @Test
    public void maintenanceSerializesClearedReminderFieldsAsNull() throws Exception {
        MaintenanceEntity item = new MaintenanceEntity();
        item.id = "m1";
        item.usuarioId = "alice";
        item.nombre = "Aceite";
        item.fechaCreacion = 10;
        item.fechaActualizacion = 10;
        server.enqueue(
                json(
                        "{\"id\":\"m1\",\"usuarioId\":\"alice\",\"nombre\":\"Aceite\",\"tipo\":\"PREVENTIVO\",\"fechaActualizacion\":10,\"eliminado\":false}"));
        client.saveMaintenance(item);
        JsonObject payload =
                JsonParser.parseString(server.takeRequest().getBody().readUtf8()).getAsJsonObject();
        assertTrue(payload.get("fechaProxima").isJsonNull());
        assertTrue(payload.get("kilometrajeProximo").isJsonNull());
        assertFalse(payload.has("pendiente"));
    }

    @Test
    public void expiredTokenIsRefreshedOnceAndSameWriteIsRetried() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(json(record("r1", "alice", 10, false)));
        client.saveRecord(expense());
        RecordedRequest first = server.takeRequest();
        RecordedRequest second = server.takeRequest();
        assertEquals(first.getBody().readUtf8(), second.getBody().readUtf8());
        assertEquals("Bearer refreshed-token", second.getHeader("Authorization"));
        assertEquals(1, tokens.refreshes);
    }

    @Test
    public void repeatedUnauthorizedResponseStopsWithoutAnotherRefresh() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setResponseCode(401));
        ApiException error = assertThrows(ApiException.class, () -> client.saveRecord(expense()));
        assertEquals(401, error.statusCode());
        assertFalse(error.isRetryable());
        assertEquals(2, server.getRequestCount());
        assertEquals(1, tokens.refreshes);
    }

    @Test
    public void paginationDownloadsDeletedRowsAndPreservesExactRevisions() throws Exception {
        server.enqueue(
                json(
                        "{\"items\":["
                                + record("r1", "alice", 1795737600123L, true)
                                + "],\"siguienteCursor\":\"r1\"}"));
        server.enqueue(
                json(
                        "{\"items\":["
                                + record("r2", "alice", 1795737600124L, false)
                                + "],\"siguienteCursor\":null}"));
        List<RecordEntity> items = client.records();
        assertEquals(2, items.size());
        assertTrue(items.get(0).eliminado);
        assertEquals(1795737600123L, items.get(0).revision);
        assertEquals("/api/v1/roadguard/registros?limit=100", server.takeRequest().getPath());
        assertTrue(server.takeRequest().getPath().contains("cursor=r1"));
    }

    @Test
    public void repeatedCursorCannotCauseAnEndlessDownload() throws Exception {
        String page = "{\"items\":[],\"siguienteCursor\":\"r1\"}";
        server.enqueue(json(page));
        server.enqueue(json(page));
        assertThrows(IOException.class, () -> client.records());
        assertEquals(2, server.getRequestCount());
    }

    @Test
    public void writeAcknowledgementMustMatchOwnerIdAndRevision() throws Exception {
        server.enqueue(json(record("r1", "bob", 10, false)));
        assertThrows(IOException.class, () -> client.saveRecord(expense()));
        server.enqueue(json(record("other", "alice", 10, false)));
        assertThrows(IOException.class, () -> client.saveRecord(expense()));
        server.enqueue(json(record("r1", "alice", 9, false)));
        assertThrows(IOException.class, () -> client.saveRecord(expense()));
    }

    @Test
    public void downloadRejectsAnotherUsersRecords() throws Exception {
        server.enqueue(
                json(
                        "{\"items\":["
                                + record("r1", "bob", 10, false)
                                + "],\"siguienteCursor\":null}"));
        assertThrows(IOException.class, () -> client.records());
    }

    @Test
    public void conflictAndServiceFailureRemainDifferentForTheWorker() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(409));
        ApiException conflict =
                assertThrows(ApiException.class, () -> client.saveRecord(expense()));
        assertFalse(conflict.isRetryable());
        server.enqueue(new MockResponse().setResponseCode(503));
        ApiException unavailable =
                assertThrows(ApiException.class, () -> client.saveRecord(expense()));
        assertTrue(unavailable.isRetryable());
    }

    @Test
    public void changedSessionPreventsSendingARequest() throws Exception {
        tokens.active = false;
        assertThrows(ApiException.class, () -> client.saveRecord(expense()));
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS));
    }

    @Test
    public void invalidOldRowsStayLocalWithoutSendingAnUnacceptableRequest() throws Exception {
        RecordEntity row = expense();
        row.nombre = "AB";
        ApiException error = assertThrows(ApiException.class, () -> client.saveRecord(row));
        assertEquals(400, error.statusCode());
        assertTrue(error.getMessage().contains("entre 3 y 200"));
        assertTrue(row.pendiente);
        assertEquals(0, server.getRequestCount());
    }

    @Test
    public void validationResponseUsesTheApiMessageAndReadableFieldNames() throws Exception {
        server.enqueue(
                new MockResponse()
                        .setResponseCode(400)
                        .addHeader("Content-Type", "application/json")
                        .setBody(
                                "{\"codigo\":\"DATOS_INVALIDOS\",\"mensaje\":\"Hay campos inválidos\",\"campos\":{\"centavos\":\"must be positive\",\"fecha\":\"must be positive\"}}"));
        ApiException error = assertThrows(ApiException.class, () -> client.saveRecord(expense()));
        assertTrue(error.getMessage().contains("Hay campos inválidos"));
        assertTrue(error.getMessage().contains("monto, fecha"));
        assertFalse(error.isRetryable());
    }

    @Test
    public void unexpectedErrorBodyKeepsTheSafeStatusMessage() throws Exception {
        server.enqueue(
                new MockResponse().setResponseCode(400).setBody("<html>proxy failure</html>"));
        ApiException error = assertThrows(ApiException.class, () -> client.saveRecord(expense()));
        assertFalse(error.getMessage().contains("<html>"));
        assertEquals(400, error.statusCode());
    }

    private MockResponse json(String body) {
        return new MockResponse().addHeader("Content-Type", "application/json").setBody(body);
    }

    private RecordEntity expense() {
        RecordEntity item = new RecordEntity();
        item.id = "r1";
        item.usuarioId = "alice";
        item.tipo = "GASOLINA";
        item.nombre = "Gasolina";
        item.centavos = 1549;
        item.revision = 10;
        item.fecha = 10;
        item.pendiente = true;
        return item;
    }

    private String record(String id, String owner, long revision, boolean deleted) {
        return "{\"id\":\""
                + id
                + "\",\"usuarioId\":\""
                + owner
                + "\",\"tipo\":\"GASOLINA\",\"nombre\":\"Gasolina\",\"centavos\":1549,\"revision\":"
                + revision
                + ",\"eliminado\":"
                + deleted
                + "}";
    }

    private static class TestTokens implements SessionTokens {
        boolean active = true;
        int refreshes;

        @Override
        public void requireCurrentUser() throws ApiException {
            if (!active) {
                throw new ApiException(401);
            }
        }

        @Override
        public String token(boolean force) {
            if (force) {
                refreshes++;
            }
            return force ? "refreshed-token" : "cached-token";
        }
    }
}
