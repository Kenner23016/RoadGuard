package io.github.kenner23016.roadguard.data.local.dao;

import androidx.room.*;
import java.util.List;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;

@Dao
public interface RecordDao {
    @Query("SELECT * FROM registros WHERE usuarioId=:uid AND eliminado=0 ORDER BY fecha DESC")
    List<RecordEntity> list(String uid);

    @Query("SELECT * FROM registros WHERE usuarioId=:uid AND pendiente=1")
    List<RecordEntity> pending(String uid);

    @Query("SELECT * FROM registros WHERE usuarioId=:uid AND id=:id")
    RecordEntity find(String uid, String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(RecordEntity e);

    @Query(
            "UPDATE registros SET pendiente=0 WHERE usuarioId=:uid AND id=:id AND revision=:revision")
    void ack(String uid, String id, long revision);
}
