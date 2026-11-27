package sv.edu.ues.medichart.ui.lab;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.LabStatsDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;

public class LabDashboardActivity extends BaseAuthenticatedActivity {

    private LinearLayout statsContainer;
    private LinearLayout ordersContainer;
    private LabStatsDto stats;
    private List<LabOrderDto> orders = Collections.emptyList();
    private int pendingRequests;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_lab_dashboard);
        statsContainer = findViewById(R.id.stats_container);
        ordersContainer = findViewById(R.id.orders_container);
        findViewById(R.id.action_orders).setOnClickListener(v ->
                Router.openLabOrders(this, R.id.nav_orders, null));
        findViewById(R.id.banner_upload).setOnClickListener(v ->
                Router.openLabOrders(this, R.id.nav_orders, "PENDIENTE"));
        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        setupHeader(current.fullName, "Panel administrativo de pruebas", true);
        setupBottomNav(R.id.nav_home);
        loadSummary();
    }

    private void loadSummary() {
        pendingRequests = 2;

        app.getRepository().labStats(null, Formats.daysAgo(7),
                new AppRepository.RepoCallback<LabStatsDto>() {
                    @Override
                    public void onSuccess(LabStatsDto data) {
                        stats = data;
                        requestFinished();
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                        requestFinished();
                    }
                });

        app.getRepository().recentOrders(3, null, null,
                new AppRepository.RepoCallback<List<LabOrderDto>>() {
                    @Override
                    public void onSuccess(List<LabOrderDto> data) {
                        orders = data != null ? data : Collections.emptyList();
                        requestFinished();
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                        requestFinished();
                    }
                });
    }

    private void requestFinished() {
        if (--pendingRequests == 0 && !isFinishing()) {
            addStat(statsContainer, String.valueOf(stats != null ? stats.pending : 0), "Pendientes",
                    R.drawable.ic_clock, "warning");
            addStat(statsContainer, String.valueOf(stats != null ? stats.inProcess : 0), "En proceso",
                    R.drawable.ic_science, "info");
            addStat(statsContainer, String.valueOf(stats != null ? stats.recent : 0), "Órdenes recientes",
                    R.drawable.ic_description, "success");
            renderOrders(orders);
        }
    }

    private void renderOrders(List<LabOrderDto> labOrders) {
        ordersContainer.removeAllViews();
        for (LabOrderDto order : labOrders) {
            View row = getLayoutInflater().inflate(R.layout.item_lab_order, ordersContainer, false);
            ((TextView) row.findViewById(R.id.order_patient)).setText(order.patientName);
            ((TextView) row.findViewById(R.id.order_exam)).setText("Examen: " + order.examName);
            ((TextView) row.findViewById(R.id.order_note)).setText(order.note);
            ((TextView) row.findViewById(R.id.order_ordered_by))
                    .setText("Ordenado por: " + order.orderedByName);
            Statuses.apply(row.findViewById(R.id.order_status), order.status);
            row.setOnClickListener(v -> Router.openLabOrderDetail(this, order));
            ordersContainer.addView(row);
        }
    }
}
