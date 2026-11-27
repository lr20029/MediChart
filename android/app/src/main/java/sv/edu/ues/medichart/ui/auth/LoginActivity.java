package sv.edu.ues.medichart.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

import sv.edu.ues.medichart.MediChartApp;
import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AuthResponse;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Validators;

public class LoginActivity extends AppCompatActivity {

    private MediChartApp app;
    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private MaterialButton loginButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        app = MediChartApp.get(this);
        setContentView(R.layout.activity_login);
        bindViews();
        if (app.getSession().isLoggedIn()) {
            resumeSession();
        }
    }

    private void bindViews() {
        emailLayout = findViewById(R.id.layout_email);
        passwordLayout = findViewById(R.id.layout_password);
        emailInput = findViewById(R.id.input_email);
        passwordInput = findViewById(R.id.input_password);
        loginButton = findViewById(R.id.btn_login);

        loginButton.setOnClickListener(v -> attemptLogin());
        findViewById(R.id.link_register).setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
        passwordInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin();
                return true;
            }
            return false;
        });
    }

    private void resumeSession() {
        app.getRepository().me(new AppRepository.RepoCallback<UserDto>() {
            @Override
            public void onSuccess(UserDto current) {
                if (current == null || current.id <= 0L) {
                    app.getSession().clear();
                    return;
                }
                app.getSession().save(current.id);
                startActivity(Router.dashboardIntent(LoginActivity.this, current.role));
                finish();
            }

            @Override
            public void onError(String message, int code) {
                app.getSession().clear();
            }
        });
    }

    private void attemptLogin() {
        emailLayout.setError(null);
        passwordLayout.setError(null);

        String email = text(emailInput).toLowerCase(Locale.ROOT);
        String password = text(passwordInput);

        if (email.isEmpty()) {
            emailLayout.setError("Ingresa tu correo electrónico");
            return;
        }
        if (!Validators.isValidEmail(email)) {
            emailLayout.setError("Escribe un correo válido");
            return;
        }
        if (password.isEmpty()) {
            passwordLayout.setError("Ingresa tu contraseña");
            return;
        }

        hideKeyboard();
        setLoading(true);
        app.getRepository().login(email, password, new AppRepository.RepoCallback<AuthResponse>() {
            @Override
            public void onSuccess(AuthResponse response) {
                setLoading(false);
                if (response == null || response.token == null || response.user == null) {
                    passwordLayout.setError("Correo o contraseña incorrectos");
                    return;
                }
                app.getSession().saveTokens(response.token, response.refreshToken);
                app.getSession().save(response.user.id);
                // Tras un nuevo login se liberan las operaciones marcadas como NEEDS_AUTH.
                app.runAsync(() -> {
                    app.getSyncRepository().reenqueueAfterLogin(response.user.id);
                    app.scheduleSync();
                });
                startActivity(Router.dashboardIntent(LoginActivity.this, response.user.role));
                finish();
            }

            @Override
            public void onError(String message, int code) {
                setLoading(false);
                passwordLayout.setError("Correo o contraseña incorrectos");
            }
        });
    }

    private void setLoading(boolean loading) {
        loginButton.setEnabled(!loading);
        loginButton.setText(loading ? "Ingresando…" : "Iniciar sesión");
    }

    private void hideKeyboard() {
        InputMethodManager manager = getSystemService(InputMethodManager.class);
        if (manager != null && getCurrentFocus() != null) {
            manager.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }

    private String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
