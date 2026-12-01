package io.github.kenner23016.roadguard.data.remote;

import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;

public final class RecordPayload {
    public final String tipo;
    public final String nombre;
    public final String detalle;
    public final long fecha;
    public final long fin;
    public final long centavos;
    public final double cantidad;
    public final double distancia;
    public final long revision;
    public final boolean eliminado;

    public RecordPayload(RecordEntity item) {
        tipo = item.tipo;
        nombre = item.nombre;
        detalle = item.detalle;
        fecha = item.fecha;
        fin = item.fin;
        centavos = item.centavos;
        cantidad = item.cantidad;
        distancia = item.distancia;
        revision = item.revision;
        eliminado = item.eliminado;
    }
}
