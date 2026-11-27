package sv.edu.ues.medichart.ui.profile;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.util.Locale;

import com.google.android.material.button.MaterialButton;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.ProfileUpdateRequest;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;
import sv.edu.ues.medichart.util.Validators;

public class ProfileActivity extends BaseAuthenticatedActivity {

    private LinearLayout infoContainer;
    private EditText nameInput;
    private EditText emailInput;
    private EditText phoneInput;
    private EditText birthInput;
    private EditText addressInput;
    private EditText servicesInput;
    private MaterialButton saveButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_profile);
        infoContainer = findViewById(R.id.info_container);
        saveButton = findViewById(R.id.btn_save);
        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        setupBottomNav(R.id.nav_profile);

        ((TextView) findViewById(R.id.profile_name)).setText(current.fullName);
        ((TextView) findViewById(R.id.profile_role)).setText(Role.from(current.role).label);
        ((TextView) findViewById(R.id.profile_id)).setText("Número de ID: "
                + (current.code == null ? "—" : current.code));
        ((TextView) findViewById(R.id.profile_avatar_letter))
                .setText(UiUtils.initials(current.fullName));

        saveButton.setOnClickListener(v -> saveChanges());
        findViewById(R.id.btn_logout).setOnClickListener(v -> logout());
        findViewById(R.id.btn_logout_top).setOnClickListener(v -> logout());

        buildInfoCards(current);
    }

    private void buildInfoCards(UserDto current) {
        infoContainer.removeAllViews();
        nameInput = addInfoCard("Nombre", current.fullName, InputType.TYPE_CLASS_TEXT);
        emailInput = addInfoCard("Correo electrónico", current.email,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        phoneInput = addInfoCard("Teléfono", current.phone, InputType.TYPE_CLASS_PHONE);
        birthInput = addInfoCard("Fecha de nacimiento", current.birthDate, InputType.TYPE_CLASS_DATETIME);
        addressInput = addInfoCard("Dirección", current.address, InputType.TYPE_CLASS_TEXT);
        servicesInput = addInfoCard("Servicios", current.services, InputType.TYPE_CLASS_TEXT);

        Role role = Role.from(current.role);
        if (role == Role.DOCTOR || role == Role.ENFERMERO) {
            String idLabel = role == Role.DOCTOR
                    ? "Identificación profesional (JVPM)"
                    : "Identificación profesional (JVPE)";
            EditText codeInput = addInfoCard(idLabel, current.code, InputType.TYPE_CLASS_TEXT);
            codeInput.setEnabled(false);
        }
        if (role == Role.DOCTOR) {
            EditText specialtyView = addInfoCard("Especialidad", current.specialty,
                    InputType.TYPE_CLASS_TEXT);
            specialtyView.setEnabled(false);
        }
    }

    private EditText addInfoCard(String label, String value, int inputType) {
        View card = getLayoutInflater().inflate(R.layout.item_info_card, infoContainer, false);
        ((TextView) card.findViewById(R.id.info_label)).setText(label);
        EditText valueInput = card.findViewById(R.id.info_value);
        valueInput.setInputType(inputType);
        valueInput.setHint("Sin datos");
        valueInput.setText(value == null ? "" : value);
        infoContainer.addView(card);
        return valueInput;
    }

    private void saveChanges() {
        String name = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        String phone = phoneInput.getText().toString().trim();
        String birth = birthInput.getText().toString().trim();
        String address = addressInput.getText().toString().trim();
        String services = servicesInput.getText().toString().trim();

        if (name.length() < 3) {
            UiUtils.toast(this, "Escribe tu nombre completo");
            return;
        }
        if (!Validators.isValidEmail(email)) {
            UiUtils.toast(this, "Escribe un correo válido");
            return;
        }
        if (!Validators.isValidPhone(phone)) {
            UiUtils.toast(this, "Escribe un teléfono válido (7 a 15 dígitos)");
            return;
        }
        if (!Validators.isValidBirthDate(birth)) {
            UiUtils.toast(this, "Escribe una fecha de nacimiento válida");
            return;
        }

        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.fullName = name;
        request.email = email;
        request.phone = phone;
        request.birthDate = birth;
        request.address = address;
        request.services = services;

        saveButton.setEnabled(false);
        app.getRepository().updateProfile(request, new AppRepository.RepoCallback<UserDto>() {
            @Override
            public void onSuccess(UserDto updated) {
                saveButton.setEnabled(true);
                user.fullName = updated != null ? updated.fullName : name;
                user.email = updated != null ? updated.email : email;
                user.phone = updated != null ? updated.phone : phone;
                user.birthDate = updated != null ? updated.birthDate : birth;
                user.address = updated != null ? updated.address : address;
                user.services = updated != null ? updated.services : services;
                UiUtils.toast(ProfileActivity.this, "Datos actualizados");
                ((TextView) findViewById(R.id.profile_name)).setText(user.fullName);
                ((TextView) findViewById(R.id.profile_avatar_letter))
                        .setText(UiUtils.initials(user.fullName));
            }

            @Override
            public void onError(String message, int code) {
                saveButton.setEnabled(true);
                if (code == 409) {
                    UiUtils.toast(ProfileActivity.this, "Ese correo ya está registrado");
                } else {
                    handleApiError(message, code);
                }
            }
        });
    }

    private void logout() {
        app.getRepository().logout(new AppRepository.RepoCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                finishLogout();
            }

            @Override
            public void onError(String message, int code) {
                finishLogout();
            }
        });
    }

    private void finishLogout() {
        session.clear();
        Router.openLogin(this);
        finish();
    }
}
