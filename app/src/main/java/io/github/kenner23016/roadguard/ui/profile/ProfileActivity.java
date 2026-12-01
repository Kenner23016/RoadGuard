package io.github.kenner23016.roadguard.ui.profile;

import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.ui.auth.MainActivity;
import io.github.kenner23016.roadguard.core.validation.Validation;
import io.github.kenner23016.roadguard.core.error.FirebaseErrors;
import io.github.kenner23016.roadguard.data.repository.UserRepository;
import io.github.kenner23016.roadguard.data.repository.MaintenanceRepository;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {
    private EditText name, password;
    private Button save, changePass;
    private FirebaseUser user;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            openLogin();
            return;
        }
        setContentView(R.layout.activity_profile);
        Toolbar bar = findViewById(R.id.toolbarPerfil);
        setSupportActionBar(bar);
        bar.setNavigationIcon(R.drawable.ic_arrow_back);
        bar.setNavigationOnClickListener(v -> finish());
        name = findViewById(R.id.edtNombrePerfil);
        password = findViewById(R.id.edtNuevoPassword);
        save = findViewById(R.id.btnGuardarPerfil);
        changePass = findViewById(R.id.btnCambiarPassword);
        TextView email = findViewById(R.id.txtCorreoPerfil);
        email.setText(user.getEmail() == null ? "" : user.getEmail());
        db = FirebaseFirestore.getInstance();
        UserRepository users = new UserRepository(getApplicationContext(), user.getUid());
        users.loadLocal(
                local ->
                        runOnUiThread(
                                () -> {
                                    if (!isFinishing() && local != null)
                                        name.setText(local.nombreCompleto);
                                }));
        db.collection("usuarios")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(
                        doc -> {
                            if (!isFinishing() && doc.exists()) {
                                String n = doc.getString("nombreCompleto");
                                if (n != null)
                                    users.loadLocal(
                                            local ->
                                                    runOnUiThread(
                                                            () -> {
                                                                if (!isFinishing()
                                                                        && (local == null
                                                                                || !local.pendiente))
                                                                    name.setText(n);
                                                            }));
                            }
                        })
                .addOnFailureListener(
                        e ->
                                Toast.makeText(this, FirebaseErrors.describe(e), Toast.LENGTH_LONG)
                                        .show());
        save.setOnClickListener(
                v -> {
                    String n = name.getText().toString().trim();
                    if (!Validation.validName(n)) {
                        name.setError("Mínimo 7 caracteres");
                        return;
                    }
                    save.setEnabled(false);
                    users.saveName(
                            n,
                            user.getEmail(),
                            () ->
                                    runOnUiThread(
                                            () -> {
                                                if (isFinishing()) return;
                                                save.setEnabled(true);
                                                Toast.makeText(
                                                                this,
                                                                "Perfil guardado en Room; sincronización pendiente si no hay internet",
                                                                Toast.LENGTH_LONG)
                                                        .show();
                                            }));
                });
        changePass.setOnClickListener(
                v -> {
                    String p = password.getText().toString();
                    if (!Validation.validPassword(p)) {
                        password.setError("Mínimo 8 caracteres, letras y números");
                        return;
                    }
                    changePass.setEnabled(false);
                    user.updatePassword(p)
                            .addOnCompleteListener(
                                    this,
                                    result -> {
                                        changePass.setEnabled(true);
                                        if (result.isSuccessful()) {
                                            password.setText("");
                                            Toast.makeText(
                                                            this,
                                                            "Contraseña actualizada",
                                                            Toast.LENGTH_LONG)
                                                    .show();
                                        } else if (result.getException()
                                                instanceof
                                                com.google.firebase.auth
                                                        .FirebaseAuthRecentLoginRequiredException) {
                                            requestReauthentication(p);
                                        } else
                                            Toast.makeText(
                                                            this,
                                                            FirebaseErrors.describe(
                                                                    result.getException()),
                                                            Toast.LENGTH_LONG)
                                                    .show();
                                    });
                });
        findViewById(R.id.btnSyncProfile)
                .setOnClickListener(
                        v -> {
                            new MaintenanceRepository(getApplicationContext(), user.getUid())
                                    .requestSync();
                            Toast.makeText(
                                            this,
                                            "Sincronización solicitada; se reintentará con conexión",
                                            Toast.LENGTH_LONG)
                                    .show();
                        });
        findViewById(R.id.btnCerrarSesion)
                .setOnClickListener(
                        v -> {
                            new io.github.kenner23016.roadguard.data.repository.RecordRepository(
                                            this, user.getUid())
                                    .list(
                                            records ->
                                                    runOnUiThread(
                                                            () -> {
                                                                for (io.github.kenner23016.roadguard
                                                                                .data.local.entity
                                                                                .RecordEntity
                                                                        record : records)
                                                                    if (record.tipo.equals(
                                                                            "VIAJE_ACTIVO")) {
                                                                        Toast.makeText(
                                                                                        this,
                                                                                        "Termina el viaje en curso antes de cerrar sesión",
                                                                                        Toast
                                                                                                .LENGTH_LONG)
                                                                                .show();
                                                                        return;
                                                                    }
                                                                FirebaseAuth.getInstance()
                                                                        .signOut();
                                                                openLogin();
                                                            }));
                        });
    }

    private void requestReauthentication(String newPassword) {
        EditText current = new EditText(this);
        current.setHint("Contraseña actual");
        current.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT
                        | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Confirma tu identidad")
                .setMessage(
                        "Firebase requiere un inicio de sesión reciente. Introduce tu contraseña actual para continuar.")
                .setView(current)
                .setNegativeButton("Cancelar", (d, w) -> {})
                .setPositiveButton(
                        "Continuar",
                        (d, w) -> {
                            String oldPass = current.getText().toString();
                            if (oldPass.isEmpty() || user.getEmail() == null) {
                                Toast.makeText(
                                                this,
                                                "Ingresa tu contraseña actual",
                                                Toast.LENGTH_LONG)
                                        .show();
                                return;
                            }
                            changePass.setEnabled(false);
                            com.google.firebase.auth.AuthCredential credential =
                                    com.google.firebase.auth.EmailAuthProvider.getCredential(
                                            user.getEmail(), oldPass);
                            user.reauthenticate(credential)
                                    .addOnCompleteListener(
                                            this,
                                            authResult -> {
                                                if (!authResult.isSuccessful()) {
                                                    changePass.setEnabled(true);
                                                    Toast.makeText(
                                                                    this,
                                                                    FirebaseErrors.describe(
                                                                            authResult
                                                                                    .getException()),
                                                                    Toast.LENGTH_LONG)
                                                            .show();
                                                    return;
                                                }
                                                user.updatePassword(newPassword)
                                                        .addOnCompleteListener(
                                                                this,
                                                                update -> {
                                                                    changePass.setEnabled(true);
                                                                    if (update.isSuccessful()) {
                                                                        password.setText("");
                                                                        Toast.makeText(
                                                                                        this,
                                                                                        "Contraseña actualizada",
                                                                                        Toast
                                                                                                .LENGTH_LONG)
                                                                                .show();
                                                                    } else
                                                                        Toast.makeText(
                                                                                        this,
                                                                                        FirebaseErrors
                                                                                                .describe(
                                                                                                        update
                                                                                                                .getException()),
                                                                                        Toast
                                                                                                .LENGTH_LONG)
                                                                                .show();
                                                                });
                                            });
                        })
                .show();
    }

    private void openLogin() {
        startActivity(
                new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
