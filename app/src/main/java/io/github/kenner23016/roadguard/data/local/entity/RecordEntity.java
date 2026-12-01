package io.github.kenner23016.roadguard.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Expense, trip, vehicle baseline or reminder preferences, isolated by authenticated owner. */
@Entity(tableName = "registros")
public class RecordEntity {
    @PrimaryKey @NonNull public String id = "";
    @NonNull public String usuarioId = "";
    @NonNull public String tipo = "GASTO";
    @NonNull public String nombre = "";
    @NonNull public String detalle = "";
    public long fecha;
    public long fin;
    public long centavos;
    public double cantidad;
    public double distancia;
    public long revision;
    public boolean eliminado;
    public boolean pendiente;
}
