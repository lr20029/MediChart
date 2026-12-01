package sv.edu.ues.medichart.ui.common;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.function.Consumer;

import sv.edu.ues.medichart.MediChartApp;
import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.UserCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.sync.SyncRepository;
import sv.edu.ues.medichart.ui.profile.ProfileActivity;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.SessionManager;
import sv.edu.ues.medichart.util.UiUtils;

/**
 * Base de todas las pantallas que requieren sesión: carga el usuario,
 * configura la cabecera y la navegación inferior según el rol.
 */
public abstract class BaseAuthenticatedActivity extends AppCompatActivity {

    protected MediChartApp app;
    protected SessionManager session;
    protected long userId;
    protected UserDto user;

    private int currentNavId = Router.NAV_NONE;
    private boolean redirecting;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        app = MediChartApp.get(this);
        session = app.getSession();
        userId = session.getUserId();
        if (userId <= 0L) {
            redirecting = true;
            Router.openLogin(this);
            finish();
        }
    }

    protected boolean hasSession() {
        return !redirecting && userId > 0L;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasSession()) {
            app.scheduleSync();
            refreshSyncBanner();
            refreshBellBadge();
        }
    }

    /** Muestra aviso de sin conexión, sesión vencida, conflictos o último refresco. */
    protected void refreshSyncBanner() {
        TextView banner = findViewById(R.id.sync_banner);
        if (banner == null) {
            return;
        }
        app.runAsync(() -> {
            int needsAuth = app.getSyncRepository().countNeedsAuth(userId);
            int attention = app.getSyncRepository().countAttention(userId);
            long lastSyncAt = app.getSyncRepository().getLastSyncAt();
            boolean online = NetworkUtils.isOnline(this);
            String message = null;
            boolean warning = true;
            if (needsAuth > 0) {
                message = "Inicia sesión para sincronizar " + needsAuth
                        + " cambio(s). Toca para ver el detalle.";
            } else if (attention > 0 && online) {
                message = attention + " cambio(s) requieren revisión. Toca para resolverlos.";
            } else if (!online && attention > 0) {
                message = "Sin conexión · " + attention + " cambio(s) guardado(s). "
                        + "Toca para ver el detalle.";
            } else if (!online) {
                message = "Sin conexión · trabajando con datos guardados.";
            } else if (attention > 0) {
                message = attention + " cambio(s) pendiente(s) de sincronizar.";
            } else if (lastSyncAt > 0L) {
                message = "Última sincronización: " + sv.edu.ues.medichart.util.Formats.shortDate(lastSyncAt)
                        + " " + sv.edu.ues.medichart.util.Formats.time(lastSyncAt);
                warning = false;
            }
            String text = message;
            boolean isWarning = warning;
            boolean clickable = needsAuth > 0 || attention > 0;
            app.runOnMain(() -> {
                if (isFinishing() || text == null) {
                    banner.setVisibility(View.GONE);
                    return;
                }
                banner.setText(text);
                banner.setBackgroundResource(isWarning ? R.drawable.bg_badge_warning
                        : R.drawable.bg_badge_info);
                banner.setOnClickListener(clickable ? v -> Router.openSyncStatus(this) : null);
                banner.setClickable(clickable);
                banner.setVisibility(View.VISIBLE);
            });
        });
    }

    protected void loadUser(Consumer<UserDto> callback) {
        if (!hasSession()) {
            return;
        }
        if (!session.hasToken() || !NetworkUtils.isOnline(this)) {
            loadCachedUser(callback);
            return;
        }
        app.getRepository().me(new AppRepository.RepoCallback<UserDto>() {
            @Override
            public void onSuccess(UserDto loaded) {
                if (loaded == null || loaded.id <= 0L) {
                    loadCachedUser(callback);
                    return;
                }
                user = loaded;
                session.saveUserRole(loaded.role);
                app.runAsync(() -> app.getSyncRepository().saveCurrentUser(loaded));
                callback.accept(loaded);
            }

            @Override
            public void onError(String message, int code) {
                if (code == 401 && !NetworkUtils.isOnline(BaseAuthenticatedActivity.this)) {
                    loadCachedUser(callback);
                } else {
                    handleApiError(message, code);
                }
            }
        });
    }

    /** Sin red (o sin token) la pantalla se construye con el usuario guardado en Room. */
    private void loadCachedUser(Consumer<UserDto> callback) {
        app.runAsync(() -> {
            UserCache row = app.getSyncRepository().readUser(userId);
            UserDto cached = SyncRepository.toDto(row);
            if (cached == null || cached.id <= 0L) {
                String role = session.getUserRole();
                if (role != null && !role.trim().isEmpty()) {
                    cached = new UserDto();
                    cached.id = userId;
                    cached.role = role;
                }
            }
            final UserDto result = cached;
            app.runOnMain(() -> {
                if (isFinishing() || result == null) {
                    redirectToLogin();
                    return;
                }
                user = result;
                callback.accept(result);
            });
        });
    }

    /** 401 cierra la sesión; cualquier otro error se muestra al usuario. */
    protected void handleApiError(String message, int code) {
        if (code == 401) {
            if (!NetworkUtils.isOnline(this) || !session.hasToken()) {
                loadCachedUser(loaded -> { });
            } else {
                redirectToLogin();
            }
            return;
        }
        UiUtils.toast(this, message);
    }

    private void redirectToLogin() {
        if (redirecting || isFinishing()) {
            return;
        }
        redirecting = true;
        session.clear();
        Router.openLogin(this);
        finish();
    }

    protected void setupHeader(String title, String subtitle, boolean showAvatar) {
        TextView titleView = findViewById(R.id.header_title);
        if (titleView != null) {
            titleView.setText(title);
        }
        TextView subtitleView = findViewById(R.id.header_subtitle);
        if (subtitleView != null) {
            subtitleView.setText(subtitle);
        }
        FrameLayout avatar = findViewById(R.id.header_avatar);
        if (avatar != null) {
            avatar.setVisibility(showAvatar ? View.VISIBLE : View.GONE);
            TextView letter = findViewById(R.id.header_avatar_letter);
            if (letter != null) {
                letter.setText(UiUtils.initials(title));
            }
        }
        View bell = findViewById(R.id.header_bell);
        if (bell != null) {
            bell.setOnClickListener(v -> Router.openSyncStatus(this));
            refreshBellBadge();
        }
    }

    /** El timbre abre el detalle de cambios pendientes y muestra cuántos hay. */
    private void refreshBellBadge() {
        TextView count = findViewById(R.id.header_bell_count);
        if (count == null) {
            return;
        }
        app.runAsync(() -> {
            int total = app.getSyncRepository().countAttention(userId)
                    + app.getSyncRepository().countNeedsAuth(userId);
            app.runOnMain(() -> {
                if (isFinishing()) {
                    return;
                }
                if (total <= 0) {
                    count.setVisibility(View.GONE);
                } else {
                    count.setText(total > 9 ? "9+" : String.valueOf(total));
                    count.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    protected void setupBottomNav(int selectedItemId) {
        BottomNavigationView nav = findViewById(R.id.bottom_nav_container);
        if (nav == null) {
            return;
        }
        Role role = Role.from(user != null ? user.role : null);
        nav.getMenu().clear();
        nav.inflateMenu(role.menuRes);

        MenuItem target = nav.getMenu().findItem(Router.resolveNavId(selectedItemId));
        if (target == null) {
            target = nav.getMenu().getItem(0);
        }
        currentNavId = target.getItemId();
        nav.setSelectedItemId(currentNavId);
        nav.setOnItemSelectedListener(item -> {
            if (item.getItemId() == currentNavId) {
                return true;
            }
            handleNavItem(item);
            return true;
        });
    }

    private void handleNavItem(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.nav_home) {
            String role = user != null ? user.role : Role.PACIENTE.name();
            Class<?> target = Router.dashboardFor(role);
            if (!getClass().equals(target)) {
                startActivity(new Intent(this, target));
            }
            return;
        }
        if (id == R.id.nav_profile) {
            if (!(this instanceof ProfileActivity)) {
                startActivity(new Intent(this, ProfileActivity.class));
            }
            return;
        }
        if (id == R.id.nav_appointments || id == R.id.nav_agenda) {
            Router.openAgenda(this, id);
            return;
        }
        if (id == R.id.nav_history || id == R.id.nav_patients) {
            Role role = Role.from(user != null ? user.role : null);
            Router.openHistorial(this, id, role != Role.ENFERMERO, false);
            return;
        }
        if (id == R.id.nav_vitals) {
            Router.openHistorial(this, R.id.nav_history, false, true);
            return;
        }
        if (id == R.id.nav_lab || id == R.id.nav_orders) {
            Router.openLabOrders(this, id, null);
            return;
        }
        if (id == R.id.nav_results) {
            Router.openLabOrders(this, id, "DISPONIBLE");
        }
    }

    /** Agrega una tarjeta de estadística a un contenedor horizontal. */
    protected void addStat(LinearLayout container, String value, String label, int iconRes, String tone) {
        View card = getLayoutInflater().inflate(R.layout.item_stat_card, container, false);
        TextView valueView = card.findViewById(R.id.stat_value);
        TextView labelView = card.findViewById(R.id.stat_label);
        ImageView iconView = card.findViewById(R.id.stat_icon);

        int background;
        int color;
        switch (tone) {
            case "info":
                background = R.drawable.bg_stat_info;
                color = R.color.on_secondary_container;
                break;
            case "warning":
                background = R.drawable.bg_stat_warning;
                color = R.color.on_warning_container;
                break;
            case "success":
                background = R.drawable.bg_stat_success;
                color = R.color.on_success_container;
                break;
            default:
                background = R.drawable.bg_stat_primary;
                color = R.color.on_primary_container;
                break;
        }
        card.setBackgroundResource(background);
        int resolved = ContextCompat.getColor(this, color);
        valueView.setText(value);
        valueView.setTextColor(resolved);
        labelView.setText(label);
        labelView.setTextColor(resolved);
        iconView.setImageResource(iconRes);
        iconView.setImageTintList(ColorStateList.valueOf(resolved));
        iconView.setAlpha(0.75f);
        container.addView(card);
    }

    /** Agrega una acción rápida con icono y etiqueta. */
    protected void addQuickAction(LinearLayout container, int iconRes, String label, Runnable action) {
        View item = getLayoutInflater().inflate(R.layout.item_quick_action, container, false);
        ImageView icon = item.findViewById(R.id.quick_icon);
        TextView labelView = item.findViewById(R.id.quick_label);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primary)));
        labelView.setText(label);
        item.setOnClickListener(v -> action.run());
        container.addView(item);
    }

    /** Envuelve una fila con el fondo de tarjeta y un margen inferior. */
    protected void styleAsCard(View view) {
        view.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = UiUtils.dp(this, 8);
        view.setLayoutParams(params);
    }
}
