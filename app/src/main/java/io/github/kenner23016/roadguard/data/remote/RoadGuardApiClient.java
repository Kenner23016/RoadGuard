package io.github.kenner23016.roadguard.data.remote;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.Map;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;

/** Blocking API calls are used exclusively by background synchronization. */
public final class RoadGuardApiClient {
    private interface Request<T> {
        Call<T> build(String authorization);
    }

    private final RoadGuardApi api;
    private final SessionTokens tokens;
    private final String uid;

    public RoadGuardApiClient(RoadGuardApi api, SessionTokens tokens, String uid) {
        this.api = api;
        this.tokens = tokens;
        this.uid = uid;
    }

    public static RoadGuardApi service(String baseUrl) {
        OkHttpClient http =
                new OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(25, TimeUnit.SECONDS)
                        .callTimeout(35, TimeUnit.SECONDS)
                        .retryOnConnectionFailure(false)
                        .followRedirects(false)
                        .followSslRedirects(false)
                        .build();
        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(http)
                .addConverterFactory(
                        GsonConverterFactory.create(new GsonBuilder().serializeNulls().create()))
                .build()
                .create(RoadGuardApi.class);
    }

    public void requireCurrentUser() throws IOException {
        tokens.requireCurrentUser();
    }

    public void saveMaintenance(MaintenanceEntity item) throws IOException {
        ApiContract.maintenance(item, uid);
        MaintenancePayload payload = new MaintenancePayload(item);
        MaintenanceEntity saved = execute(header -> api.saveMaintenance(header, item.id, payload));
        validate(saved);
        if (!item.id.equals(saved.id)
                || item.fechaActualizacion != saved.fechaActualizacion
                || item.eliminado != saved.eliminado) {
            throw new IOException(
                    "La confirmación del mantenimiento no corresponde a la revisión enviada");
        }
    }

    public void saveRecord(RecordEntity item) throws IOException {
        ApiContract.record(item, uid);
        RecordPayload payload = new RecordPayload(item);
        RecordEntity saved = execute(header -> api.saveRecord(header, item.id, payload));
        validate(saved);
        if (!item.id.equals(saved.id)
                || item.revision != saved.revision
                || item.eliminado != saved.eliminado) {
            throw new IOException(
                    "La confirmación del registro no corresponde a la revisión enviada");
        }
    }

    public List<MaintenanceEntity> maintenance() throws IOException {
        List<MaintenanceEntity> all = new ArrayList<>();
        Set<String> cursors = new HashSet<>();
        String cursor = null;
        do {
            final String current = cursor;
            ApiPage<MaintenanceEntity> page =
                    execute(header -> api.maintenancePage(header, 100, current));
            if (page.items == null) {
                throw new IOException("La API devolvió una página de mantenimientos incompleta");
            }
            for (MaintenanceEntity item : page.items) {
                validate(item);
                all.add(item);
            }
            cursor = nextCursor(page.siguienteCursor, cursors);
        } while (cursor != null);
        return all;
    }

    public List<RecordEntity> records() throws IOException {
        List<RecordEntity> all = new ArrayList<>();
        Set<String> cursors = new HashSet<>();
        String cursor = null;
        do {
            final String current = cursor;
            ApiPage<RecordEntity> page = execute(header -> api.recordsPage(header, 100, current));
            if (page.items == null) {
                throw new IOException("La API devolvió una página de registros incompleta");
            }
            for (RecordEntity item : page.items) {
                validate(item);
                all.add(item);
            }
            cursor = nextCursor(page.siguienteCursor, cursors);
        } while (cursor != null);
        return all;
    }

    private String nextCursor(String cursor, Set<String> seen) throws IOException {
        if (cursor != null && (!cursor.matches("[A-Za-z0-9_-]{1,160}") || !seen.add(cursor))) {
            throw new IOException("La API devolvió un cursor de paginación inválido");
        }
        return cursor;
    }

    private void validate(MaintenanceEntity item) throws IOException {
        if (item == null
                || !validIdentity(item.id, item.usuarioId)
                || item.fechaActualizacion <= 0
                || item.nombre == null
                || item.tipo == null) {
            throw new IOException("La API devolvió un mantenimiento inválido o de otra cuenta");
        }
    }

    private void validate(RecordEntity item) throws IOException {
        if (item == null
                || !validIdentity(item.id, item.usuarioId)
                || item.revision <= 0
                || item.nombre == null
                || item.tipo == null
                || item.tipo.equals("VIAJE_ACTIVO")) {
            throw new IOException("La API devolvió un registro inválido o de otra cuenta");
        }
    }

    private boolean validIdentity(String id, String owner) {
        return id != null && id.matches("[A-Za-z0-9_-]{1,160}") && uid.equals(owner);
    }

    private <T> T execute(Request<T> request) throws IOException {
        tokens.requireCurrentUser();
        Response<T> response = request.build(authorization(false)).execute();
        if (response.code() == 401) {
            closeError(response);
            tokens.requireCurrentUser();
            response = request.build(authorization(true)).execute();
        }
        tokens.requireCurrentUser();
        if (!response.isSuccessful()) {
            throw apiError(response);
        }
        if (response.body() == null) {
            throw new IOException("La API devolvió una respuesta vacía");
        }
        return response.body();
    }

    private String authorization(boolean forceRefresh) throws IOException {
        String token = tokens.token(forceRefresh);
        tokens.requireCurrentUser();
        return "Bearer " + token;
    }

    private static ApiException apiError(Response<?> response) {
        String detail = null;
        try (ResponseBody body = response.errorBody()) {
            if (body != null && response.code() == 400) {
                // Only display the documented validation response, never proxy HTML or internal
                // errors.
                Reader reader = body.charStream();
                char[] buffer = new char[8193];
                int count = 0, read;
                while (count < buffer.length
                        && (read = reader.read(buffer, count, buffer.length - count)) != -1) {
                    count += read;
                }
                if (count <= 8192) {
                    JsonObject error =
                            JsonParser.parseString(new String(buffer, 0, count)).getAsJsonObject();
                    if (error.has("codigo")
                            && ("DATOS_INVALIDOS".equals(error.get("codigo").getAsString())
                                    || "SOLICITUD_INVALIDA"
                                            .equals(error.get("codigo").getAsString()))) {
                        StringBuilder message = new StringBuilder("La API rechazó un registro");
                        if (error.has("mensaje") && error.get("mensaje").isJsonPrimitive()) {
                            message.append(": ").append(error.get("mensaje").getAsString());
                        }
                        if (error.has("campos") && error.get("campos").isJsonObject()) {
                            StringBuilder fields = new StringBuilder();
                            for (Map.Entry<String, com.google.gson.JsonElement> field :
                                    error.getAsJsonObject("campos").entrySet()) {
                                String label = fieldLabel(field.getKey());
                                if (label != null) {
                                    if (fields.length() > 0) {
                                        fields.append(", ");
                                    }
                                    fields.append(label);
                                }
                            }
                            if (fields.length() > 0) {
                                message.append(". Campos: ").append(fields);
                            }
                        }
                        detail = message.toString().replaceAll("[\\p{Cntrl}]", " ");
                        detail =
                                detail.substring(0, Math.min(500, detail.length()))
                                        + ". Los cambios siguen guardados en el dispositivo.";
                    }
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // An empty or non-JSON error still retains its HTTP status and the local pending row.
        }
        return new ApiException(response.code(), detail);
    }

    private static String fieldLabel(String field) {
        switch (field) {
            case "nombre":
                return "nombre";
            case "detalle":
                return "detalle";
            case "tipo":
                return "tipo";
            case "centavos":
            case "costoCentavos":
                return "monto";
            case "fecha":
                return "fecha";
            case "fin":
                return "fin del viaje";
            case "fechaCreacion":
                return "fecha de creación";
            case "fechaActualizacion":
            case "revision":
                return "revisión";
            case "fechaProxima":
                return "próxima fecha";
            case "kilometrajeProximo":
                return "próximo kilometraje";
            case "cantidad":
                return "cantidad o días de anticipación";
            case "distancia":
                return "distancia o kilómetros de anticipación";
            case "eliminado":
                return "estado de eliminación";
            default:
                return null;
        }
    }

    private static void closeError(Response<?> response) {
        ResponseBody error = response.errorBody();
        if (error != null) {
            error.close();
        }
    }
}
