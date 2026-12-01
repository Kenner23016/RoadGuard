package io.github.kenner23016.roadguard.ui.maintenance;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.work.WorkManager;
import androidx.work.WorkInfo;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;
import io.github.kenner23016.roadguard.data.repository.MaintenanceRepository;
import io.github.kenner23016.roadguard.ui.auth.MainActivity;

public class MaintenanceActivity extends AppCompatActivity {
    private MaintenanceRepository repository;
    private LinearLayout container;
    private TextView message;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_maintenance);
        io.github.kenner23016.roadguard.ui.common.Navigation.attach(this, 1);
        Toolbar toolbar = findViewById(R.id.toolbarMaintenance);
        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        repository = new MaintenanceRepository(getApplicationContext(), user.getUid());
        WorkManager.getInstance(this)
                .getWorkInfosForUniqueWorkLiveData("roadguard_sync_" + user.getUid())
                .observe(
                        this,
                        statuses -> {
                            TextView syncStatus = findViewById(R.id.syncStatus);
                            syncStatus.setText(
                                    io.github.kenner23016.roadguard.data.sync.SyncStatus.read(
                                            this, user.getUid()));
                            refresh();
                            if (statuses != null)
                                for (WorkInfo info : statuses) {
                                    if (info.getState() == WorkInfo.State.SUCCEEDED) {
                                        refresh();
                                        break;
                                    }
                                }
                        });
        container = findViewById(R.id.maintenanceContainer);
        message = findViewById(R.id.maintenanceMessage);
        findViewById(R.id.btnAddMaintenance)
                .setOnClickListener(
                        v -> startActivity(new Intent(this, MaintenanceFormActivity.class)));
        findViewById(R.id.btnSyncMaintenance)
                .setOnClickListener(
                        v -> {
                            repository.requestSync();
                            Toast.makeText(
                                            this,
                                            "Sincronización programada. Se reintentará al disponer de internet.",
                                            Toast.LENGTH_LONG)
                                    .show();
                        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (repository != null) {
            refresh();
            repository.requestSync();
            repository.loadRemote(() -> runOnUiThread(this::refresh));
        }
    }

    private void refresh() {
        repository.list(items -> runOnUiThread(() -> render(items)));
    }

    private void render(List<MaintenanceEntity> items) {
        container.removeAllViews();
        message.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        long preventive = items.stream().filter(e -> "PREVENTIVO".equals(e.tipo)).count();
        TextView summary = new TextView(this);
        summary.setText(
                "Preventivos: "
                        + preventive
                        + "  ·  Modificaciones: "
                        + (items.size() - preventive));
        summary.setTextColor(getColor(R.color.rg_navy));
        summary.setPadding(0, 16, 0, 24);
        container.addView(summary);
        NumberFormat money = NumberFormat.getCurrencyInstance(Locale.US);
        for (MaintenanceEntity e : items) {
            TextView label = new TextView(this);
            label.setText(
                    e.nombre
                            + "  •  "
                            + e.tipo
                            + "\n"
                            + money.format(e.costoCentavos / 100.0)
                            + (e.fechaProxima == null ? "" : "  •  Próximo: " + e.fechaProxima)
                            + (e.pendiente ? "\n⏳ Pendiente de sincronizar" : "\n✓ Sincronizado"));
            label.setTextColor(getColor(R.color.rg_navy));
            label.setTextSize(16);
            label.setPadding(18, 22, 18, 22);
            label.setBackgroundResource(R.drawable.bg_panel);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.bottomMargin = 12;
            container.addView(label, params);
            label.setOnClickListener(
                    v ->
                            startActivity(
                                    new Intent(this, MaintenanceFormActivity.class)
                                            .putExtra("id", e.id)));
        }
    }
}
