package io.github.kenner23016.roadguard.ui.home;

import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.ui.profile.ProfileActivity;
import io.github.kenner23016.roadguard.ui.maps.MapsActivity;
import io.github.kenner23016.roadguard.ui.auth.MainActivity;
import io.github.kenner23016.roadguard.data.repository.UserRepository;
import io.github.kenner23016.roadguard.data.repository.MaintenanceRepository;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class HomeActivity extends AppCompatActivity {
    private TextView greeting;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            openLogin();
            return;
        }
        setContentView(R.layout.activity_home);
        io.github.kenner23016.roadguard.ui.common.Navigation.attach(this, 0);
        Toolbar toolbar = findViewById(R.id.toolbarHome);
        setSupportActionBar(toolbar);
        new MaintenanceRepository(getApplicationContext(), user.getUid()).requestSync();
        io.github.kenner23016.roadguard.data.sync.ReminderWorker.schedule(this);
        io.github.kenner23016.roadguard.data.sync.ReminderWorker.checkSoon(this);
        greeting = findViewById(R.id.txtBienvenida);
        greeting.setText("Bienvenido a RoadGuard");
        UserRepository users = new UserRepository(getApplicationContext(), user.getUid());
        users.loadLocal(
                local ->
                        runOnUiThread(
                                () -> {
                                    if (!isFinishing()
                                            && local != null
                                            && !local.nombreCompleto.isEmpty())
                                        greeting.setText(
                                                "¡Bienvenido, " + local.nombreCompleto + "!");
                                }));
        findViewById(R.id.btnMapa)
                .setOnClickListener(v -> startActivity(new Intent(this, MapsActivity.class)));
        findViewById(R.id.btnTrips).setOnClickListener(v -> openModule(3));
        findViewById(R.id.btnExpenses).setOnClickListener(v -> openModule(2));
        findViewById(R.id.btnReminders).setOnClickListener(v -> openModule(4));
        findViewById(R.id.btnVehicle).setOnClickListener(v -> openModule(5));
        findViewById(R.id.btnPerfil)
                .setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.btnMantenimientos)
                .setOnClickListener(
                        v ->
                                startActivity(
                                        new Intent(
                                                this,
                                                io.github.kenner23016.roadguard.ui.maintenance
                                                        .MaintenanceActivity.class)));
        FirebaseFirestore.getInstance()
                .collection("usuarios")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(
                        document -> {
                            if (!isFinishing() && document.exists()) {
                                String name = document.getString("nombreCompleto");
                                if (name != null && !name.trim().isEmpty())
                                    users.loadLocal(
                                            local ->
                                                    runOnUiThread(
                                                            () -> {
                                                                if (!isFinishing()
                                                                        && (local == null
                                                                                || !local.pendiente))
                                                                    greeting.setText(
                                                                            "¡Bienvenido, "
                                                                                    + name
                                                                                    + "!");
                                                            }));
                            }
                        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        if (current != null)
            new MaintenanceRepository(getApplicationContext(), current.getUid()).requestSync();
    }

    private void openModule(int module) {
        startActivity(
                new Intent(this, io.github.kenner23016.roadguard.ui.modules.ModulesActivity.class)
                        .putExtra("module", module));
    }

    private void openLogin() {
        startActivity(
                new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
