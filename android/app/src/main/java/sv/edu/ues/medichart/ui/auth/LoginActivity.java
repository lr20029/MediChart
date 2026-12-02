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
import sv.edu.ues.medichart.data.local.entity.UserCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AuthResponse;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.sync.SyncRepository;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;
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
        boolean forceOnline = getIntent().getBooleanExtra(
                Router.EXTRA_FORCE_ONLINE, false);
        if (!forceOnline && app.getSession().isLoggedIn()) {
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
        if (!NetworkUtils.isOnline(this) || !app.getSession().hasToken()) {
            resumeOffline();
            return;
        }
        app.getRepository().me(new AppRepository.RepoCallback<UserDto>() {
            @Override
            public void onSuccess(UserDto current) {
                if (current == null || current.id <= 0L) {
                    resumeOffline();
                    return;
                }
                app.getSession().save(current.id);
                app.getSession().saveUserRole(current.role);
                app.runAsync(() -> app.getSyncRepository().saveCurrentUser(current));
                startActivity(Router.dashboardIntent(LoginActivity.this, current.role));
                finish();
            }

            @Override
            public void onError(String message, int code) {
                if (!NetworkUtils.isOnline(LoginActivity.this)) {
                    resumeOffline();
                } else {
                    app.getSession().clear();
                }
            }
        });
    }

    /** Reanuda una sesión guardada sin depender del token ni de la red. */
    private void resumeOffline() {
        // Room no permite consultas en el hilo principal. La navegación vuelve al hilo UI.
        app.runAsync(() -> {
            UserCache cached = app.getSyncRepository().readUser(app.getSession().getUserId());
            UserDto current = SyncRepository.toDto(cached);
            app.runOnMain(() -> {
                if (current == null || current.id <= 0L) {
                    app.getSession().clear();
                    return;
                }
                app.getSession().save(current.id);
                app.getSession().saveUserRole(current.role);
                startActivity(Router.dashboardIntent(this, current.role));
                finish();
            });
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
        if (!NetworkUtils.isOnline(this)) {
            attemptOfflineLogin(email, password);
            return;
        }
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
                app.getSession().saveUserRole(response.user.role);
                // Tras un nuevo login se liberan las operaciones marcadas como NEEDS_AUTH.
                app.runAsync(() -> {
                    app.getSyncRepository().saveCurrentUser(response.user);
                    app.getSyncRepository().savePasswordHash(response.user.email, password);
                    app.getSyncRepository().reenqueueAfterLogin(response.user.id);
                    app.scheduleSync();
                });
                startActivity(Router.dashboardIntent(LoginActivity.this, response.user.role));
                finish();
            }

            @Override
            public void onError(String message, int code) {
                if (code == 0 || !NetworkUtils.isOnline(LoginActivity.this)) {
                    attemptOfflineLogin(email, password);
                    return;
                }
                setLoading(false);
                passwordLayout.setError(code == 401
                        ? "Correo o contraseña incorrectos"
                        : (message == null || message.trim().isEmpty()
                            ? "No se pudo iniciar sesión" : message));
            }
        });
    }

    /** Si el servidor no responde, valida contra la huella guardada en el dispositivo. */
    private void attemptOfflineLogin(String email, String password) {
        setLoading(true);
        app.runAsync(() -> {
            UserCache cached = app.getSyncRepository().findUserForLogin(email, password);
            app.runOnMain(() -> {
                setLoading(false);
                if (cached == null) {
                    passwordLayout.setError("Correo o contraseña incorrectos. Sin conexión "
                            + "sólo puedes entrar con una cuenta guardada en este dispositivo.");
                    return;
                }
                app.runAsync(() -> app.getSyncRepository()
                        .savePasswordHash(cached.email, password));
                // Conserva JWT/refresh ya emitidos para poder sincronizar al volver la red.
                app.getSession().save(cached.id);
                app.getSession().saveUserRole(cached.role);
                UiUtils.toast(this, "Sesión iniciada con datos guardados");
                startActivity(Router.dashboardIntent(this, cached.role));
                finish();
            });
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
