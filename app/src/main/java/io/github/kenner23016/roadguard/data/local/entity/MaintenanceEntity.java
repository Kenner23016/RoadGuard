package io.github.kenner23016.roadguard.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "mantenimientos")
public class MaintenanceEntity {
    @PrimaryKey @NonNull public String id = "";
    @NonNull public String usuarioId = "";
    @NonNull public String tipo = "PREVENTIVO";
    @NonNull public String nombre = "";
    public long costoCentavos;
    public String fechaProxima; // yyyy-MM-dd, o null
    public Integer kilometrajeProximo;
    public long fechaCreacion;
    public long fechaActualizacion;
    public boolean eliminado;
    public boolean pendiente; // true si falta confirmar el cambio en Firestore
}
