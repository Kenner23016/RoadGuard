package io.github.kenner23016.roadguard.data.remote;

import java.io.IOException;

public final class ApiException extends IOException {
    private final int statusCode;

    public ApiException(int statusCode) {
        this(statusCode, null);
    }

    public ApiException(int statusCode, String detail) {
        super(detail == null || detail.trim().isEmpty() ? messageFor(statusCode) : detail);
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }

    public boolean isRetryable() {
        return statusCode == 408 || statusCode == 429 || statusCode >= 500;
    }

    private static String messageFor(int status) {
        switch (status) {
            case 400:
                return "Hay registros con datos inválidos. Revisa los registros pendientes.";
            case 401:
                return "La sesión necesita renovarse. Vuelve a iniciar sesión para sincronizar.";
            case 403:
                return "Tu cuenta no tiene permiso para completar la sincronización.";
            case 404:
                return "No se pudo sincronizar un registro. Sus datos locales se conservaron.";
            case 409:
                return "Hay cambios en conflicto con otra versión. Los registros locales siguen pendientes.";
            case 429:
                return "El servicio está ocupado. La sincronización se reintentará automáticamente.";
            default:
                return "No se pudo completar la sincronización. Se conservaron los datos locales.";
        }
    }
}
