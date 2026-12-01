package io.github.kenner23016.roadguard.ui.auth;

import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.core.validation.Validation;
import io.github.kenner23016.roadguard.core.error.FirebaseErrors;
import io.github.kenner23016.roadguard.data.repository.UserRepository;
import io.github.kenner23016.roadguard.ui.home.HomeActivity;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class RegisterActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_register);
        EditText name = findViewById(R.id.edtNombre), email = findViewById(R.id.edtCorreoRegistro);
        EditText pass = findViewById(R.id.edtPassRegistro),
                confirm = findViewById(R.id.edtConfirmar);
        TextInputLayout nameBox = findViewById(R.id.layoutNombre),
                emailBox = findViewById(R.id.layoutCorreo);
        TextInputLayout passBox = findViewById(R.id.layoutPass),
                confirmBox = findViewById(R.id.layoutConfirmar);
        Button create = findViewById(R.id.btnCrearCuenta);
        findViewById(R.id.btnCancelar).setOnClickListener(v -> finish());
        create.setOnClickListener(
                v -> {
                    String n = name.getText().toString().trim(),
                            e = email.getText().toString().trim();
                    String p = pass.getText().toString(), c = confirm.getText().toString();
                    nameBox.setError(null);
                    emailBox.setError(null);
                    passBox.setError(null);
                    confirmBox.setError(null);
                    if (!Validation.validName(n)) {
                        nameBox.setError("Mínimo 7 caracteres");
                        return;
                    }
                    if (!Validation.validEmail(e)) {
                        emailBox.setError("Correo electrónico no válido");
                        return;
                    }
                    if (!Validation.validPassword(p)) {
                        passBox.setError("Mínimo 8 caracteres alfanuméricos: letras y números");
                        return;
                    }
                    if (!p.equals(c)) {
                        confirmBox.setError("Las contraseñas no coinciden");
                        return;
                    }
                    create.setEnabled(false);
                    FirebaseAuth auth = FirebaseAuth.getInstance();
                    auth.createUserWithEmailAndPassword(e, p)
                            .addOnCompleteListener(
                                    this,
                                    created -> {
                                        if (!created.isSuccessful()) {
                                            create.setEnabled(true);
                                            Toast.makeText(
                                                            this,
                                                            FirebaseErrors.describe(
                                                                    created.getException()),
                                                            Toast.LENGTH_LONG)
                                                    .show();
                                            return;
                                        }
                                        FirebaseUser user = auth.getCurrentUser();
                                        if (user == null) {
                                            create.setEnabled(true);
                                            Toast.makeText(
                                                            this,
                                                            "No se pudo obtener el usuario",
                                                            Toast.LENGTH_LONG)
                                                    .show();
                                            return;
                                        }
                                        // Guardar el perfil en Room y programar su envío a
                                        // Firestore.
                                        // No esperar una respuesta de Firestore mientras no hay
                                        // conexión.
                                        new UserRepository(getApplicationContext(), user.getUid())
                                                .saveRegistration(
                                                        n,
                                                        user.getEmail(),
                                                        () ->
                                                                runOnUiThread(
                                                                        () -> {
                                                                            create.setEnabled(true);
                                                                            Toast.makeText(
                                                                                            this,
                                                                                            "Cuenta creada. Perfil guardado localmente; se sincronizará al disponer de conexión.",
                                                                                            Toast
                                                                                                    .LENGTH_LONG)
                                                                                    .show();
                                                                            auth.signOut();
                                                                            startActivity(
                                                                                    new android
                                                                                                    .content
                                                                                                    .Intent(
                                                                                                    this,
                                                                                                    MainActivity
                                                                                                            .class)
                                                                                            .addFlags(
                                                                                                    android
                                                                                                            .content
                                                                                                            .Intent
                                                                                                            .FLAG_ACTIVITY_CLEAR_TOP));
                                                                            finish();
                                                                        }));
                                    });
                });
    }
}
