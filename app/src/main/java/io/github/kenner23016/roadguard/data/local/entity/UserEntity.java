package io.github.kenner23016.roadguard.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Caché local del perfil; NUNCA almacena contraseñas. */
@Entity(tableName = "usuarios")
public class UserEntity {
    @PrimaryKey @NonNull public String id = "";
    @NonNull public String nombreCompleto = "";
    @NonNull public String correo = "";
    public long fechaActualizacion;
    public boolean pendiente;
}
