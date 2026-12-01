package io.github.kenner23016.roadguard.data.remote;

import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;
import org.junit.Test;
import static org.junit.Assert.*;

public class ApiContractTest {
    @Test
    public void recordTypesUseTheDeployedApiFieldsAndReservedIds() throws Exception {
        for (String type :
                new String[] {"GASTO", "GASOLINA", "VIAJE", "VEHICULO", "PREFERENCIAS"}) {
            RecordEntity row = row(type);
            ApiContract.record(row, "alice");
        }
        RecordEntity vehicle = row("VEHICULO");
        vehicle.id = "other";
        assertThrows(ApiException.class, () -> ApiContract.record(vehicle, "alice"));
        RecordEntity expense = row("GASTO");
        expense.id = "preferences_alice";
        assertThrows(ApiException.class, () -> ApiContract.record(expense, "alice"));
        RecordEntity active = row("VIAJE_ACTIVO");
        assertThrows(ApiException.class, () -> ApiContract.record(active, "alice"));
    }

    @Test
    public void amountsDatesAndTripOrderMatchTheServer() throws Exception {
        RecordEntity row = row("GASTO");
        row.centavos = 100000000000L;
        ApiContract.record(row, "alice");
        row.centavos++;
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
        row.centavos = 0;
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
        row.centavos = 1;
        row.fecha = 0;
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
        RecordEntity trip = row("VIAJE");
        trip.fin = trip.fecha - 1;
        assertThrows(ApiException.class, () -> ApiContract.record(trip, "alice"));
    }

    @Test
    public void preferencesAllowDisabledCriteriaButNotZeroOrFractions() throws Exception {
        RecordEntity row = row("PREFERENCIAS");
        row.cantidad = -1;
        row.distancia = 1000000;
        ApiContract.record(row, "alice");
        row.cantidad = 0;
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
        row.cantidad = 1.5;
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
        row.cantidad = 1000001;
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
        row.cantidad = -1;
        row.distancia = -1;
        ApiContract.record(row, "alice");
    }

    @Test
    public void quantityAndDetailLimitsRejectNonFiniteOrOversizedValues() throws Exception {
        RecordEntity row = row("GASOLINA");
        row.cantidad = 10000000;
        row.distancia = 1000000000;
        ApiContract.record(row, "alice");
        row.cantidad = Double.NaN;
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
        row.cantidad = 10000001;
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
        row.cantidad = 0;
        row.detalle = new String(new char[2001]).replace('\0', 'x');
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
        row.detalle = "";
        row.nombre = null;
        assertThrows(ApiException.class, () -> ApiContract.record(row, "alice"));
    }

    @Test
    public void maintenanceUsesNullableRemindersAndRealIsoDates() throws Exception {
        MaintenanceEntity row = new MaintenanceEntity();
        row.id = "m1";
        row.usuarioId = "alice";
        row.nombre = "Aceite";
        row.fechaCreacion = 100;
        row.fechaActualizacion = 100;
        ApiContract.maintenance(row, "alice");
        row.fechaProxima = "2028-02-29";
        row.kilometrajeProximo = 0;
        ApiContract.maintenance(row, "alice");
        row.fechaProxima = "2027-02-29";
        assertThrows(ApiException.class, () -> ApiContract.maintenance(row, "alice"));
        row.fechaProxima = "2028-2-29";
        assertThrows(ApiException.class, () -> ApiContract.maintenance(row, "alice"));
        row.fechaProxima = null;
        row.fechaActualizacion = 99;
        assertThrows(ApiException.class, () -> ApiContract.maintenance(row, "alice"));
    }

    private RecordEntity row(String type) {
        RecordEntity row = new RecordEntity();
        row.id = "r1";
        row.usuarioId = "alice";
        row.tipo = type;
        row.nombre = "Registro QA";
        row.fecha = 100;
        row.fin = 200;
        row.revision = 100;
        row.centavos = 1;
        if (type.equals("VEHICULO")) row.id = "vehicle_alice";
        if (type.equals("PREFERENCIAS")) {
            row.id = "preferences_alice";
            row.nombre = "";
            row.cantidad = 3;
            row.distancia = 100;
        }
        return row;
    }
}
