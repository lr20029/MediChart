package sv.edu.ues.medichart.ui.history;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.AppointmentCache;
import sv.edu.ues.medichart.data.local.entity.MedicalRecordCache;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordCreateRequest;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;
import sv.edu.ues.medichart.util.Validators;

/** Formulario de registro clínico. El personal de enfermería sólo registra visitas. */
public class MedicalRecordFormActivity extends BaseAuthenticatedActivity {

    private static final String[] TYPES = {
            "VISITA", "DIAGNOSTICO", "RECETA", "VACUNA", "ANTECEDENTE"
    };
    private static final String[] LABELS = {
            "Visita", "Diagnóstico", "Receta", "Vacuna", "Antecedente"
    };

    private long patientId;
    private long appointmentId;
    private boolean allowAllTypes;
    private Spinner appointmentSpinner;
    private final List<Long> appointmentIds = new ArrayList<>();
    private Spinner typeSpinner;
    private EditText titleInput;
    private EditText descriptionInput;
    private EditText pressureInput;
    private EditText temperatureInput;
    private EditText heartRateInput;
    private EditText symptomsInput;
    private EditText notesInput;
    private EditText diagnosisInput;
    private EditText prescriptionInput;
    private MaterialButton saveButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_medical_record_form);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Nuevo registro médico");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        patientId = getIntent().getLongExtra(Router.EXTRA_PATIENT_ID, 0L);
        String patientName = getIntent().getStringExtra(Router.EXTRA_PATIENT_NAME);
        allowAllTypes = getIntent().getBooleanExtra(Router.EXTRA_ALLOW_ALL_TYPES, true);
        String recordType = getIntent().getStringExtra(Router.EXTRA_RECORD_TYPE);

        appointmentId = getIntent().getLongExtra(Router.EXTRA_APPOINTMENT_ID, 0L);
        ((TextView) findViewById(R.id.form_patient)).setText("Paciente: "
                + (patientName == null || patientName.trim().isEmpty() ? "—" : patientName));

        appointmentSpinner = findViewById(R.id.spinner_appointment);
        loadAppointments();

        typeSpinner = findViewById(R.id.spinner_type);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, LABELS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        typeSpinner.setAdapter(adapter);
        if (!allowAllTypes) {
            typeSpinner.setSelection(0);
            typeSpinner.setEnabled(false);
            findViewById(R.id.layout_diagnosis).setVisibility(View.GONE);
            findViewById(R.id.layout_prescription).setVisibility(View.GONE);
        } else if (recordType != null && !recordType.trim().isEmpty()) {
            for (int i = 0; i < TYPES.length; i++) {
                if (TYPES[i].equalsIgnoreCase(recordType)) {
                    typeSpinner.setSelection(i);
                    break;
                }
            }
            typeSpinner.setEnabled(false);
        }

        titleInput = findViewById(R.id.input_title);
        descriptionInput = findViewById(R.id.input_description);
        pressureInput = findViewById(R.id.input_blood_pressure);
        temperatureInput = findViewById(R.id.input_temperature);
        heartRateInput = findViewById(R.id.input_heart_rate);
        symptomsInput = findViewById(R.id.input_symptoms);
        notesInput = findViewById(R.id.input_notes);
        diagnosisInput = findViewById(R.id.input_diagnosis);
        prescriptionInput = findViewById(R.id.input_prescription);
        saveButton = findViewById(R.id.btn_save);
        saveButton.setOnClickListener(v -> save());
    }

    /** Las citas guardadas permiten asociar el triaje o la consulta a una cita real. */
    private void loadAppointments() {
        app.runAsync(() -> {
            List<AppointmentCache> rows = app.getSyncRepository()
                    .readAppointments(patientId > 0L ? patientId : null, null, 0L, Long.MAX_VALUE);
            List<String> labels = new ArrayList<>();
            List<Long> ids = new ArrayList<>();
            labels.add("Sin cita asociada");
            ids.add(0L);
            for (AppointmentCache row : rows) {
                if (row.id <= 0L || row.scheduledAt <= 0L) {
                    continue;
                }
                ids.add(row.id);
                labels.add("Cita del " + Formats.shortDate(row.scheduledAt) + " "
                        + Formats.time(row.scheduledAt)
                        + (isEmpty(row.reason) ? "" : " · " + row.reason));
            }
            final List<String> options = labels;
            app.runOnMain(() -> {
                if (isFinishing()) {
                    return;
                }
                appointmentIds.clear();
                appointmentIds.addAll(ids);
                ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                        android.R.layout.simple_spinner_item, options);
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                appointmentSpinner.setAdapter(adapter);
                int preselect = appointmentIds.indexOf(appointmentId);
                appointmentSpinner.setSelection(preselect >= 0 ? preselect : 0);
            });
        });
    }

    private void save() {
        if (patientId <= 0L) {
            UiUtils.toast(this, "Falta seleccionar el paciente");
            return;
        }
        String title = text(titleInput);
        if (title.isEmpty()) {
            UiUtils.toast(this, "Escribe un título para el registro");
            return;
        }
        if (!Validators.isValidBloodPressure(text(pressureInput))) {
            UiUtils.toast(this, "La presión arterial debe tener el formato 120/80");
            return;
        }
        if (!Validators.isValidTemperature(text(temperatureInput))) {
            UiUtils.toast(this, "La temperatura debe ser un número entre 30 y 45");
            return;
        }
        if (!Validators.isValidHeartRate(text(heartRateInput))) {
            UiUtils.toast(this, "La frecuencia cardíaca debe estar entre 30 y 220");
            return;
        }
        String type = TYPES[typeSpinner.getSelectedItemPosition()];
        if ("VISITA".equals(type)
                && text(descriptionInput).isEmpty() && text(symptomsInput).isEmpty()) {
            UiUtils.toast(this, "Escribe una descripción o los síntomas de la visita");
            return;
        }
        if ("DIAGNOSTICO".equals(type) && text(diagnosisInput).isEmpty()) {
            UiUtils.toast(this, "Escribe el diagnóstico");
            return;
        }
        if ("RECETA".equals(type) && text(prescriptionInput).isEmpty()) {
            UiUtils.toast(this, "Escribe la receta");
            return;
        }

        int position = appointmentSpinner.getSelectedItemPosition();
        long selectedAppointment = position >= 0 && position < appointmentIds.size()
                ? appointmentIds.get(position) : appointmentId;

        MedicalRecordCreateRequest request = new MedicalRecordCreateRequest();
        request.patientId = patientId;
        request.appointmentId = selectedAppointment > 0L ? selectedAppointment : null;
        request.type = type;
        request.title = title;
        request.description = text(descriptionInput);
        request.bloodPressure = text(pressureInput);
        request.temperature = text(temperatureInput);
        request.heartRate = text(heartRateInput);
        request.symptoms = text(symptomsInput);
        request.notes = text(notesInput);
        request.diagnosis = allowAllTypes ? text(diagnosisInput) : "";
        request.prescription = allowAllTypes ? text(prescriptionInput) : "";

        saveButton.setEnabled(false);
        app.runAsync(() -> {
            MedicalRecordCache pending = new MedicalRecordCache();
            pending.id = app.getSyncRepository().nextLocalMedicalRecordId();
            pending.patientId = patientId;
            pending.appointmentId = selectedAppointment;
            pending.createdByName = "Tú";
            pending.type = type;
            pending.title = title;
            pending.description = request.description;
            pending.bloodPressure = request.bloodPressure;
            pending.temperature = request.temperature;
            pending.heartRate = request.heartRate;
            pending.symptoms = request.symptoms;
            pending.notes = request.notes;
            pending.diagnosis = request.diagnosis;
            pending.prescription = request.prescription;
            pending.createdAt = System.currentTimeMillis();
            pending.cachedAt = System.currentTimeMillis();

            app.getDatabase().medicalRecordDao().insert(pending);
            app.getSyncRepository().enqueueMedicalRecord(userId, request, pending.id);
            app.scheduleSync();

            app.runOnMain(() -> {
                UiUtils.toast(MedicalRecordFormActivity.this,
                        "Registro guardado. Se sincronizará automáticamente.");
                finish();
            });
        });
    }

    private String text(EditText input) {
        return input.getText().toString().trim();
    }

    private boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }
}
