package sv.edu.ues.medichart.ui.nurse;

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
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;

public class NurseDashboardActivity extends BaseAuthenticatedActivity {

    private LinearLayout statsContainer;
    private LinearLayout agendaContainer;
    private AppointmentStatsDto counts;
    private List<AgendaDto> agenda = Collections.emptyList();
    private int pendingRequests;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_nurse_dashboard);
        statsContainer = findViewById(R.id.stats_container);
        agendaContainer = findViewById(R.id.agenda_container);
        findViewById(R.id.action_agenda).setOnClickListener(v ->
                Router.openAgenda(this, Router.NAV_NONE));
        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        setupHeader(current.fullName, "Panel administrativo de enfermería", false);
        setupBottomNav(R.id.nav_home);
        setupQuickActions();
        loadSummary(current);
    }

    private void setupQuickActions() {
        LinearLayout actions = findViewById(R.id.quick_actions);
        addQuickAction(actions, R.drawable.ic_calendar_add, "Agendar cita",
                () -> Router.openAgendarCita(this));
        addQuickAction(actions, R.drawable.ic_description, "Historial médico",
                () -> Router.openHistorial(this, R.id.nav_history, false, false));
        addQuickAction(actions, R.drawable.ic_monitor_heart, "Toma de datos",
                () -> Router.openHistorial(this, R.id.nav_history, false, true));
    }

    private void loadSummary(UserDto current) {
        long start = Formats.startOfToday();
        long end = Formats.endOfToday();
        pendingRequests = 2;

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
            addStat(statsContainer, String.valueOf(counts != null ? counts.total : 0),
                    "Tareas asignadas hoy", R.drawable.ic_clipboard, "primary");
            addStat(statsContainer, String.valueOf(counts != null ? counts.pending : 0),
                    "Pendientes", R.drawable.ic_clock, "warning");
            renderAgenda(agenda);
        }
    }

    private void renderAgenda(List<AgendaDto> slots) {
        agendaContainer.removeAllViews();
        for (AgendaDto slot : slots) {
            View row = getLayoutInflater().inflate(R.layout.item_agenda_slot, agendaContainer, false);
            ((TextView) row.findViewById(R.id.slot_time)).setText(Formats.time(slot.scheduledAt));
            ((TextView) row.findViewById(R.id.slot_patient)).setText(slot.patientName);
            ((TextView) row.findViewById(R.id.slot_reason)).setText(slot.reason);
            Statuses.apply(row.findViewById(R.id.slot_status), slot.status);
            row.setOnClickListener(v ->
                    Router.openHistorial(this, R.id.nav_history, false, true));
            agendaContainer.addView(row);
        }
    }
}
