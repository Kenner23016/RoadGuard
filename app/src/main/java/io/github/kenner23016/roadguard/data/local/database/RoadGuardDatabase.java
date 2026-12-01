package io.github.kenner23016.roadguard.data.local.database;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.annotation.NonNull;
import io.github.kenner23016.roadguard.data.local.dao.UserDao;
import io.github.kenner23016.roadguard.data.local.entity.UserEntity;
import io.github.kenner23016.roadguard.data.local.dao.MaintenanceDao;
import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;

@Database(
        entities = {
            MaintenanceEntity.class,
            UserEntity.class,
            io.github.kenner23016.roadguard.data.local.entity.RecordEntity.class
        },
        version = 3,
        exportSchema = false)
public abstract class RoadGuardDatabase extends RoomDatabase {
    private static volatile RoadGuardDatabase instance;
    // Migración no destructiva desde la versión del avance 5.
    private static final Migration MIGRATION_1_2 =
            new Migration(1, 2) {
                @Override
                public void migrate(@NonNull SupportSQLiteDatabase db) {
                    db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `usuarios` (`id` TEXT NOT NULL, `nombreCompleto` TEXT NOT NULL, `correo` TEXT NOT NULL, `fechaActualizacion` INTEGER NOT NULL, `pendiente` INTEGER NOT NULL, PRIMARY KEY(`id`))");
                }
            };

    public abstract MaintenanceDao maintenanceDao();

    public abstract UserDao userDao();

    public abstract io.github.kenner23016.roadguard.data.local.dao.RecordDao recordDao();

    private static final Migration MIGRATION_2_3 =
            new Migration(2, 3) {
                @Override
                public void migrate(@NonNull SupportSQLiteDatabase db) {
                    db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `registros` (`id` TEXT NOT NULL, `usuarioId` TEXT NOT NULL, `tipo` TEXT NOT NULL, `nombre` TEXT NOT NULL, `detalle` TEXT NOT NULL, `fecha` INTEGER NOT NULL, `fin` INTEGER NOT NULL, `centavos` INTEGER NOT NULL, `cantidad` REAL NOT NULL, `distancia` REAL NOT NULL, `revision` INTEGER NOT NULL, `eliminado` INTEGER NOT NULL, `pendiente` INTEGER NOT NULL, PRIMARY KEY(`id`))");
                }
            };

    public static RoadGuardDatabase get(Context context) {
        if (instance == null)
            synchronized (RoadGuardDatabase.class) {
                if (instance == null)
                    instance =
                            Room.databaseBuilder(
                                            context.getApplicationContext(),
                                            RoadGuardDatabase.class,
                                            "roadguard.db")
                                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                                    .build();
            }
        return instance;
    }
}
