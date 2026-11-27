package sv.edu.ues.medichart.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Validators;

/** Segundo paso del registro: datos profesionales de doctores y enfermeros. */
public class DatosAdicionalesActivity extends AppCompatActivity {

    public static final String EXTRA_ROLE = "extra_role";
    public static final String EXTRA_PROFESSIONAL_ID = "extra_professional_id";
    public static final String EXTRA_ADDRESS = "extra_address";
    public static final String EXTRA_SPECIALTY = "extra_specialty";

    private TextInputLayout professionalLayout;
    private TextInputEditText professionalInput;
    private TextInputEditText addressInput;
    private TextInputLayout specialtyLayout;
    private TextInputEditText specialtyInput;
    private TextView subtitle;
    private TextView professionalHint;
    private Role role;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_datos_adicionales);

        professionalLayout = findViewById(R.id.layout_professional_id);
        professionalInput = findViewById(R.id.input_professional_id);
        addressInput = findViewById(R.id.input_address);
        specialtyLayout = findViewById(R.id.layout_specialty);
        specialtyInput = findViewById(R.id.input_specialty);
        subtitle = findViewById(R.id.data_subtitle);
        professionalHint = findViewById(R.id.professional_hint);

        role = Role.from(getIntent().getStringExtra(EXTRA_ROLE));
        applyRole();

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_create_account).setOnClickListener(v -> submit());
    }

    private void applyRole() {
        boolean doctor = role == Role.DOCTOR;
        subtitle.setText(doctor
                ? "Ingrese los datos adicionales para crear cuenta de doctor/a"
                : "Ingrese los datos adicionales para crear cuenta de enfermero/a");
        professionalLayout.setHint(doctor
                ? "Número de identificación profesional (JVPM o equivalente)"
                : "Número de identificación profesional (JVPE o equivalente)");
        professionalLayout.setHelperText(doctor ? "Ej. JVPM 0000" : "Ej. JVPE 0000");
        professionalHint.setText(doctor
                ? "La identificación JVPM, la dirección y la especialidad aparecerán en tu perfil."
                : "La identificación JVPE y la dirección aparecerán en tu perfil.");
        specialtyLayout.setVisibility(doctor ? View.VISIBLE : View.GONE);
    }

    private void submit() {
        professionalLayout.setError(null);

        String professionalId = text(professionalInput);
        if (!Validators.isValidProfessionalId(professionalId)) {
            professionalLayout.setError("Escribe una identificación profesional válida");
            return;
        }

        Intent result = new Intent();
        result.putExtra(EXTRA_PROFESSIONAL_ID, professionalId);
        result.putExtra(EXTRA_ADDRESS, text(addressInput));
        result.putExtra(EXTRA_SPECIALTY, role == Role.DOCTOR ? text(specialtyInput) : null);
        setResult(RESULT_OK, result);
        finish();
    }

    private String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
