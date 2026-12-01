package io.github.kenner23016.roadguard;

import org.junit.Test;
import static org.junit.Assert.*;
import java.time.LocalDate;
import java.util.Arrays;
import io.github.kenner23016.roadguard.core.validation.VehicleStats;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;

public class VehicleStatsTest {
    private RecordEntity row(String type, long start, long end, double distance, double quantity) {
        RecordEntity e = new RecordEntity();
        e.tipo = type;
        e.fecha = start;
        e.fin = end;
        e.distancia = distance;
        e.cantidad = quantity;
        return e;
    }

    @Test
    public void odometerAddsOnlyFinishedTripsAfterBaseline() {
        assertEquals(
                1003,
                VehicleStats.odometer(
                        Arrays.asList(
                                row("VEHICULO", 100, 0, 0, 1000),
                                row("VIAJE", 50, 90, 5000, 0),
                                row("VIAJE", 110, 120, 3000, 0),
                                row("VIAJE_ACTIVO", 130, 140, 7000, 0))),
                0.001);
    }

    @Test
    public void fuelIntervalExcludesTripsCrossingEitherBoundary() {
        assertEquals(
                2,
                VehicleStats.distanceBetween(
                        Arrays.asList(
                                row("VIAJE", 10, 20, 2000, 0),
                                row("VIAJE", 5, 15, 5000, 0),
                                row("VIAJE", 15, 25, 5000, 0)),
                        10,
                        20),
                0.001);
    }

    @Test
    public void dateAdvanceIncludesExactBoundary() {
        assertTrue(VehicleStats.due("2026-11-05", null, LocalDate.of(2026, 11, 2), 0, 3, -1));
        assertFalse(VehicleStats.due("2026-11-06", null, LocalDate.of(2026, 11, 2), 0, 3, -1));
    }

    @Test
    public void mileageAdvanceAndDisabledCriteriaAreIndependent() {
        assertTrue(VehicleStats.due(null, 5000, LocalDate.now(), 4900, -1, 100));
        assertFalse(VehicleStats.due("2020-01-01", 5000, LocalDate.now(), 6000, -1, -1));
    }

    @Test
    public void malformedDateDoesNotSuppressMileageAlert() {
        assertTrue(VehicleStats.due("bad date", 100, LocalDate.now(), 100, 3, 10));
    }
}
