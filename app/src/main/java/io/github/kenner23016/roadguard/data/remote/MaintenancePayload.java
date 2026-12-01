package io.github.kenner23016.roadguard.data.remote;

import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;

/** Only the fields accepted by the API are serialized. Ownership comes from the token. */
public final class MaintenancePayload {
    public final String tipo;
    public final String nombre;
    public final long costoCentavos;
    public final String fechaProxima;
    public final Integer kilometrajeProximo;
    public final long fechaCreacion;
    public final long fechaActualizacion;
    public final boolean eliminado;

    public MaintenancePayload(MaintenanceEntity item) {
        tipo = item.tipo;
        nombre = item.nombre;
        costoCentavos = item.costoCentavos;
        fechaProxima = item.fechaProxima;
        kilometrajeProximo = item.kilometrajeProximo;
        fechaCreacion = item.fechaCreacion;
        fechaActualizacion = item.fechaActualizacion;
        eliminado = item.eliminado;
    }
}
