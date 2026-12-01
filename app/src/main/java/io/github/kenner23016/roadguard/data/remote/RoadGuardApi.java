package io.github.kenner23016.roadguard.data.remote;

import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;
import retrofit2.Call;
import retrofit2.http.*;

public interface RoadGuardApi {
    @PUT("mantenimientos/{id}")
    Call<MaintenanceEntity> saveMaintenance(
            @Header("Authorization") String authorization,
            @Path("id") String id,
            @Body MaintenancePayload item);

    @GET("mantenimientos")
    Call<ApiPage<MaintenanceEntity>> maintenancePage(
            @Header("Authorization") String authorization,
            @Query("limit") int limit,
            @Query("cursor") String cursor);

    @PUT("registros/{id}")
    Call<RecordEntity> saveRecord(
            @Header("Authorization") String authorization,
            @Path("id") String id,
            @Body RecordPayload item);

    @GET("registros")
    Call<ApiPage<RecordEntity>> recordsPage(
            @Header("Authorization") String authorization,
            @Query("limit") int limit,
            @Query("cursor") String cursor);
}
