package io.github.kenner23016.roadguard.ui.modules;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.work.WorkManager;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.math.BigDecimal;
import android.text.Editable;
import android.text.TextWatcher;
import io.github.kenner23016.roadguard.core.validation.EntryValidation;
import io.github.kenner23016.roadguard.ui.common.ScreenActivity;
import io.github.kenner23016.roadguard.data.repository.*;
import io.github.kenner23016.roadguard.data.local.entity.*;
import io.github.kenner23016.roadguard.core.validation.VehicleStats;
import io.github.kenner23016.roadguard.data.sync.*;
import io.github.kenner23016.roadguard.services.TripService;

public class ModulesActivity extends ScreenActivity {
    private RecordRepository repo;
    private List<RecordEntity> records = new ArrayList<>();
    private List<MaintenanceEntity> maintenance = new ArrayList<>();
    private int module;
    private Bundle pendingRestore;
    private EditText draftName, draftAmount, draftLiters;
    private Spinner draftType;
    private long[] draftTime;
    private TextView draftDate;
    private String draftId = "";
    private long from = 0, to = Long.MAX_VALUE;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean editing = false, saving = false, settingsDirty = false;
    private final Runnable tick =
            new Runnable() {
                public void run() {
                    if (module == 3 && !editing) load();
                    handler.postDelayed(this, 2000);
                }
            };
    private static final int NUMBER = InputType.TYPE_CLASS_NUMBER,
            DECIMAL = NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        pendingRestore = state;
        if (state != null) {
            from = state.getLong("rangeFrom", 0);
            to = state.getLong("rangeTo", Long.MAX_VALUE);
        }
        module = getIntent().getIntExtra("module", 2);
        if (!screen(
                module == 2
                        ? "Gestión de gastos"
                        : module == 3
                                ? "Gestión de viajes"
                                : module == 4 ? "Notificaciones" : "Mi vehículo",
                module == 5 ? -1 : module)) return;
        repo = new RecordRepository(this, uid);
        WorkManager.getInstance(this)
                .getWorkInfosForUniqueWorkLiveData("roadguard_sync_" + uid)
                .observe(
                        this,
                        x -> {
                            if (!editing && !settingsDirty) load();
                        });
        MaintenanceSyncScheduler.schedule(this, uid);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (repo != null) {
            load();
            handler.postDelayed(tick, 2000);
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    // Carga los datos locales y conserva el formulario si el usuario está editando.
    private void load() {
        repo.list(
                values ->
                        new MaintenanceRepository(this, uid)
                                .list(
                                        items ->
                                                runOnUiThread(
                                                        () -> {
                                                            if (isFinishing()
                                                                    || editing
                                                                    || settingsDirty) return;
                                                            records = values;
                                                            maintenance = items;
                                                            render();
                                                            Bundle restore = pendingRestore;
                                                            pendingRestore = null;
                                                            if (restore != null
                                                                    && restore.getBoolean(
                                                                            "expenseEditing")) {
                                                                RecordEntity existing = null;
                                                                String id =
                                                                        restore.getString(
                                                                                "draftId", "");
                                                                for (RecordEntity e : records)
                                                                    if (e.id.equals(id))
                                                                        existing = e;
                                                                expenseForm(existing);
                                                                draftName.setText(
                                                                        restore.getString(
                                                                                "draftName", ""));
                                                                draftAmount.setText(
                                                                        restore.getString(
                                                                                "draftAmount", ""));
                                                                draftLiters.setText(
                                                                        restore.getString(
                                                                                "draftLiters", ""));
                                                                draftType.setSelection(
                                                                        restore.getInt(
                                                                                "draftType", 0));
                                                                draftTime[0] =
                                                                        restore.getLong(
                                                                                "draftTime",
                                                                                System
                                                                                        .currentTimeMillis());
                                                                draftDate.setText(
                                                                        "Fecha y hora: "
                                                                                + date(
                                                                                        draftTime[
                                                                                                0]));
                                                            }
                                                        })));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong("rangeFrom", from);
        state.putLong("rangeTo", to);
        if (editing && draftName != null) {
            state.putBoolean("expenseEditing", true);
            state.putString("draftId", draftId);
            state.putString("draftName", draftName.getText().toString());
            state.putString("draftAmount", draftAmount.getText().toString());
            state.putString("draftLiters", draftLiters.getText().toString());
            state.putInt("draftType", draftType.getSelectedItemPosition());
            state.putLong("draftTime", draftTime[0]);
        }
    }

    private String money(long cents) {
        return String.format(Locale.US, "$%,.2f", cents / 100.0);
    }

    private String date(long stamp) {
        return Instant.ofEpochMilli(stamp)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    private String km(double meters) {
        return String.format(Locale.US, "%.2f km", meters / 1000);
    }

    private RecordEntity find(String type) {
        for (RecordEntity e : records) if (e.tipo.equals(type)) return e;
        return null;
    }

    // Dibuja el módulo seleccionado dentro del contenedor de esta pantalla.
    private void render() {
        body.removeAllViews();
        if (module == 2) expenses();
        else if (module == 3) trips();
        else if (module == 4) reminders();
        else vehicle();
    }

    private boolean inRange(long time) {
        return time >= from && time <= to;
    }

    // Resume los gastos del período y construye el historial de movimientos.
    private void expenses() {
        heading("Gastos totales");
        text("Mantenimiento, gasolina y otros gastos de tu vehículo.", 15);
        button(
                "Filtrar por fechas",
                () ->
                        pickDate(
                                from == 0 ? System.currentTimeMillis() : from,
                                false,
                                start -> {
                                    from = start;
                                    pickDate(
                                            System.currentTimeMillis(),
                                            true,
                                            end -> {
                                                if (end < from) {
                                                    from = 0;
                                                    to = Long.MAX_VALUE;
                                                    toast("El fin debe ser posterior al inicio");
                                                } else to = end;
                                                render();
                                            });
                                }));
        if (from != 0) {
            text("Desde " + date(from) + " hasta " + date(to), 13);
            button(
                    "Ver todos",
                    () -> {
                        from = 0;
                        to = Long.MAX_VALUE;
                        render();
                    });
        }
        long service = 0, fuel = 0, other = 0;
        int count = 0;
        for (MaintenanceEntity m : maintenance)
            if (inRange(m.fechaCreacion)) {
                service += m.costoCentavos;
                count++;
            }
        for (RecordEntity e : records)
            if (inRange(e.fecha)) {
                if (e.tipo.equals("GASOLINA")) fuel += e.centavos;
                else if (e.tipo.equals("GASTO")) other += e.centavos;
            }
        card(
                "TOTAL DEL PERÍODO\n"
                        + money(service + fuel + other)
                        + "\n\nMantenimientos ("
                        + count
                        + "): "
                        + money(service)
                        + "\nGasolina: "
                        + money(fuel)
                        + "\nOtros: "
                        + money(other));
        button("Registrar nuevo gasto", () -> expenseForm(null));
        text("Historial · toca un gasto para editarlo", 15);
        boolean any = false;
        for (MaintenanceEntity m : maintenance)
            if (inRange(m.fechaCreacion)) {
                any = true;
                card(m.nombre
                                + " · Mantenimiento\n"
                                + money(m.costoCentavos)
                                + " · "
                                + date(m.fechaCreacion))
                        .setOnClickListener(
                                v ->
                                        startActivity(
                                                new Intent(
                                                                this,
                                                                io.github.kenner23016.roadguard.ui
                                                                        .maintenance
                                                                        .MaintenanceFormActivity
                                                                        .class)
                                                        .putExtra("id", m.id)));
            }
        for (RecordEntity e : records)
            if ((e.tipo.equals("GASTO") || e.tipo.equals("GASOLINA")) && inRange(e.fecha)) {
                any = true;
                String extra = "";
                if (e.tipo.equals("GASOLINA")) {
                    RecordEntity previous = null;
                    for (RecordEntity p : records)
                        if (p.tipo.equals("GASOLINA")
                                && p.fecha < e.fecha
                                && (previous == null || p.fecha > previous.fecha)) previous = p;
                    extra =
                            previous == null
                                    ? "\nPrimera carga: aún no hay intervalo de consumo."
                                    : String.format(
                                            Locale.US,
                                            "\n%.2f km registrados desde la carga anterior",
                                            VehicleStats.distanceBetween(
                                                    records, previous.fecha, e.fecha));
                    if (e.cantidad > 0)
                        extra += String.format(Locale.US, "\n%.2f litros", e.cantidad);
                }
                card(e.nombre
                                + " · "
                                + (e.tipo.equals("GASOLINA") ? "Gasolina" : "Otros")
                                + "\n"
                                + money(e.centavos)
                                + " · "
                                + date(e.fecha)
                                + extra
                                + sync(e))
                        .setOnClickListener(v -> expenseForm(e));
            }
        if (!any) card("Aún no hay gastos en este período.");
        text(
                "Las distancias de gasolina incluyen solo viajes registrados completamente entre dos cargas; son aproximadas.",
                13);
    }

    private String sync(RecordEntity e) {
        return e.pendiente ? "\nPendiente de sincronizar" : "\nSincronizado";
    }

    private interface DateResult {
        void done(long stamp);
    }

    private void pickDate(long stamp, boolean end, DateResult cb) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(stamp);
        new DatePickerDialog(
                        this,
                        (v, y, m, d) -> {
                            c.set(y, m, d, end ? 23 : 0, end ? 59 : 0, end ? 59 : 0);
                            c.set(Calendar.MILLISECOND, end ? 999 : 0);
                            cb.done(c.getTimeInMillis());
                        },
                        c.get(Calendar.YEAR),
                        c.get(Calendar.MONTH),
                        c.get(Calendar.DAY_OF_MONTH))
                .show();
    }

    // El mismo formulario permite crear un gasto o editar uno existente.
    private void expenseForm(RecordEntity existing) {
        editing = true;
        body.removeAllViews();
        heading(existing == null ? "Registrar gasto" : "Editar gasto");
        text("Tipo de gasto", 14);
        Spinner type = new Spinner(this);
        type.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_dropdown_item,
                        new String[] {"Gasolina", "Otros"}));
        body.addView(type);
        type.setSelection(existing != null && existing.tipo.equals("GASTO") ? 1 : 0);
        EditText name =
                field(
                        "Descripción",
                        existing == null ? "" : existing.nombre,
                        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText amount =
                field(
                        "Monto (USD)",
                        existing == null
                                ? ""
                                : BigDecimal.valueOf(existing.centavos, 2).toPlainString(),
                        DECIMAL);
        EditText liters =
                field(
                        "Litros de gasolina (opcional)",
                        existing == null || existing.cantidad == 0
                                ? ""
                                : String.valueOf(existing.cantidad),
                        DECIMAL);
        final long[] when = {existing == null ? System.currentTimeMillis() : existing.fecha};
        TextView day = text("Fecha y hora: " + date(when[0]), 16);
        draftName = name;
        draftAmount = amount;
        draftLiters = liters;
        draftType = type;
        draftTime = when;
        draftDate = day;
        draftId = existing == null ? "" : existing.id;
        button(
                "Cambiar fecha y hora",
                () ->
                        pickDate(
                                when[0],
                                false,
                                x -> {
                                    Calendar c = Calendar.getInstance();
                                    c.setTimeInMillis(x);
                                    Calendar now = Calendar.getInstance();
                                    new TimePickerDialog(
                                                    this,
                                                    (v, h, m) -> {
                                                        c.set(Calendar.HOUR_OF_DAY, h);
                                                        c.set(Calendar.MINUTE, m);
                                                        when[0] = c.getTimeInMillis();
                                                        day.setText(
                                                                "Fecha y hora: " + date(when[0]));
                                                    },
                                                    now.get(Calendar.HOUR_OF_DAY),
                                                    now.get(Calendar.MINUTE),
                                                    true)
                                            .show();
                                }));
        button(
                "Guardar gasto",
                () -> {
                    if (saving) return;
                    if (!EntryValidation.validName(name.getText().toString())) {
                        name.setError("Escribe entre 3 y 200 caracteres");
                        return;
                    }
                    long cents;
                    double quantity = 0;
                    try {
                        cents = EntryValidation.moneyCents(amount.getText().toString(), false);
                    } catch (Exception ex) {
                        amount.setError("Monto de $0.01 a $1,000,000,000.00, máximo dos decimales");
                        return;
                    }
                    if (type.getSelectedItemPosition() == 0
                            && !liters.getText().toString().trim().isEmpty())
                        try {
                            quantity =
                                    Double.parseDouble(
                                            liters.getText().toString().trim().replace(',', '.'));
                            if (!Double.isFinite(quantity) || quantity <= 0 || quantity > 10000000)
                                throw new Exception();
                        } catch (Exception ex) {
                            liters.setError(
                                    "Usa una cantidad mayor que cero y hasta 10,000,000 litros");
                            return;
                        }
                    if (when[0] <= 0) {
                        toast("Selecciona una fecha posterior al 1 de enero de 1970");
                        return;
                    }
                    if (when[0] > System.currentTimeMillis()) {
                        toast("El gasto no puede tener fecha futura");
                        return;
                    }
                    RecordEntity e = existing == null ? new RecordEntity() : existing;
                    e.tipo = type.getSelectedItemPosition() == 0 ? "GASOLINA" : "GASTO";
                    e.nombre = name.getText().toString().trim();
                    e.centavos = cents;
                    e.cantidad = quantity;
                    e.fecha = when[0];
                    saving = true;
                    repo.save(
                            e,
                            () ->
                                    runOnUiThread(
                                            () -> {
                                                saving = false;
                                                editing = false;
                                                toast("Gasto guardado en el dispositivo");
                                                load();
                                            }));
                });
        button(
                "Cancelar",
                () -> {
                    editing = false;
                    render();
                });
        if (existing != null) button("Eliminar gasto", () -> delete(existing));
    }

    private void delete(RecordEntity e) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar registro")
                .setMessage("¿Eliminar este registro? El cambio también se sincronizará.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(
                        "Eliminar",
                        (d, w) -> {
                            e.eliminado = true;
                            repo.save(
                                    e,
                                    () ->
                                            runOnUiThread(
                                                    () -> {
                                                        editing = false;
                                                        load();
                                                    }));
                        })
                .show();
    }

    // Muestra el viaje activo y el historial; la captura GPS la realiza TripService.
    private void trips() {
        heading("Tus viajes");
        double total = 0;
        for (RecordEntity e : records) if (e.tipo.equals("VIAJE")) total += e.distancia;
        card("TOTAL RECORRIDO\n" + km(total));
        RecordEntity active = find("VIAJE_ACTIVO");
        if (active != null) {
            card(
                    "VIAJE EN CURSO\n"
                            + km(active.distancia)
                            + "\nInicio: "
                            + date(active.fecha)
                            + "\nLa distancia se actualiza con cada posición GPS válida.");
            button("Terminar viaje", () -> stopTrip());
            text(
                    "Si Android interrumpió la captura, termina este registro para conservar lo capturado. Inicia otro para continuar.",
                    13);
        } else {
            button("Iniciar nuevo viaje", () -> startTrip());
            text(
                    "Se necesita ubicación precisa. La captura continúa con una notificación mientras la app está en segundo plano. No se muestra un mapa.",
                    14);
        }
        boolean any = false;
        for (RecordEntity e : records)
            if (e.tipo.equals("VIAJE")) {
                any = true;
                double hours = (e.fin - e.fecha) / 3600000.0;
                TextView c =
                        card(
                                e.nombre
                                        + "\n"
                                        + date(e.fecha)
                                        + "\n"
                                        + km(e.distancia)
                                        + String.format(
                                                Locale.US,
                                                " · %.1f km/h promedio",
                                                hours > 0 ? e.distancia / 1000 / hours : 0)
                                        + "\nDuración: "
                                        + Math.max(0, (e.fin - e.fecha) / 60000)
                                        + " min"
                                        + sync(e));
                c.setOnLongClickListener(
                        v -> {
                            delete(e);
                            return true;
                        });
            }
        if (!any) card("Tu historial aparecerá después de terminar el primer viaje.");
    }

    // Comprueba permisos y GPS antes de iniciar el servicio de seguimiento.
    private void startTrip() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[] {
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    71);
            return;
        }
        android.location.LocationManager lm =
                (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
        if (!lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
            toast("Activa la ubicación GPS para iniciar un viaje");
            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 72);
            return;
        }
        try {
            ContextCompat.startForegroundService(
                    this, new Intent(this, TripService.class).putExtra("uid", uid));
            toast("Captura iniciada. Esperando señal GPS…");
        } catch (Exception e) {
            toast("No se pudo iniciar la captura. Revisa los permisos de ubicación.");
        }
    }

    private void stopTrip() {
        startService(new Intent(this, TripService.class).setAction("STOP").putExtra("uid", uid));
        toast("Guardando viaje…");
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] results) {
        super.onRequestPermissionsResult(code, p, results);
        if (code == 71) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) startTrip();
            else toast("Se requiere ubicación precisa para medir el recorrido");
        } else if (code == 72) {
            try {
                ContextCompat.startForegroundService(
                        this, new Intent(this, TripService.class).putExtra("uid", uid));
            } catch (Exception e) {
                toast("No fue posible iniciar el viaje");
            }
        }
    }

    // Configura la anticipación y muestra los mantenimientos próximos o vencidos.
    private void reminders() {
        heading("Notificaciones");
        RecordEntity pref = find("PREFERENCIAS");
        text("Anticipación para tus mantenimientos. Deja vacío un criterio para desactivarlo.", 15);
        EditText days =
                field(
                        "Días de anticipación",
                        pref == null
                                ? "3"
                                : pref.cantidad < 0 ? "" : String.valueOf((int) pref.cantidad),
                        NUMBER);
        EditText kms =
                field(
                        "Kilómetros de anticipación",
                        pref == null
                                ? "100"
                                : pref.distancia < 0 ? "" : String.valueOf((int) pref.distancia),
                        NUMBER);
        watchSettings(days, kms);
        button(
                "Guardar preferencias",
                () -> {
                    int d, k;
                    try {
                        d = parseAdvance(days);
                        k = parseAdvance(kms);
                    } catch (Exception ex) {
                        toast("Usa enteros de 1 a 1,000,000 o deja el campo vacío");
                        return;
                    }
                    RecordEntity e = pref == null ? new RecordEntity() : pref;
                    e.id = "preferences_" + uid;
                    e.tipo = "PREFERENCIAS";
                    e.fecha = System.currentTimeMillis();
                    e.cantidad = d;
                    e.distancia = k;
                    repo.save(
                            e,
                            () ->
                                    runOnUiThread(
                                            () -> {
                                                settingsDirty = false;
                                                ReminderWorker.schedule(this);
                                                ReminderWorker.checkSoon(this);
                                                toast("Preferencias guardadas");
                                                load();
                                            }));
                    if (Build.VERSION.SDK_INT >= 33
                            && ContextCompat.checkSelfPermission(
                                            this, Manifest.permission.POST_NOTIFICATIONS)
                                    != PackageManager.PERMISSION_GRANTED)
                        requestPermissions(
                                new String[] {Manifest.permission.POST_NOTIFICATIONS}, 73);
                });
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED)
            text(
                    "Las notificaciones están desactivadas en Android. Los avisos siguen visibles aquí.",
                    14);
        double odometer = VehicleStats.odometer(records);
        text(String.format(Locale.US, "Kilometraje estimado: %.1f km", odometer), 15);
        int d = pref == null ? 3 : (int) pref.cantidad,
                k = pref == null ? 100 : (int) pref.distancia;
        boolean any = false;
        for (MaintenanceEntity m : maintenance)
            if (VehicleStats.due(
                    m.fechaProxima, m.kilometrajeProximo, LocalDate.now(), odometer, d, k)) {
                any = true;
                card("Mantenimiento próximo o vencido\n"
                                + m.nombre
                                + (m.fechaProxima == null ? "" : "\nFecha: " + m.fechaProxima)
                                + (m.kilometrajeProximo == null
                                        ? ""
                                        : "\nA los " + m.kilometrajeProximo + " km"))
                        .setOnClickListener(
                                v ->
                                        startActivity(
                                                new Intent(
                                                                this,
                                                                io.github.kenner23016.roadguard.ui
                                                                        .maintenance
                                                                        .MaintenanceFormActivity
                                                                        .class)
                                                        .putExtra("id", m.id)));
            }
        if (!any) card("No hay mantenimientos dentro de tu anticipación configurada.");
        text(
                "Android ejecuta las comprobaciones de forma periódica; los avisos no son alarmas exactas. Actualiza la próxima fecha o kilometraje después de realizar un mantenimiento.",
                13);
    }

    // Evita que una descarga de datos sobrescriba cambios todavía sin guardar.
    private void watchSettings(EditText... fields) {
        for (EditText field : fields) {
            field.addTextChangedListener(
                    new TextWatcher() {
                        @Override
                        public void beforeTextChanged(
                                CharSequence text, int start, int count, int after) {}

                        @Override
                        public void onTextChanged(
                                CharSequence text, int start, int before, int count) {}

                        @Override
                        public void afterTextChanged(Editable text) {
                            settingsDirty = true;
                        }
                    });
        }
    }

    private int parseAdvance(EditText e) {
        String s = e.getText().toString().trim();
        if (s.isEmpty()) return -1;
        int n = Integer.parseInt(s);
        if (n <= 0 || n > 1000000) throw new IllegalArgumentException();
        return n;
    }

    // Guarda la referencia del kilometraje y permite elegir la apariencia.
    private void vehicle() {
        heading("Un vehículo, todo en orden");
        RecordEntity base = find("VEHICULO");
        EditText name =
                field(
                        "Nombre del vehículo",
                        base == null ? "" : base.nombre,
                        InputType.TYPE_CLASS_TEXT);
        EditText odo =
                field(
                        "Kilometraje actual del tablero",
                        String.format(Locale.US, "%.1f", VehicleStats.odometer(records)),
                        DECIMAL);
        watchSettings(name, odo);
        text(
                "Al guardar se establece una nueva referencia. Los viajes posteriores se sumarán a ella para calcular los avisos por kilometraje.",
                14);
        button(
                "Guardar vehículo",
                () -> {
                    if (find("VIAJE_ACTIVO") != null) {
                        toast("Termina el viaje antes de actualizar el kilometraje");
                        return;
                    }
                    double value;
                    try {
                        value =
                                Double.parseDouble(
                                        odo.getText().toString().trim().replace(',', '.'));
                        if (!Double.isFinite(value) || value < 0 || value > 10000000)
                            throw new Exception();
                    } catch (Exception e) {
                        odo.setError("Kilometraje válido");
                        return;
                    }
                    if (!EntryValidation.validName(name.getText().toString())) {
                        name.setError("Escribe entre 3 y 200 caracteres");
                        return;
                    }
                    RecordEntity e = base == null ? new RecordEntity() : base;
                    e.id = "vehicle_" + uid;
                    e.tipo = "VEHICULO";
                    e.nombre = name.getText().toString().trim();
                    e.cantidad = value;
                    e.fecha = System.currentTimeMillis();
                    repo.save(
                            e,
                            () ->
                                    runOnUiThread(
                                            () -> {
                                                settingsDirty = false;
                                                ReminderWorker.checkSoon(this);
                                                toast("Vehículo guardado");
                                                load();
                                            }));
                });
        heading("Apariencia");
        String[] labels = {"Usar configuración del sistema", "Modo claro", "Modo oscuro"};
        int[] modes = {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES
        };
        for (int i = 0; i < 3; i++) {
            final int mode = modes[i];
            button(
                    labels[i],
                    () -> {
                        getSharedPreferences("appearance", 0).edit().putInt("mode", mode).apply();
                        AppCompatDelegate.setDefaultNightMode(mode);
                    });
        }
    }
}
