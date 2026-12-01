package io.github.kenner23016.roadguard.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import io.github.kenner23016.roadguard.data.local.entity.UserEntity;

@Dao
public interface UserDao {
    @Query("SELECT * FROM usuarios WHERE id=:uid LIMIT 1")
    UserEntity find(String uid);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(UserEntity user);

    @Query("UPDATE usuarios SET pendiente=0 WHERE id=:uid AND fechaActualizacion=:revision")
    void markSynchronized(String uid, long revision);
}
