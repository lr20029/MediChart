package sv.edu.ues.medichart.ui.common;

import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.Nullable;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.util.Router;

/**
 * Pantalla compartida para los módulos que se implementarán en las
 * siguientes fases (citas, historial, resultados, etc.).
 */
public class PlaceholderActivity extends BaseAuthenticatedActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_placeholder);

        String title = getIntent().getStringExtra(Router.EXTRA_TITLE);
        String description = getIntent().getStringExtra(Router.EXTRA_DESCRIPTION);
        int navItemId = getIntent().getIntExtra(Router.EXTRA_NAV_ID, Router.NAV_NONE);

        if (title == null || title.trim().isEmpty()) {
            title = "Módulo";
        }
        ((TextView) findViewById(R.id.toolbar_title)).setText(title);
        ((TextView) findViewById(R.id.placeholder_description)).setText(
                description != null ? description : Router.defaultDescription(title));

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        loadUser(current -> {
            setupBottomNav(navItemId);
            findViewById(R.id.btn_go_home).setOnClickListener(v ->
                    goHome(current));
        });
    }

    private void goHome(UserDto current) {
        startActivity(Router.dashboardIntent(this, current.role));
        finish();
    }
}
