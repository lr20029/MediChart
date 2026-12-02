package sv.edu.ues.medichart.ui.history;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.MedicalRecordCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;

/** Historial clínico: los pacientes consultan el propio y el personal busca por paciente. */
public class HistorialMedicoActivity extends BaseAuthenticatedActivity {

    private Role role;
    private boolean allowAllTypes;
    private boolean openFormDirectly;
    private boolean reloadRecordsOnResume;
    private long targetPatientId;
    private String targetPatientName = "";
    private LinearLayout searchResults;
    private LinearLayout recordContainer;
    private TextView selectionLabel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_historial_medico);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Historial médico");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        allowAllTypes = getIntent().getBooleanExtra(Router.EXTRA_ALLOW_ALL_TYPES, true);
        openFormDirectly = getIntent().getBooleanExtra(Router.EXTRA_OPEN_FORM_DIRECTLY, false);
        targetPatientId = getIntent().getLongExtra(Router.EXTRA_PATIENT_ID, 0L);
        targetPatientName = value(getIntent().getStringExtra(Router.EXTRA_PATIENT_NAME));
        searchResults = findViewById(R.id.search_results);
        recordContainer = findViewById(R.id.record_container);
        selectionLabel = findViewById(R.id.selection_label);

        loadUser(this::bindUser);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (reloadRecordsOnResume) {
            reloadRecordsOnResume = false;
            if (targetPatientId > 0L) {
                loadRecords();
                refreshSyncBanner();
            }
        }
    }

    private void bindUser(UserDto current) {
        role = Role.from(current.role);
        if (role == Role.LABORATORIO) {
            UiUtils.toast(this, "El historial médico no está disponible para laboratorio");
            finish();
            return;
        }

        int requestedNav = getIntent().getIntExtra(Router.EXTRA_NAV_ID, Router.NAV_NONE);
        int defaultNav = role == Role.DOCTOR ? R.id.nav_patients : R.id.nav_history;
        setupBottomNav(requestedNav != Router.NAV_NONE ? requestedNav : defaultNav);

        if (role == Role.PACIENTE) {
            targetPatientId = current.id;
            targetPatientName = value(current.fullName);
            findViewById(R.id.search_card).setVisibility(View.GONE);
            findViewById(R.id.btn_new_record).setVisibility(View.GONE);
            loadRecords();
            return;
        }

        EditText searchInput = findViewById(R.id.input_search);
        findViewById(R.id.btn_search).setOnClickListener(v ->
                searchPatients(searchInput.getText().toString().trim()));
        findViewById(R.id.btn_new_record).setOnClickListener(v -> openForm());
        if (targetPatientId > 0L) {
            selectPatient(targetPatientId, targetPatientName);
        }
    }

    private void searchPatients(String query) {
        app.getRepository().patients(query, new AppRepository.RepoCallback<List<UserSummaryDto>>() {
            @Override
            public void onSuccess(List<UserSummaryDto> data) {
                renderPatients(data != null ? data : Collections.emptyList());
            }

            @Override
            public void onError(String message, int code) {
                handleApiError(message, code);
            }
        });
    }

    private void renderPatients(List<UserSummaryDto> patients) {
        searchResults.removeAllViews();
        if (patients.isEmpty()) {
            addEmpty(searchResults, "No se encontraron pacientes.");
            return;
        }
        for (UserSummaryDto patient : patients) {
            View row = getLayoutInflater().inflate(R.layout.item_user_summary, searchResults, false);
            styleAsCard(row);
            ((TextView) row.findViewById(R.id.user_name)).setText(value(patient.fullName));
            ((TextView) row.findViewById(R.id.user_detail)).setText(userDetail(patient));
            row.setOnClickListener(v -> selectPatient(patient.id, value(patient.fullName)));
            searchResults.addView(row);
        }
    }

    private void selectPatient(long id, String name) {
        targetPatientId = id;
        targetPatientName = name;
        selectionLabel.setText("Paciente seleccionado: " + name);
        selectionLabel.setVisibility(View.VISIBLE);
        searchResults.removeAllViews();
        findViewById(R.id.btn_new_record).setVisibility(
                role == Role.DOCTOR || role == Role.ENFERMERO ? View.VISIBLE : View.GONE);
        if (openFormDirectly) {
            openFormDirectly = false; // sólo abre automáticamente la primera vez
            openForm();
        } else {
            loadRecords();
        }
    }

    private void openForm() {
        if (targetPatientId <= 0L) {
            UiUtils.toast(this, "Selecciona un paciente primero");
            return;
        }
        reloadRecordsOnResume = true;
        Router.openMedicalRecordForm(this, targetPatientId, targetPatientName, allowAllTypes);
    }

    private void loadRecords() {
        if (targetPatientId <= 0L) {
            recordContainer.removeAllViews();
            addEmpty(recordContainer, "Selecciona un paciente para ver su historial.");
            return;
        }
        ((TextView) findViewById(R.id.records_title)).setText("Registros de " + targetPatientName);

        // 1) Lo ya guardado se muestra sin depender de la red.
        app.runAsync(() -> {
            List<MedicalRecordCache> cached =
                    app.getSyncRepository().readMedicalRecords(targetPatientId, null);
            app.runOnMain(() -> renderRecords(toDtos(cached)));
        });

        // 2) Si hay red, se reemplaza la copia del servidor.
        if (!NetworkUtils.isOnline(this)) {
            refreshSyncBanner();
            return;
        }
        app.getRepository().medicalRecords(targetPatientId, null,
                new AppRepository.RepoCallback<List<MedicalRecordDto>>() {
                    @Override
                    public void onSuccess(List<MedicalRecordDto> data) {
                        List<MedicalRecordDto> fresh = data != null ? data : Collections.emptyList();
                        app.runAsync(() -> {
                            app.getSyncRepository().replaceMedicalRecordCache(targetPatientId, fresh);
                            List<MedicalRecordCache> cached = app.getSyncRepository()
                                    .readMedicalRecords(targetPatientId, null);
                            app.runOnMain(() -> renderRecords(toDtos(cached)));
                        });
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                });
    }

    private List<MedicalRecordDto> toDtos(List<MedicalRecordCache> rows) {
        List<MedicalRecordDto> result = new java.util.ArrayList<>();
        if (rows == null) {
            return result;
        }
        for (MedicalRecordCache row : rows) {
            MedicalRecordDto dto = new MedicalRecordDto();
            dto.id = row.id;
            dto.patientId = row.patientId;
            dto.createdById = row.createdById;
            dto.createdByName = row.createdByName;
            dto.type = row.type;
            dto.title = row.title;
            dto.description = row.description;
            dto.bloodPressure = row.bloodPressure;
            dto.temperature = row.temperature;
            dto.heartRate = row.heartRate;
            dto.symptoms = row.symptoms;
            dto.notes = row.notes;
            dto.diagnosis = row.diagnosis;
            dto.prescription = row.prescription;
            dto.createdAt = row.createdAt;
            result.add(dto);
        }
        return result;
    }

    private void renderRecords(List<MedicalRecordDto> records) {
        recordContainer.removeAllViews();
        if (records.isEmpty()) {
            addEmpty(recordContainer, "Este paciente aún no tiene registros médicos.");
            return;
        }
        for (MedicalRecordDto record : records) {
            View row = getLayoutInflater().inflate(R.layout.item_medical_record, recordContainer, false);
            styleAsCard(row);
            ((TextView) row.findViewById(R.id.record_type)).setText(typeLabel(record.type));
            ((TextView) row.findViewById(R.id.record_title)).setText(value(record.title));
            ((TextView) row.findViewById(R.id.record_date)).setText(
                    record.createdAt > 0L ? Formats.shortDate(record.createdAt) : "—");
            ((TextView) row.findViewById(R.id.record_author)).setText(
                    "Registrado por: " + value(record.createdByName));
            ((TextView) row.findViewById(R.id.record_description)).setText(
                    isEmpty(record.description) ? "Sin descripción" : record.description);
            ((TextView) row.findViewById(R.id.record_vitals)).setText(vitalsLine(record));
            ((TextView) row.findViewById(R.id.record_extra)).setText(extraLine(record));

            View delete = row.findViewById(R.id.record_delete);
            if (role == Role.DOCTOR && record.id > 0L) {
                delete.setVisibility(View.VISIBLE);
                delete.setOnClickListener(v -> deleteRecord(record.id));
            } else {
                delete.setVisibility(View.GONE);
            }
            recordContainer.addView(row);
        }
    }

    private void deleteRecord(final long recordId) {
        // Tombstone local: desaparece al instante y se reenvía cuando haya red.
        app.runAsync(() -> {
            app.getDatabase().medicalRecordDao().deleteById(recordId);
            app.getSyncRepository().enqueueMedicalRecordDelete(userId, recordId);
            app.scheduleSync();
            app.runOnMain(() -> {
                UiUtils.toast(this, "Registro eliminado. Se sincronizará automáticamente.");
                loadRecords();
                refreshSyncBanner();
            });
        });
    }

    private String userDetail(UserSummaryDto userSummary) {
        StringBuilder detail = new StringBuilder();
        if (!isEmpty(userSummary.specialty)) {
            detail.append(userSummary.specialty);
        }
        if (!isEmpty(userSummary.institution)) {
            if (detail.length() > 0) {
                detail.append(" · ");
            }
            detail.append(userSummary.institution);
        }
        if (detail.length() == 0 && !isEmpty(userSummary.email)) {
            detail.append(userSummary.email);
        }
        if (detail.length() == 0 && !isEmpty(userSummary.code)) {
            detail.append("Código: ").append(userSummary.code);
        }
        return detail.length() > 0 ? detail.toString() : "Paciente";
    }

    private String vitalsLine(MedicalRecordDto record) {
        StringBuilder line = new StringBuilder("Constantes: ");
        boolean any = false;
        any = appendVital(line, "Presión", record.bloodPressure, any);
        any = appendVital(line, "Temperatura", record.temperature, any);
        any = appendVital(line, "Pulso", record.heartRate, any);
        return any ? line.toString() : "Sin constantes vitales registradas";
    }

    private boolean appendVital(StringBuilder line, String label, String value, boolean any) {
        if (isEmpty(value)) {
            return any;
        }
        if (any) {
            line.append(" · ");
        }
        line.append(label).append(": ").append(value);
        return true;
    }

    private String extraLine(MedicalRecordDto record) {
        StringBuilder line = new StringBuilder();
        appendField(line, "Síntomas", record.symptoms);
        appendField(line, "Notas", record.notes);
        appendField(line, "Diagnóstico", record.diagnosis);
        appendField(line, "Receta", record.prescription);
        return line.length() > 0 ? line.toString() : "Sin información adicional";
    }

    private void appendField(StringBuilder line, String label, String value) {
        if (!isEmpty(value)) {
            if (line.length() > 0) {
                line.append('\n');
            }
            line.append(label).append(": ").append(value);
        }
    }

    private String typeLabel(String type) {
        if (type == null) {
            return "Registro";
        }
        switch (type.toUpperCase(java.util.Locale.ROOT)) {
            case "DIAGNOSTICO":
                return "Diagnóstico";
            case "RECETA":
                return "Receta";
            case "VACUNA":
                return "Vacuna";
            case "ANTECEDENTE":
                return "Antecedente";
            default:
                return "Visita";
        }
    }

    private void addEmpty(LinearLayout container, String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(getColor(R.color.on_surface_variant));
        empty.setTextSize(13f);
        empty.setPadding(0, UiUtils.dp(this, 12), 0, UiUtils.dp(this, 12));
        container.addView(empty);
    }

    private String value(String text) {
        return text == null ? "" : text;
    }

    private boolean isEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }
}
