package sv.edu.ues.medichart.ui.lab;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.LabOrderCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.LabResultItemDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

/** Lista de órdenes de laboratorio filtrable por estado y por rol. */
public class LabOrdersActivity extends BaseAuthenticatedActivity {

    private static final int LIMIT = 50;

    private Role role;
    private String statusFilter;
    private LinearLayout orderContainer;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_lab_orders);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        orderContainer = findViewById(R.id.order_container);

        statusFilter = getIntent().getStringExtra(Router.EXTRA_ORDER_STATUS_FILTER);
        ((TextView) findViewById(R.id.toolbar_title)).setText(
                "DISPONIBLE".equals(statusFilter) ? "Resultados disponibles"
                        : "Órdenes de laboratorio");

        setupFilters();
        loadUser(this::bindUser);
    }

    private void setupFilters() {
        bindFilter(R.id.filter_all, null);
        bindFilter(R.id.filter_pending, "PENDIENTE");
        bindFilter(R.id.filter_process, "EN_PROCESO");
        bindFilter(R.id.filter_ready, "LISTO");
        bindFilter(R.id.filter_available, "DISPONIBLE");
        highlightFilter();
    }

    private void bindFilter(int buttonId, final String status) {
        ((MaterialButton) findViewById(buttonId)).setOnClickListener(v -> {
            statusFilter = status;
            highlightFilter();
            loadOrders();
        });
    }

    private void highlightFilter() {
        int[] ids = {R.id.filter_all, R.id.filter_pending, R.id.filter_process,
                R.id.filter_ready, R.id.filter_available};
        String[] values = {null, "PENDIENTE", "EN_PROCESO", "LISTO", "DISPONIBLE"};
        for (int i = 0; i < ids.length; i++) {
            MaterialButton button = findViewById(ids[i]);
            boolean active = values[i] == null ? statusFilter == null
                    : values[i].equals(statusFilter);
            button.setAlpha(active ? 1f : 0.55f);
            button.setTypeface(null, active ? android.graphics.Typeface.BOLD
                    : android.graphics.Typeface.NORMAL);
        }
    }

    private void bindUser(UserDto current) {
        role = Role.from(current.role);
        if (role == Role.ENFERMERO) {
            UiUtils.toast(this, "Las órdenes de laboratorio no están disponibles para tu rol");
            finish();
            return;
        }
        if (role == Role.DOCTOR) {
            findViewById(R.id.btn_create_order).setVisibility(View.VISIBLE);
            findViewById(R.id.btn_create_order).setOnClickListener(v ->
                    Router.openCreateLabOrder(this));
        }
        int requestedNav = getIntent().getIntExtra(Router.EXTRA_NAV_ID, Router.NAV_NONE);
        int defaultNav = role == Role.PACIENTE ? R.id.nav_lab : R.id.nav_orders;
        setupBottomNav(requestedNav != Router.NAV_NONE ? requestedNav : defaultNav);
        loadOrders();
    }

    private void loadOrders() {
        if (user == null) {
            return;
        }
        Long patientId = role == Role.PACIENTE ? user.id : null;
        Long orderedById = role == Role.DOCTOR ? user.id : null;

        // 1) Lectura local inmediata (funciona sin conexión).
        app.runAsync(() -> {
            List<LabOrderCache> cached =
                    app.getSyncRepository().readLabOrders(patientId, orderedById);
            app.runOnMain(() -> render(toDtos(cached)));
        });

        if (!NetworkUtils.isOnline(this)) {
            refreshSyncBanner();
            return;
        }

        // 2) Refresco online.
        AppRepository.RepoCallback<List<LabOrderDto>> callback =
                new AppRepository.RepoCallback<List<LabOrderDto>>() {
                    @Override
                    public void onSuccess(List<LabOrderDto> data) {
                        List<LabOrderDto> fresh = data != null ? data : Collections.emptyList();
                        app.runAsync(() -> {
                            app.getSyncRepository().replaceLabOrderCache(
                                    patientId, orderedById, fresh);
                            List<LabOrderCache> cached =
                                    app.getSyncRepository().readLabOrders(patientId, orderedById);
                            app.runOnMain(() -> render(toDtos(cached)));
                        });
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                };
        switch (role) {
            case PACIENTE:
                app.getRepository().recentOrders(LIMIT, user.id, null, callback);
                break;
            case DOCTOR:
                app.getRepository().recentOrders(LIMIT, null, user.id, callback);
                break;
            case LABORATORIO:
            default:
                app.getRepository().recentOrders(LIMIT, null, null, callback);
                break;
        }
    }

    private List<LabOrderDto> toDtos(List<LabOrderCache> rows) {
        List<LabOrderDto> result = new ArrayList<>();
        if (rows == null) {
            return result;
        }
        for (LabOrderCache row : rows) {
            LabOrderDto dto = new LabOrderDto();
            dto.id = row.id;
            dto.patientId = row.patientId;
            dto.orderedById = row.orderedById;
            dto.patientName = row.patientName;
            dto.examName = row.examName;
            dto.status = row.status;
            dto.note = row.note;
            dto.orderedByName = row.orderedByName;
            dto.labName = row.labName;
            dto.createdAt = row.createdAt;
            dto.authorized = row.authorized;
            dto.updatedAt = row.updatedAt;
            dto.results = parseResults(row.resultsJson);
            result.add(dto);
        }
        return result;
    }

    private List<LabResultItemDto> parseResults(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<>();
        }
        try {
            Type type = new TypeToken<java.util.List<LabResultItemDto>>() { }.getType();
            List<LabResultItemDto> items = new Gson().fromJson(json, type);
            return items != null ? items : new ArrayList<>();
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    private void render(List<LabOrderDto> orders) {
        orderContainer.removeAllViews();
        int shown = 0;
        for (LabOrderDto order : orders) {
            if (statusFilter != null && !statusFilter.equalsIgnoreCase(value(order.status))) {
                continue;
            }
            shown++;
            View row = getLayoutInflater().inflate(R.layout.item_lab_order_full,
                    orderContainer, false);
            styleAsCard(row);
            ((TextView) row.findViewById(R.id.order_patient)).setText(value(order.patientName));
            ((TextView) row.findViewById(R.id.order_exam)).setText(
                    "Examen: " + value(order.examName));
            ((TextView) row.findViewById(R.id.order_note)).setText(
                    isEmpty(order.note) ? "Sin nota registrada" : "Nota: " + order.note);
            ((TextView) row.findViewById(R.id.order_ordered_by)).setText(
                    "Ordenado por: " + value(order.orderedByName));
            ((TextView) row.findViewById(R.id.order_lab)).setText(
                    isEmpty(order.labName) ? "Sin laboratorio asignado"
                            : "Laboratorio: " + order.labName);
            TextView authorized = row.findViewById(R.id.order_authorized);
            authorized.setText(order.authorized ? "Autorizado" : "Sin autorizar");
            authorized.setBackgroundResource(order.authorized
                    ? R.drawable.bg_badge_success : R.drawable.bg_badge_neutral);
            authorized.setTextColor(getColor(order.authorized
                    ? R.color.on_success_container : R.color.on_surface_variant));
            ((TextView) row.findViewById(R.id.order_date)).setText(
                    order.createdAt > 0L ? "Creada: " + Formats.shortDate(order.createdAt) : "");
            Statuses.apply((TextView) row.findViewById(R.id.order_status), order.status);
            row.setOnClickListener(v -> Router.openLabOrderDetail(this, order));
            orderContainer.addView(row);
        }
        if (shown == 0) {
            addEmpty("No hay órdenes con este estado.");
        }
    }

    private void addEmpty(String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(getColor(R.color.on_surface_variant));
        empty.setTextSize(13f);
        empty.setPadding(0, UiUtils.dp(this, 12), 0, UiUtils.dp(this, 12));
        orderContainer.addView(empty);
    }

    private String value(String text) {
        return text == null ? "" : text;
    }

    private boolean isEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }
}
