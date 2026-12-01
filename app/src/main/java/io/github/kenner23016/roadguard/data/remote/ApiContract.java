package io.github.kenner23016.roadguard.data.remote;

import io.github.kenner23016.roadguard.core.validation.EntryValidation;
import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;
import io.github.kenner23016.roadguard.data.local.entity.RecordEntity;
import java.time.LocalDate;

/** Mirrors the deployed DTOs and PayloadMapper before a pending row is uploaded. */
public final class ApiContract {
    private ApiContract() {}

    public static void maintenance(MaintenanceEntity item, String uid) throws ApiException {
        String label = "Mantenimiento «" + label(item.nombre) + "»";
        identity(item.id, item.usuarioId, uid, label);
        require(
                "PREVENTIVO".equals(item.tipo) || "MODIFICACION".equals(item.tipo),
                label,
                "tipo de mantenimiento inválido");
        require(
                EntryValidation.validName(item.nombre) && item.nombre.length() <= 200,
                label,
                "el nombre debe tener entre 3 y 200 caracteres");
        require(
                validMoney(item.costoCentavos),
                label,
                "el costo debe estar entre $0.00 y $1,000,000,000.00");
        require(
                item.fechaCreacion > 0 && item.fechaActualizacion >= item.fechaCreacion,
                label,
                "las fechas de creación y actualización son inválidas");
        require(
                item.kilometrajeProximo == null || item.kilometrajeProximo >= 0,
                label,
                "el próximo kilometraje debe ser un entero mayor o igual a cero");
        if (item.fechaProxima != null) {
            boolean valid = item.fechaProxima.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}");
            try {
                LocalDate.parse(item.fechaProxima);
            } catch (RuntimeException exception) {
                valid = false;
            }
            require(valid, label, "selecciona una próxima fecha válida");
        }
    }

    public static void record(RecordEntity item, String uid) throws ApiException {
        String label =
                "Registro «"
                        + label(
                                item.nombre == null || item.nombre.isEmpty()
                                        ? item.tipo
                                        : item.nombre)
                        + "»";
        identity(item.id, item.usuarioId, uid, label);
        require(
                "GASTO".equals(item.tipo)
                        || "GASOLINA".equals(item.tipo)
                        || "VIAJE".equals(item.tipo)
                        || "VEHICULO".equals(item.tipo)
                        || "PREFERENCIAS".equals(item.tipo),
                label,
                "tipo de registro inválido");
        boolean preferences = "PREFERENCIAS".equals(item.tipo);
        require(
                item.nombre != null
                        && item.nombre.length() <= 200
                        && (preferences || EntryValidation.validName(item.nombre)),
                label,
                "el nombre debe tener entre 3 y 200 caracteres");
        require(
                item.detalle != null && item.detalle.length() <= 2000,
                label,
                "el detalle admite hasta 2000 caracteres");
        require(
                item.fecha > 0 && item.fin >= 0 && item.revision > 0,
                label,
                "la fecha y la revisión deben ser positivas");
        require(
                validMoney(item.centavos),
                label,
                "el monto debe estar entre $0.00 y $1,000,000,000.00");
        require(
                Double.isFinite(item.cantidad)
                        && item.cantidad >= -1
                        && item.cantidad <= 10000000
                        && Double.isFinite(item.distancia)
                        && item.distancia >= -1
                        && item.distancia <= 1000000000,
                label,
                "la cantidad o distancia está fuera del rango permitido");
        if (preferences) {
            require(
                    validAdvance(item.cantidad) && validAdvance(item.distancia),
                    label,
                    "la anticipación debe ser un entero de 1 a 1,000,000 o un criterio desactivado");
        } else {
            require(
                    item.cantidad >= 0 && item.distancia >= 0,
                    label,
                    "la cantidad y la distancia no pueden ser negativas");
        }
        if ("GASTO".equals(item.tipo) || "GASOLINA".equals(item.tipo)) {
            require(item.centavos > 0, label, "el monto del gasto debe ser positivo");
        }
        if ("VIAJE".equals(item.tipo)) {
            require(item.fin >= item.fecha, label, "el viaje debe terminar después de su inicio");
        }
        require(
                !"VEHICULO".equals(item.tipo) || item.id.equals("vehicle_" + uid),
                label,
                "el identificador del vehículo no corresponde a la cuenta");
        require(
                !preferences || item.id.equals("preferences_" + uid),
                label,
                "el identificador de preferencias no corresponde a la cuenta");
        require(
                !(item.id.startsWith("vehicle_") && !"VEHICULO".equals(item.tipo))
                        && !(item.id.startsWith("preferences_") && !preferences)
                        && !item.id.startsWith("active_"),
                label,
                "el identificador está reservado para otro tipo de registro");
    }

    private static void identity(String id, String owner, String uid, String label)
            throws ApiException {
        require(
                uid != null && uid.equals(owner),
                label,
                "el registro no corresponde a la cuenta actual");
        require(
                id != null && id.matches("[A-Za-z0-9_-]{1,160}"),
                label,
                "el identificador es inválido");
    }

    private static boolean validMoney(long cents) {
        return cents >= 0 && cents <= EntryValidation.MAX_CENTS;
    }

    private static boolean validAdvance(double value) {
        return value == -1 || (value > 0 && value <= 1000000 && value == Math.rint(value));
    }

    private static String label(String name) {
        return name == null ? "sin nombre" : name.substring(0, Math.min(name.length(), 60));
    }

    private static void require(boolean valid, String label, String message) throws ApiException {
        if (!valid) {
            throw new ApiException(
                    400, label + ": " + message + ". El cambio sigue guardado en el dispositivo.");
        }
    }
}
