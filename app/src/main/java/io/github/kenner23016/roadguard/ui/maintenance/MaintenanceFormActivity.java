package io.github.kenner23016.roadguard.ui.maintenance;

import android.os.Bundle;
import android.app.DatePickerDialog;
import java.util.Calendar;
import java.util.Locale;
import java.text.SimpleDateFormat;
import java.text.ParsePosition;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.firebase.auth.FirebaseAuth;
import java.math.BigDecimal;
import io.github.kenner23016.roadguard.core.validation.EntryValidation;
import java.util.List;
import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.data.local.entity.MaintenanceEntity;
import io.github.kenner23016.roadguard.data.repository.MaintenanceRepository;

public class MaintenanceFormActivity extends AppCompatActivity {
    private EditText name, cost, date, km;
    private Spinner type;
    private MaintenanceEntity item;
    private MaintenanceRepository repository;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_maintenance_form);
        Toolbar bar = findViewById(R.id.toolbarMaintenanceForm);
        setSupportActionBar(bar);
        bar.setNavigationIcon(R.drawable.ic_arrow_back);
        bar.setNavigationOnClickListener(v -> finish());
        repository =
                new MaintenanceRepository(
                        getApplicationContext(), FirebaseAuth.getInstance().getUid());
        name = findViewById(R.id.edtMaintenanceName);
        cost = findViewById(R.id.edtMaintenanceCost);
        date = findViewById(R.id.edtMaintenanceDate);
        km = findViewById(R.id.edtMaintenanceKm);
        date.setKeyListener(null); // Solo calendario, no teclado numérico
        date.setFocusable(false);
        date.setOnClickListener(v -> showDatePicker());
        findViewById(R.id.btnClearMaintenanceDate).setOnClickListener(v -> date.setText(""));
        type = findViewById(R.id.spinnerMaintenanceType);
        type.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_dropdown_item,
                        new String[] {"PREVENTIVO", "MODIFICACION"}));
        findViewById(R.id.btnCancelMaintenance).setOnClickListener(v -> finish());
        findViewById(R.id.btnSaveMaintenance).setOnClickListener(v -> save());
        findViewById(R.id.btnDeleteMaintenance).setOnClickListener(v -> confirmDelete());
        String id = getIntent().getStringExtra("id");
        findViewById(R.id.btnDeleteMaintenance)
                .setVisibility(id == null ? android.view.View.GONE : android.view.View.VISIBLE);
        if (id != null) {
            repository.list(
                    items ->
                            runOnUiThread(
                                    () -> {
                                        for (MaintenanceEntity e : items)
                                            if (e.id.equals(id)) {
                                                item = e;
                                                populate();
                                                break;
                                            }
                                        if (item == null) {
                                            Toast.makeText(
                                                            this,
                                                            "Registro no encontrado",
                                                            Toast.LENGTH_SHORT)
                                                    .show();
                                            finish();
                                        }
                                    }));
        }
    }

    private void showDatePicker() {
        Calendar selection = Calendar.getInstance();
        String current = date.getText().toString();
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            fmt.setLenient(false);
            java.util.Date parsed = fmt.parse(current);
            if (parsed != null) selection.setTime(parsed);
        } catch (Exception ignored) {
        }
        new DatePickerDialog(
                        this,
                        (picker, year, month, day) ->
                                date.setText(
                                        String.format(
                                                Locale.US, "%04d-%02d-%02d", year, month + 1, day)),
                        selection.get(Calendar.YEAR),
                        selection.get(Calendar.MONTH),
                        selection.get(Calendar.DAY_OF_MONTH))
                .show();
    }

    private void populate() {
        name.setText(item.nombre);
        cost.setText(new BigDecimal(item.costoCentavos).movePointLeft(2).toPlainString());
        type.setSelection("MODIFICACION".equals(item.tipo) ? 1 : 0);
        if (item.fechaProxima != null) date.setText(item.fechaProxima);
        if (item.kilometrajeProximo != null) km.setText(String.valueOf(item.kilometrajeProximo));
    }

    private void save() {
        String n = name.getText().toString().trim(), c = cost.getText().toString().trim();
        if (!EntryValidation.validName(n)) {
            name.setError("Escribe entre 3 y 200 caracteres");
            return;
        }
        long cents;
        try {
            cents = EntryValidation.moneyCents(c, true);
        } catch (Exception ex) {
            cost.setError("Costo de $0.00 a $1,000,000,000.00, máximo dos decimales");
            return;
        }
        String next = date.getText().toString().trim();
        if (!next.isEmpty()) {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            fmt.setLenient(false);
            ParsePosition pos = new ParsePosition(0);
            if (fmt.parse(next, pos) == null || pos.getIndex() != next.length()) {
                Toast.makeText(this, "Selecciona una fecha válida", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        Integer mileage = null;
        try {
            String k = km.getText().toString().trim();
            if (!k.isEmpty()) {
                mileage = Integer.parseInt(k);
                if (mileage < 0) throw new IllegalArgumentException();
            }
        } catch (Exception ex) {
            km.setError("Kilometraje entero positivo");
            return;
        }
        if (item == null) item = new MaintenanceEntity();
        item.nombre = n;
        item.tipo = type.getSelectedItem().toString();
        item.costoCentavos = cents;
        item.fechaProxima = next.isEmpty() ? null : next;
        item.kilometrajeProximo = mileage;
        findViewById(R.id.btnSaveMaintenance).setEnabled(false);
        repository.save(
                item,
                () ->
                        runOnUiThread(
                                () -> {
                                    Toast.makeText(this, "Guardado localmente", Toast.LENGTH_SHORT)
                                            .show();
                                    finish();
                                }));
    }

    private void confirmDelete() {
        if (item == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Eliminar mantenimiento")
                .setMessage("¿Eliminar este mantenimiento? Se sincronizará cuando haya internet.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(
                        "Eliminar",
                        (dialog, which) ->
                                repository.remove(item, () -> runOnUiThread(this::finish)))
                .show();
    }
}
