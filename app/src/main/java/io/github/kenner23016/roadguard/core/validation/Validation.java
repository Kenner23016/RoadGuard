package io.github.kenner23016.roadguard.core.validation;

import io.github.kenner23016.roadguard.R;
import android.util.Patterns;

public final class Validation {
    private Validation() {}

    public static boolean validEmail(String email) {
        return email != null && Patterns.EMAIL_ADDRESS.matcher(email).matches();
    }

    public static boolean validPassword(String password) {
        return password != null
                && password.length() >= 8
                && password.matches("[A-Za-z0-9]+")
                && password.matches(".*[A-Za-z].*")
                && password.matches(".*[0-9].*");
    }

    public static boolean validName(String name) {
        return name != null && name.trim().length() >= 7;
    }
}
