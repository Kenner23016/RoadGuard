package io.github.kenner23016.roadguard.data.remote;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class FirebaseSessionTokens implements SessionTokens {
    private final FirebaseAuth auth;
    private final String uid;

    public FirebaseSessionTokens(FirebaseAuth auth, String uid) {
        this.auth = auth;
        this.uid = uid;
    }

    @Override
    public void requireCurrentUser() throws ApiException {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || !uid.equals(user.getUid())) {
            throw new ApiException(401);
        }
    }

    @Override
    public String token(boolean forceRefresh) throws IOException {
        requireCurrentUser();
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            throw new ApiException(401);
        }
        try {
            String token =
                    Tasks.await(user.getIdToken(forceRefresh), 20, TimeUnit.SECONDS).getToken();
            requireCurrentUser();
            if (token == null || token.isEmpty()) {
                throw new ApiException(401);
            }
            return token;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Se interrumpió la renovación de sesión", exception);
        } catch (ExecutionException exception) {
            if (exception.getCause() instanceof FirebaseAuthInvalidUserException) {
                throw new ApiException(401);
            }
            throw new IOException("No se pudo renovar la sesión", exception);
        } catch (TimeoutException exception) {
            throw new IOException("La renovación de sesión tardó demasiado", exception);
        }
    }
}
