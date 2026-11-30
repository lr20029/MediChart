package sv.edu.ues.medichart.ui.auth;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

import sv.edu.ues.medichart.MediChartApp;
import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AuthResponse;
import sv.edu.ues.medichart.data.remote.dto.RegisterRequest;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;
import sv.edu.ues.medichart.util.Validators;

public class RegisterActivity extends AppCompatActivity {

    private static final int REQ_ADDITIONAL_DATA = 1001;

    private MediChartApp app;
    private TextInputLayout nameLayout;
    private TextInputLayout emailLayout;
    private TextInputLayout phoneLayout;
    private TextInputLayout passwordLayout;
    private TextInputLayout confirmLayout;
    private TextInputEditText nameInput;
    private TextInputEditText emailInput;
    private TextInputEditText phoneInput;
    private TextInputEditText passwordInput;
    private TextInputEditText confirmInput;
    private ChipGroup roleGroup;
    private MaterialButton registerButton;
    private RegisterRequest pendingRequest;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        app = MediChartApp.get(this);
        setContentView(R.layout.activity_register);
        bindViews();
    }

    private void bindViews() {
        nameInput = findViewById(R.id.input_name);
        emailInput = findViewById(R.id.input_email);
        phoneInput = findViewById(R.id.input_phone);
        passwordInput = findViewById(R.id.input_password);
        confirmInput = findViewById(R.id.input_password_confirm);
        roleGroup = findViewById(R.id.group_role);
        registerButton = findViewById(R.id.btn_register);

        nameLayout = findViewById(R.id.layout_name);
        emailLayout = findViewById(R.id.layout_email);
        phoneLayout = findViewById(R.id.layout_phone);
        passwordLayout = findViewById(R.id.layout_password);
        confirmLayout = findViewById(R.id.layout_password_confirm);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        registerButton.setOnClickListener(v -> attemptRegister());
        roleGroup.setOnCheckedChangeListener((group, checkedId) -> updateButtonLabel());
        updateButtonLabel();
    }

    private void attemptRegister() {
        clearErrors();

        String name = text(nameInput);
        String email = text(emailInput).toLowerCase(Locale.ROOT);
        String phone = text(phoneInput);
        String password = text(passwordInput);
        String confirm = text(confirmInput);

        if (name.length() < 3) {
            setNameError("Escribe tu nombre completo");
            return;
        }
        if (!Validators.isValidEmail(email)) {
            setError(emailLayout, "Escribe un correo válido");
            return;
        }
        if (!Validators.isValidPhone(phone)) {
            setError(phoneLayout, "Escribe un teléfono válido (7 a 15 dígitos)");
            return;
        }
        if (password.length() < 6) {
            setError(passwordLayout, "Usa al menos 6 caracteres");
            return;
        }
        if (!password.equals(confirm)) {
            setError(confirmLayout, "Las contraseñas no coinciden");
            return;
        }

        Role role = selectedRole();
        RegisterRequest request = new RegisterRequest();
        request.fullName = name;
        request.email = email;
        request.password = password;
        request.phone = phone;
        request.role = role.name();
        request.sex = null;
        request.birthDate = null;
        request.code = generatedCode();
        request.specialty = null;
        request.institution = null;

        if (role == Role.DOCTOR || role == Role.ENFERMERO) {
            pendingRequest = request;
            Intent intent = new Intent(this, DatosAdicionalesActivity.class);
            intent.putExtra(DatosAdicionalesActivity.EXTRA_ROLE, role.name());
            startActivityForResult(intent, REQ_ADDITIONAL_DATA);
            return;
        }

        doRegister(request);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_ADDITIONAL_DATA) {
            return;
        }
        if (resultCode != RESULT_OK || data == null || pendingRequest == null) {
            resetButton();
            return;
        }
        pendingRequest.code = data.getStringExtra(DatosAdicionalesActivity.EXTRA_PROFESSIONAL_ID);
        pendingRequest.address = data.getStringExtra(DatosAdicionalesActivity.EXTRA_ADDRESS);
        pendingRequest.specialty = data.getStringExtra(DatosAdicionalesActivity.EXTRA_SPECIALTY);
        doRegister(pendingRequest);
    }

    private void doRegister(RegisterRequest request) {
        registerButton.setEnabled(false);
        registerButton.setText("Creando cuenta…");

        app.getRepository().register(request, new AppRepository.RepoCallback<AuthResponse>() {
            @Override
            public void onSuccess(AuthResponse response) {
                resetButton();
                if (response == null || response.token == null || response.user == null) {
                    UiUtils.toast(RegisterActivity.this, "No se pudo crear la cuenta");
                    return;
                }
                app.getSession().saveTokens(response.token, response.refreshToken);
                app.getSession().save(response.user.id);
                app.getSession().saveUserRole(response.user.role);
                app.runAsync(() -> {
                    app.getSyncRepository().saveCurrentUser(response.user);
                    app.getSyncRepository().savePasswordHash(response.user.email, request.password);
                    app.scheduleSync();
                });
                UiUtils.toast(RegisterActivity.this, "Cuenta creada correctamente");
                startActivity(Router.dashboardIntent(RegisterActivity.this, response.user.role));
                finish();
            }

            @Override
            public void onError(String message, int code) {
                resetButton();
                if (code == 409) {
                    if (message != null && message.contains("identificación")) {
                        UiUtils.toast(RegisterActivity.this, message);
                    } else {
                        setError(emailLayout, "Ese correo ya está registrado");
                    }
                } else {
                    UiUtils.toast(RegisterActivity.this,
                            message != null ? message : "No se pudo crear la cuenta");
                }
            }
        });
    }

    private String generatedCode() {
        return String.format(Locale.US, "%07d", System.currentTimeMillis() % 10000000L);
    }

    private void resetButton() {
        registerButton.setEnabled(true);
        updateButtonLabel();
    }

    private void updateButtonLabel() {
        Role role = selectedRole();
        registerButton.setText(role == Role.DOCTOR || role == Role.ENFERMERO
                ? "Siguiente" : "Crear cuenta");
    }

    private Role selectedRole() {
        int checked = roleGroup.getCheckedChipId();
        if (checked == R.id.chip_role_patient) {
            return Role.PACIENTE;
        }
        if (checked == R.id.chip_role_nurse) {
            return Role.ENFERMERO;
        }
        if (checked == R.id.chip_role_lab) {
            return Role.LABORATORIO;
        }
        return Role.DOCTOR;
    }

    private void clearErrors() {
        setError(nameLayout, null);
        setError(emailLayout, null);
        setError(phoneLayout, null);
        setError(passwordLayout, null);
        setError(confirmLayout, null);
    }

    private void setNameError(String message) {
        setError(nameLayout, message);
    }

    private void setError(TextInputLayout layout, String message) {
        if (layout != null) {
            layout.setError(message);
        }
    }

    private String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
