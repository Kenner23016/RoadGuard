package io.github.kenner23016.roadguard.core.error;

import io.github.kenner23016.roadguard.R;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.firestore.FirebaseFirestoreException;

public final class FirebaseErrors {
    private FirebaseErrors() {}

    public static String describe(Exception ex) {
        if (ex instanceof FirebaseNetworkException) return "No hay conexión a internet";
        if (ex instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) ex).getErrorCode();
            switch (code) {
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return "Este correo ya está registrado";
                case "ERROR_INVALID_EMAIL":
                    return "Correo electrónico inválido";
                case "ERROR_WEAK_PASSWORD":
                    return "Contraseña demasiado débil";
                case "ERROR_INVALID_CREDENTIAL":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_USER_NOT_FOUND":
                    return "Correo o contraseña incorrectos";
                case "ERROR_REQUIRES_RECENT_LOGIN":
                    return "Vuelve a iniciar sesión antes de cambiar la contraseña";
                default:
                    return "Error de autenticación: " + code;
            }
        }
        if (ex instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) ex).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED)
                return "Acceso denegado: revisa las reglas de Firestore";
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE)
                return "Firestore no está disponible. Revisa tu conexión";
        }
        return "No se completó la operación. Comprueba la conexión e inténtalo de nuevo";
    }
}
