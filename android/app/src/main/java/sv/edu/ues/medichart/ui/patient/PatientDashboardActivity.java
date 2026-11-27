package sv.edu.ues.medichart.ui.patient;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AppointmentStatsDto;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.NextAppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

public class PatientDashboardActivity extends BaseAuthenticatedActivity {

    private LinearLayout activityContainer;
    private NextAppointmentDto next;
    private AppointmentStatsDto stats;
    private List<LabOrderDto> orders = Collections.emptyList();
    private int pendingRequests;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_patient_dashboard);
        activityContainer = findViewById(R.id.activity_container);
        findViewById(R.id.action_history).setOnClickListener(v ->
                Router.openHistorial(this, R.id.nav_history));
        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        setupHeader("¡Hola, " + UiUtils.firstName(current.fullName) + "!", "Revisa tu próxima cita", false);
        setupBottomNav(R.id.nav_home);
        setupQuickActions();
        loadSummary(current);
    }

    private void setupQuickActions() {
        LinearLayout actions = findViewById(R.id.quick_actions);
        addQuickAction(actions, R.drawable.ic_calendar_add, "Agendar cita",
                () -> Router.openAgendarCita(this));
        addQuickAction(actions, R.drawable.ic_description, "Historial médico",
                () -> Router.openHistorial(this, R.id.nav_history));
        addQuickAction(actions, R.drawable.ic_science, "Laboratorio",
                () -> Router.openLabOrders(this, R.id.nav_lab, null));
    }

    private void loadSummary(UserDto current) {
        long now = System.currentTimeMillis();
        pendingRequests = 3;

        app.getRepository().nextAppointment(current.id, now,
                new AppRepository.RepoCallback<NextAppointmentDto>() {
                    @Override
                    public void onSuccess(NextAppointmentDto data) {
                        next = data;
                        requestFinished(current);
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                        requestFinished(current);
                    }
                });

        app.getRepository().appointmentCounts(null, Formats.startOfToday(), Formats.endOfToday(),
                current.id, new AppRepository.RepoCallback<AppointmentStatsDto>() {
                    @Override
                    public void onSuccess(AppointmentStatsDto data) {
                        stats = data;
                        requestFinished(current);
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                        requestFinished(current);
                    }
                });

        app.getRepository().recentOrders(2, current.id, null,
                new AppRepository.RepoCallback<List<LabOrderDto>>() {
                    @Override
                    public void onSuccess(List<LabOrderDto> data) {
                        orders = data != null ? data : Collections.emptyList();
                        requestFinished(current);
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                        requestFinished(current);
                    }
                });
    }

    private void requestFinished(UserDto current) {
        if (--pendingRequests == 0 && !isFinishing()) {
            render(current, next, stats != null ? stats.patientTotal : 0, orders);
        }
    }

    private void render(UserDto current, NextAppointmentDto upcoming, int todayCount,
                        List<LabOrderDto> recent) {
        TextView subtitle = findViewById(R.id.header_subtitle);
        if (todayCount > 0) {
            subtitle.setText(todayCount == 1
                    ? "Tienes 1 cita programada hoy"
                    : "Tienes " + todayCount + " citas programadas hoy");
        } else {
            subtitle.setText("Revisa tu próxima cita");
        }

        TextView doctor = findViewById(R.id.next_doctor);
        TextView status = findViewById(R.id.next_status);
        TextView detail = findViewById(R.id.next_detail);
        TextView date = findViewById(R.id.next_date);
        TextView time = findViewById(R.id.next_time);
        View scheduleRow = findViewById(R.id.next_schedule_row);

        if (upcoming != null) {
            doctor.setText(value(upcoming.doctorName));
            detail.setText(value(upcoming.specialty) + " · " + value(upcoming.place));
            date.setText(Formats.shortDate(upcoming.scheduledAt));
            time.setText(Formats.time(upcoming.scheduledAt));
            Statuses.apply(status, upcoming.status);
            status.setVisibility(View.VISIBLE);
            scheduleRow.setVisibility(View.VISIBLE);
        } else {
            doctor.setText("Sin citas próximas");
            detail.setText("Agenda una nueva cita con tu doctor");
            status.setVisibility(View.GONE);
            scheduleRow.setVisibility(View.GONE);
        }

        renderActivity(recent);
    }

    private void renderActivity(List<LabOrderDto> labOrders) {
        activityContainer.removeAllViews();
        if (labOrders.isEmpty()) {
            View row = getLayoutInflater().inflate(R.layout.item_list_row, activityContainer, false);
            styleAsCard(row);
            ((ImageView) row.findViewById(R.id.row_icon)).setImageResource(R.drawable.ic_description);
            ((TextView) row.findViewById(R.id.row_title)).setText("Historial médico");
            ((TextView) row.findViewById(R.id.row_subtitle))
                    .setText("Aún no tienes resultados de laboratorio");
            row.setOnClickListener(v ->
                    Router.openHistorial(this, R.id.nav_history));
            activityContainer.addView(row);
            return;
        }

        for (LabOrderDto order : labOrders) {
            View row = getLayoutInflater().inflate(R.layout.item_list_row, activityContainer, false);
            styleAsCard(row);
            ((ImageView) row.findViewById(R.id.row_icon)).setImageResource(R.drawable.ic_science);
            ((TextView) row.findViewById(R.id.row_title))
                    .setText("Resultados de " + value(order.examName));
            ((TextView) row.findViewById(R.id.row_subtitle))
                    .setText(value(order.labName) + " · " + Statuses.label(order.status));

            row.findViewById(R.id.row_chevron).setVisibility(View.GONE);
            View dot = row.findViewById(R.id.row_dot);
            dot.setVisibility(View.VISIBLE);
            dot.setBackgroundResource("warning".equals(Statuses.tone(order.status))
                    ? R.drawable.bg_dot_warning
                    : R.drawable.bg_dot_primary);

            row.setOnClickListener(v -> Router.openLabOrderDetail(this, order));
            activityContainer.addView(row);
        }
    }

    private String value(String text) {
        return text == null ? "" : text;
    }
}
