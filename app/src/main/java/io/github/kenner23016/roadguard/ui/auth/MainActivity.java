package io.github.kenner23016.roadguard.ui.auth;

import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.ui.home.HomeActivity;
import io.github.kenner23016.roadguard.core.validation.Validation;
import io.github.kenner23016.roadguard.core.error.FirebaseErrors;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {
    private EditText email, password;
    private CheckBox remember;
    private Button enter;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            openHome();
            return;
        }
        setContentView(R.layout.activity_main);
        email = findViewById(R.id.edtCorreo);
        password = findViewById(R.id.edtContrasena);
        remember = findViewById(R.id.checkRecordar);
        enter = findViewById(R.id.btnEntrar);
        SharedPreferences prefs = getSharedPreferences("roadguard_preferences", MODE_PRIVATE);
        remember.setChecked(prefs.getBoolean("remember_email", false));
        if (remember.isChecked()) email.setText(prefs.getString("email", ""));
        findViewById(R.id.btnRegistro)
                .setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
        enter.setOnClickListener(
                v -> {
                    String mail = email.getText().toString().trim();
                    String pass = password.getText().toString();
                    if (!Validation.validEmail(mail)) {
                        email.setError("Introduce un correo válido");
                        email.requestFocus();
                        return;
                    }
                    if (pass.isEmpty()) {
                        password.setError("Ingresa tu contraseña");
                        password.requestFocus();
                        return;
                    }
                    enter.setEnabled(false);
                    auth.signInWithEmailAndPassword(mail, pass)
                            .addOnCompleteListener(
                                    this,
                                    task -> {
                                        enter.setEnabled(true);
                                        if (!task.isSuccessful()) {
                                            Toast.makeText(
                                                            this,
                                                            FirebaseErrors.describe(
                                                                    task.getException()),
                                                            Toast.LENGTH_LONG)
                                                    .show();
                                            return;
                                        }
                                        prefs.edit()
                                                .putBoolean("remember_email", remember.isChecked())
                                                .putString(
                                                        "email", remember.isChecked() ? mail : "")
                                                .apply();
                                        openHome();
                                    });
                });
    }

    private void openHome() {
        startActivity(
                new Intent(this, HomeActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
