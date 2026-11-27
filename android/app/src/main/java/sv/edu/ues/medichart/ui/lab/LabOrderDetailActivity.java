package sv.edu.ues.medichart.ui.lab;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.LabResultRequest;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

/** Detalle de una orden: carga de resultado (laboratorio) o elección de laboratorio. */
public class LabOrderDetailActivity extends BaseAuthenticatedActivity {

    private static final String[] STATUSES = {"EN_PROCESO", "LISTO", "DISPONIBLE"};
    private static final String[] STATUS_LABELS = {
            "En proceso", "Listo para subir", "Resultado disponible"
    };

    private long orderId;
    private long expectedVersion;
    private String status;
    private String labName;
    private String note;
    private Spinner statusSpinner;
    private EditText noteInput;
    private MaterialButton saveButton;
    private TextView statusView;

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
        boolean authorized = getIntent().getBooleanExtra(Router.EXTRA_ORDER_AUTHORIZED, false);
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

        findViewById(R.id.btn_select_lab).setOnClickListener(v ->
                Router.openSelectLab(this, orderId, textOr(labName, "")));

        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        Role role = Role.from(current.role);
        if (role == Role.LABORATORIO) {
            findViewById(R.id.lab_action_card).setVisibility(View.VISIBLE);
        } else if (role == Role.PACIENTE || role == Role.DOCTOR) {
            findViewById(R.id.btn_select_lab).setVisibility(View.VISIBLE);
        } else {
            UiUtils.toast(this, "Sólo consulta: no puedes modificar esta orden");
        }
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
            sv.edu.ues.medichart.data.local.entity.LabOrderCache cached =
                    app.getDatabase().labOrderDao().findById(orderId);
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
                ((TextView) findViewById(R.id.detail_note)).setText(
                        "Nota: " + textOr(note, "Sin nota registrada"));
                UiUtils.toast(LabOrderDetailActivity.this,
                        "Resultado guardado. Se sincronizará automáticamente.");
                refreshSyncBanner();
            });
        });
    }

    private String textOr(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }
}
