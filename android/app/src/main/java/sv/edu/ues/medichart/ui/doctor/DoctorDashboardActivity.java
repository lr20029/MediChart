package sv.edu.ues.medichart.ui.doctor;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AgendaDto;
import sv.edu.ues.medichart.data.remote.dto.AppointmentStatsDto;
import sv.edu.ues.medichart.data.remote.dto.LabStatsDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

public class DoctorDashboardActivity extends BaseAuthenticatedActivity {

    private LinearLayout statsContainer;
    private LinearLayout agendaContainer;
    private AppointmentStatsDto counts;
    private LabStatsDto labStats;
    private List<AgendaDto> agenda = Collections.emptyList();
    private int pendingRequests;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_doctor_dashboard);
        statsContainer = findViewById(R.id.stats_container);
        agendaContainer = findViewById(R.id.agenda_container);
        findViewById(R.id.action_agenda).setOnClickListener(v ->
                Router.openAgenda(this, R.id.nav_agenda));
        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        setupHeader(current.fullName, "Panel administrativo de medicina", false);
        setupBottomNav(R.id.nav_home);
        setupQuickActions();
        loadSummary(current);
    }

    private void setupQuickActions() {
        LinearLayout actions = findViewById(R.id.quick_actions);
        addQuickAction(actions, R.drawable.ic_calendar, "Ver agenda",
                () -> Router.openAgenda(this, R.id.nav_agenda));
        addQuickAction(actions, R.drawable.ic_history, "Historial",
                () -> Router.openHistorial(this, R.id.nav_patients));
        addQuickAction(actions, R.drawable.ic_clipboard, "Consulta",
                () -> Router.openHistorial(this, R.id.nav_patients, true, true));
        addQuickAction(actions, R.drawable.ic_science, "Solicitar examen",
                () -> Router.openCreateLabOrder(this));
    }

    private void loadSummary(UserDto current) {
        long start = Formats.startOfToday();
        long end = Formats.endOfToday();
        pendingRequests = 3;

        app.getRepository().appointmentCounts(current.id, start, end, null,
                new AppRepository.RepoCallback<AppointmentStatsDto>() {
                    @Override
                    public void onSuccess(AppointmentStatsDto data) {
                        counts = data;
                        requestFinished();
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                        requestFinished();
                    }
                });

        app.getRepository().labStats(current.id, Formats.daysAgo(7),
                new AppRepository.RepoCallback<LabStatsDto>() {
                    @Override
                    public void onSuccess(LabStatsDto data) {
                        labStats = data;
                        requestFinished();
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                        requestFinished();
                    }
                });

        app.getRepository().agenda(current.id, start, end,
                new AppRepository.RepoCallback<List<AgendaDto>>() {
                    @Override
                    public void onSuccess(List<AgendaDto> data) {
                        agenda = data != null ? data : Collections.emptyList();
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
            addStat(statsContainer, String.valueOf(counts != null ? counts.total : 0), "Pacientes hoy",
                    R.drawable.ic_group, "primary");
            addStat(statsContainer, String.valueOf(counts != null ? counts.pending : 0), "Pendientes",
                    R.drawable.ic_clock, "warning");
            addStat(statsContainer, String.valueOf(labStats != null ? labStats.recent : 0), "Exámenes",
                    R.drawable.ic_science, "info");
            renderAgenda(agenda);
        }
    }

    private void renderAgenda(List<AgendaDto> slots) {
        agendaContainer.removeAllViews();
        if (slots.isEmpty()) {
            addEmptyMessage(agendaContainer, "No tienes citas programadas para hoy.");
            return;
        }
        for (AgendaDto slot : slots) {
            View row = getLayoutInflater().inflate(R.layout.item_agenda_slot, agendaContainer, false);
            ((TextView) row.findViewById(R.id.slot_time)).setText(Formats.time(slot.scheduledAt));
            ((TextView) row.findViewById(R.id.slot_patient)).setText(slot.patientName);
            ((TextView) row.findViewById(R.id.slot_reason)).setText(slot.reason);
            Statuses.apply(row.findViewById(R.id.slot_status), slot.status);
            row.setOnClickListener(v -> Router.openPatientDetail(
                    this, slot.patientId, slot.patientName, slot.id));
            agendaContainer.addView(row);
        }
    }

    private void addEmptyMessage(LinearLayout container, String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(getColor(R.color.on_surface_variant));
        empty.setTextSize(12f);
        empty.setPadding(0, UiUtils.dp(this, 8), 0, UiUtils.dp(this, 8));
        container.addView(empty);
    }
}
