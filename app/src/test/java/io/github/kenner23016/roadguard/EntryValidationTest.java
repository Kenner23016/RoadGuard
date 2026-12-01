package io.github.kenner23016.roadguard;

import io.github.kenner23016.roadguard.core.validation.EntryValidation;
import org.junit.Test;
import static org.junit.Assert.*;

public class EntryValidationTest {
    @Test
    public void vehicleAndDescriptionsUseTheApiNameLimits() {
        assertFalse(EntryValidation.validName("AB"));
        assertTrue(EntryValidation.validName("Kia"));
        assertFalse(EntryValidation.validName("   "));
        assertTrue(EntryValidation.validName("a".repeat(200)));
        assertFalse(EntryValidation.validName("a".repeat(201)));
    }

    @Test
    public void decimalPointAndCommaPreserveCents() {
        assertEquals(1234, EntryValidation.moneyCents("12.34", false));
        assertEquals(1234, EntryValidation.moneyCents("12,34", false));
    }

    @Test
    public void zeroCostIsAllowedForMaintenanceAndRejectedForAnExpense() {
        assertEquals(0, EntryValidation.moneyCents("0.00", true));
        assertThrows(IllegalArgumentException.class, () -> EntryValidation.moneyCents("0", false));
    }

    @Test
    public void fractionalCentsAndValuesOutsideTheApiLimitAreRejected() {
        assertThrows(
                IllegalArgumentException.class, () -> EntryValidation.moneyCents("1.001", true));
        assertThrows(IllegalArgumentException.class, () -> EntryValidation.moneyCents("-1", true));
        assertEquals(100000000000L, EntryValidation.moneyCents("1000000000.00", true));
        assertThrows(
                IllegalArgumentException.class,
                () -> EntryValidation.moneyCents("1000000000.01", true));
    }
}
