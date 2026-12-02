package sv.edu.ues.medichart.ui.doctor;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;

public class PatientDetailActivity extends BaseAuthenticatedActivity {

    private long patientId;
    private long appointmentId;
    private String patientName = "";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_patient_detail);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Paciente");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        patientId = getIntent().getLongExtra(Router.EXTRA_PATIENT_ID, 0L);
        appointmentId = getIntent().getLongExtra(Router.EXTRA_APPOINTMENT_ID, 0L);
        patientName = value(getIntent().getStringExtra(Router.EXTRA_PATIENT_NAME));
        ((TextView) findViewById(R.id.patient_name)).setText(
                patientName.isEmpty() ? "Paciente" : patientName);

        findViewById(R.id.action_history).setOnClickListener(v ->
                Router.openPatientHistory(this, patientId, patientName));
        findViewById(R.id.action_record).setOnClickListener(v ->
                Router.openMedicalRecordForm(this, patientId, patientName, true, appointmentId));
        findViewById(R.id.action_diagnosis).setOnClickListener(v ->
                Router.openMedicalRecordForm(this, patientId, patientName,
                        "DIAGNOSTICO", appointmentId));
        findViewById(R.id.action_prescription).setOnClickListener(v ->
                Router.openMedicalRecordForm(this, patientId, patientName,
                        "RECETA", appointmentId));
        findViewById(R.id.action_lab).setOnClickListener(v ->
                Router.openCreateLabOrder(this));
    }

    private String value(String text) {
        return text == null ? "" : text;
    }
}
