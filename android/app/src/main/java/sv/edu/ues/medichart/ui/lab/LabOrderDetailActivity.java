package sv.edu.ues.medichart.ui.lab;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.LabOrderCache;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.LabResultItemDto;
import sv.edu.ues.medichart.data.remote.dto.LabResultRequest;
import sv.edu.ues.medichart.data.remote.dto.LabResultsRequest;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

/** Detalle de una orden: resultados clave-valor, publicación o elección de laboratorio. */
public class LabOrderDetailActivity extends BaseAuthenticatedActivity {

    private static final String[] STATUSES = {"EN_PROCESO", "LISTO", "DISPONIBLE"};
    private static final String[] STATUS_LABELS = {
            "En proceso", "Listo para subir", "Resultado disponible"
    };

    private final Gson gson = new Gson();
    private final List<LabResultItemDto> results = new ArrayList<>();

    private long orderId;
    private long expectedVersion;
    private String status;
    private String labName;
    private String note;
    private Spinner statusSpinner;
    private EditText noteInput;
    private MaterialButton saveButton;
    private TextView statusView;
    private EditText keyInput;
    private EditText valueInput;
    private LinearLayout resultsContainer;
    private TextView resultsView;
    private MaterialButton saveResultsButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_lab_order_detail);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Detalle de orden");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        orderId = getIntent().getLongExtra(Router.EXTRA_ORDER_ID, 0L);
        expectedVersion = getIntent().getLongExtra(Router.EXTRA_ORDER_UPDATED_AT, 0L);
        status = getIntent().getStringExtra(Router.EXTRA_ORDER_STATUS);
        labName = getIntent().getStringExtra(Router.EXTRA_ORDER_LAB_NAME);
        note = getIntent().getStringExtra(Router.EXTRA_ORDER_NOTE);
        final boolean authorized = getIntent().getBooleanExtra(Router.EXTRA_ORDER_AUTHORIZED, false);
        long createdAt = getIntent().getLongExtra(Router.EXTRA_ORDER_CREATED_AT, 0L);

        ((TextView) findViewById(R.id.detail_patient)).setText(
                textOr(getIntent().getStringExtra(Router.EXTRA_ORDER_PATIENT_NAME), "Paciente"));
        ((TextView) findViewById(R.id.detail_exam)).setText(
                "Examen: " + textOr(getIntent().getStringExtra(Router.EXTRA_ORDER_EXAM), "—"));
        statusView = findViewById(R.id.detail_status);
        Statuses.apply(statusView, status);
        ((TextView) findViewById(R.id.detail_created)).setText(createdAt > 0L
                ? "Fecha: " + Formats.shortDate(createdAt) : "Fecha: —");
        ((TextView) findViewById(R.id.detail_ordered_by)).setText("Ordenado por: "
                + textOr(getIntent().getStringExtra(Router.EXTRA_ORDER_ORDERED_BY), "—"));
        ((TextView) findViewById(R.id.detail_lab)).setText("Laboratorio: "
                + textOr(labName, "Sin asignar"));
        ((TextView) findViewById(R.id.detail_authorized)).setText("Autorización: "
                + (authorized ? "Autorizado" : "Sin autorizar"));
        ((TextView) findViewById(R.id.detail_note)).setText(
                "Nota: " + textOr(note, "Sin nota registrada"));
        resultsView = findViewById(R.id.detail_results);

        statusSpinner = findViewById(R.id.spinner_status);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, STATUS_LABELS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        statusSpinner.setAdapter(adapter);
        for (int i = 0; i < STATUSES.length; i++) {
            if (STATUSES[i].equalsIgnoreCase(textOr(status, ""))) {
                statusSpinner.setSelection(i);
                break;
            }
        }
        noteInput = findViewById(R.id.input_note);
        noteInput.setText(textOr(note, ""));
        saveButton = findViewById(R.id.btn_save_result);
        saveButton.setOnClickListener(v -> saveResult());

        keyInput = findViewById(R.id.input_result_key);
        valueInput = findViewById(R.id.input_result_value);
        resultsContainer = findViewById(R.id.results_container);
        saveResultsButton = findViewById(R.id.btn_save_results);
        findViewById(R.id.btn_add_result).setOnClickListener(v -> addResult());
        saveResultsButton.setOnClickListener(v -> saveResults());
        findViewById(R.id.btn_mark_available).setOnClickListener(v -> markAvailable());

        findViewById(R.id.btn_select_lab).setOnClickListener(v ->
                Router.openSelectLab(this, orderId, textOr(labName, "")));

        loadResults();
        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        Role role = Role.from(current.role);
        if (role == Role.LABORATORIO) {
            findViewById(R.id.results_action_card).setVisibility(View.VISIBLE);
        } else if (role == Role.PACIENTE || role == Role.DOCTOR) {
            boolean authorized = getIntent().getBooleanExtra(Router.EXTRA_ORDER_AUTHORIZED, false);
            boolean assigned = authorized && labName != null && !labName.trim().isEmpty();
            findViewById(R.id.btn_select_lab).setVisibility(assigned ? View.GONE : View.VISIBLE);
        } else {
            UiUtils.toast(this, "Sólo consulta: no puedes modificar esta orden");
        }
    }

    /** Los resultados viajan en la caché local para poder consultarlos sin conexión. */
    private void loadResults() {
        app.runAsync(() -> {
            LabOrderCache cached = orderId > 0L
                    ? app.getDatabase().labOrderDao().findById(orderId) : null;
            List<LabResultItemDto> items = parseResults(
                    cached == null ? null : cached.resultsJson);
            final List<LabResultItemDto> loaded = items;
            app.runOnMain(() -> {
                if (isFinishing()) {
                    return;
                }
                results.clear();
                results.addAll(loaded);
                renderResults();
            });
        });
    }

    private List<LabResultItemDto> parseResults(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<>();
        }
        try {
            Type type = new TypeToken<List<LabResultItemDto>>() { }.getType();
            List<LabResultItemDto> items = gson.fromJson(json, type);
            return items != null ? items : new ArrayList<>();
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    private void renderResults() {
        resultsContainer.removeAllViews();
        if (results.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Sin resultados registrados.");
            empty.setTextColor(getColor(R.color.on_surface_variant));
            empty.setTextSize(13f);
            resultsContainer.addView(empty);
        }
        for (LabResultItemDto item : results) {
            TextView row = new TextView(this);
            row.setText(textOr(item.key, "—") + ": " + textOr(item.value, "—"));
            row.setTextColor(getColor(R.color.on_surface));
            row.setTextSize(13f);
            row.setBackgroundResource(R.drawable.bg_card);
            row.setPadding(UiUtils.dp(this, 10), UiUtils.dp(this, 8),
                    UiUtils.dp(this, 10), UiUtils.dp(this, 8));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = UiUtils.dp(this, 6);
            row.setLayoutParams(params);
            resultsContainer.addView(row);
        }
        String summary = summary(results);
        resultsView.setText("Resultados: " + (summary.isEmpty() ? "—" : summary));
        saveResultsButton.setEnabled(!results.isEmpty());
    }

    private void addResult() {
        String key = text(keyInput);
        String value = text(valueInput);
        if (key.isEmpty() || value.isEmpty()) {
            UiUtils.toast(this, "Escribe la prueba y su valor");
            return;
        }
        if (key.length() > 100 || value.length() > 300) {
            UiUtils.toast(this, "El resultado clave-valor es demasiado largo");
            return;
        }
        results.add(new LabResultItemDto(key, value));
        keyInput.setText("");
        valueInput.setText("");
        renderResults();
    }

    private void saveResults() {
        if (orderId <= 0L) {
            UiUtils.toast(this, "No se identificó la orden");
            return;
        }
        if (results.isEmpty()) {
            UiUtils.toast(this, "Agrega al menos un resultado");
            return;
        }
        LabResultsRequest request = new LabResultsRequest(new ArrayList<>(results));
        String noteText = summary(results);
        saveResultsButton.setEnabled(false);
        app.runAsync(() -> {
            LabOrderCache cached = app.getDatabase().labOrderDao().findById(orderId);
            if (cached != null) {
                cached.status = "MUESTRA_RECIBIDA";
                cached.note = noteText;
                cached.resultsJson = gson.toJson(results);
                cached.cachedAt = System.currentTimeMillis();
                app.getDatabase().labOrderDao().insert(cached);
            }
            app.getSyncRepository().enqueueLabResults(userId, orderId, request, expectedVersion);
            app.scheduleSync();

            app.runOnMain(() -> {
                saveResultsButton.setEnabled(true);
                status = "MUESTRA_RECIBIDA";
                note = noteText;
                Statuses.apply(statusView, status);
                updateNoteView();
                UiUtils.toast(this, "Muestra recibida. Se sincronizará automáticamente.");
                refreshSyncBanner();
            });
        });
    }

    private void markAvailable() {
        if (orderId <= 0L || results.isEmpty()) {
            UiUtils.toast(this, "Primero guarda los resultados del examen");
            return;
        }
        String noteText = summary(results);
        LabResultRequest request = new LabResultRequest("DISPONIBLE", noteText);
        app.runAsync(() -> {
            LabOrderCache cached = app.getDatabase().labOrderDao().findById(orderId);
            if (cached != null) {
                cached.status = "DISPONIBLE";
                cached.note = noteText;
                cached.cachedAt = System.currentTimeMillis();
                app.getDatabase().labOrderDao().insert(cached);
            }
            // El guardado de resultados ya cambió la versión en el servidor.
            app.getSyncRepository().enqueueLabResult(userId, orderId, request, 0L);
            app.scheduleSync();

            app.runOnMain(() -> {
                status = "DISPONIBLE";
                note = noteText;
                Statuses.apply(statusView, status);
                updateNoteView();
                UiUtils.toast(this, "Resultado disponible para el paciente.");
                refreshSyncBanner();
            });
        });
    }

    private void saveResult() {
        if (orderId <= 0L) {
            UiUtils.toast(this, "No se identificó la orden");
            return;
        }
        String newStatus = STATUSES[statusSpinner.getSelectedItemPosition()];
        String newNote = noteInput.getText().toString().trim();
        if ("DISPONIBLE".equals(newStatus) && newNote.isEmpty()) {
            UiUtils.toast(this, "Escribe el resultado del examen");
            return;
        }
        if (newNote.length() > 500) {
            UiUtils.toast(this, "El resultado no puede superar los 500 caracteres");
            return;
        }
        saveButton.setEnabled(false);
        app.runAsync(() -> {
            LabResultRequest request = new LabResultRequest(newStatus, newNote);
            LabOrderCache cached = app.getDatabase().labOrderDao().findById(orderId);
            if (cached != null) {
                cached.status = newStatus;
                cached.note = newNote;
                cached.cachedAt = System.currentTimeMillis();
                app.getDatabase().labOrderDao().insert(cached);
            }
            app.getSyncRepository().enqueueLabResult(userId, orderId, request, expectedVersion);
            app.scheduleSync();

            app.runOnMain(() -> {
                saveButton.setEnabled(true);
                status = newStatus;
                note = newNote;
                Statuses.apply(statusView, status);
                updateNoteView();
                UiUtils.toast(this, "Resultado guardado. Se sincronizará automáticamente.");
                refreshSyncBanner();
            });
        });
    }

    private void updateNoteView() {
        ((TextView) findViewById(R.id.detail_note)).setText(
                "Nota: " + textOr(note, "Sin nota registrada"));
    }

    private static String summary(List<LabResultItemDto> items) {
        StringBuilder result = new StringBuilder();
        for (LabResultItemDto item : items) {
            if (result.length() > 0) {
                result.append(" | ");
            }
            result.append(textOr(item.key, "—")).append(": ").append(textOr(item.value, "—"));
        }
        if (result.length() > 500) {
            result.setLength(497);
            result.append("...");
        }
        return result.toString();
    }

    private String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private static String textOr(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }
}
