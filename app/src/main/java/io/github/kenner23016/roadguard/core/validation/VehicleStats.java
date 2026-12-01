package io.github.kenner23016.roadguard.core.validation;

import java.time.LocalDate;
import java.util.List;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;

public final class VehicleStats {
    private VehicleStats() {}

    public static double odometer(List<RecordEntity> records) {
        RecordEntity base = null;
        for (RecordEntity e : records) if (e.tipo.equals("VEHICULO")) base = e;
        double km = base == null ? 0 : base.cantidad;
        for (RecordEntity e : records)
            if (e.tipo.equals("VIAJE") && (base == null || e.fecha >= base.fecha))
                km += e.distancia / 1000;
        return km;
    }

    public static double distanceBetween(List<RecordEntity> records, long after, long until) {
        double meters = 0;
        for (RecordEntity e : records)
            if (e.tipo.equals("VIAJE") && e.fecha >= after && e.fin <= until) meters += e.distancia;
        return meters / 1000;
    }

    public static boolean due(
            String date, Integer target, LocalDate today, double km, int days, int advanceKm) {
        boolean byDate = false;
        if (date != null && !date.isEmpty() && days >= 0)
            try {
                byDate = !LocalDate.parse(date).minusDays(days).isAfter(today);
            } catch (Exception ignored) {
            }
        return byDate || (target != null && advanceKm >= 0 && km >= target - advanceKm);
    }
}
