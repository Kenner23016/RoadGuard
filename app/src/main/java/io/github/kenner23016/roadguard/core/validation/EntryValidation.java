package io.github.kenner23016.roadguard.core.validation;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Limits shared by Android forms and the RoadGuard API request DTOs. */
public final class EntryValidation {
    public static final int MAX_NAME_LENGTH = 200;
    public static final long MAX_CENTS = 100000000000L;

    private EntryValidation() {}

    public static boolean validName(String value) {
        if (value == null) {
            return false;
        }
        int length = value.trim().length();
        return length >= 3 && length <= MAX_NAME_LENGTH;
    }

    public static long moneyCents(String value, boolean allowZero) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Escribe un monto");
        }
        try {
            BigDecimal amount = new BigDecimal(value.trim().replace(',', '.'));
            long cents =
                    amount.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
            if (cents < 0 || cents > MAX_CENTS || (!allowZero && cents == 0)) {
                throw new IllegalArgumentException("Monto fuera del rango permitido");
            }
            return cents;
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Usa un monto válido con máximo dos decimales", exception);
        }
    }
}
