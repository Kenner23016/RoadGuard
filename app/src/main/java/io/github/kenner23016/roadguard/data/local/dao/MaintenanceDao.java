package io.github.kenner23016.roadguard.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;
import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;

@Dao
public interface MaintenanceDao {
    @Query(
            "SELECT * FROM mantenimientos WHERE usuarioId=:uid AND eliminado=0 ORDER BY fechaActualizacion DESC")
    List<MaintenanceEntity> listVisible(String uid);

    @Query(
            "SELECT * FROM mantenimientos WHERE usuarioId=:uid AND pendiente=1 ORDER BY fechaActualizacion ASC")
    List<MaintenanceEntity> listPending(String uid);

    @Query("SELECT * FROM mantenimientos WHERE id=:id AND usuarioId=:uid LIMIT 1")
    MaintenanceEntity find(String id, String uid);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(MaintenanceEntity item);

    @Query(
            "UPDATE mantenimientos SET pendiente=0 WHERE id=:id AND usuarioId=:uid AND fechaActualizacion=:revision")
    void markSynchronized(String id, String uid, long revision);
}
