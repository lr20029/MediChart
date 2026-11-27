package sv.edu.ues.medichart.ui.appointments;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

/** Agenda de citas: próximas e historial, con cancelación y acceso a horarios. */
public class AgendaActivity extends BaseAuthenticatedActivity {

    private static final long YEAR_MS = 365L * 24L * 60L * 60L * 1000L;

    private Role role;
    private boolean upcoming = true;
    private LinearLayout appointmentContainer;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_agenda);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Mis citas");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        appointmentContainer = findViewById(R.id.appointment_container);

        Chip upcomingChip = findViewById(R.id.chip_upcoming);
        upcomingChip.setChecked(true);
        ((ChipGroup) findViewById(R.id.filter_group)).setOnCheckedChangeListener((group, checkedId) -> {
            boolean next = checkedId == R.id.chip_upcoming;
            if (next != upcoming) {
                upcoming = next;
                loadAppointments();
            }
        });
        findViewById(R.id.btn_new_appointment).setOnClickListener(v -> Router.openAgendarCita(this));
        findViewById(R.id.btn_schedule).setOnClickListener(v -> Router.openSchedule(this));

        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        role = Role.from(current.role);
        if (role == Role.LABORATORIO) {
            UiUtils.toast(this, "Laboratorio: no tienes citas. Se muestran tus órdenes.");
            Router.openLabOrders(this, R.id.nav_orders, null);
            finish();
            return;
        }
        int requestedNav = getIntent().getIntExtra(Router.EXTRA_NAV_ID, Router.NAV_NONE);
        int defaultNav = role == Role.PACIENTE ? R.id.nav_appointments : R.id.nav_agenda;
        setupBottomNav(requestedNav != Router.NAV_NONE ? requestedNav : defaultNav);
        if (role == Role.DOCTOR) {
            findViewById(R.id.btn_schedule).setVisibility(View.VISIBLE);
        }
        loadAppointments();
    }

    private void loadAppointments() {
        if (user == null || role == null) {
            return;
        }
        long now = System.currentTimeMillis();
        long from = upcoming ? now : 0L;
        long to = upcoming ? now + YEAR_MS : now;
        Long patientId = role == Role.PACIENTE ? user.id : null;
        Long staffId = role == Role.PACIENTE ? null : user.id;

        ((TextView) findViewById(R.id.appointments_hint)).setText(upcoming
                ? "Citas programadas a partir de hoy"
                : "Citas anteriores registradas");

        app.getRepository().appointments(patientId, staffId, from, to,
                new AppRepository.RepoCallback<List<AppointmentDto>>() {
                    @Override
                    public void onSuccess(List<AppointmentDto> data) {
                        render(data != null ? data : Collections.emptyList());
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                });
    }

    private void render(List<AppointmentDto> appointments) {
        appointmentContainer.removeAllViews();
        if (appointments.isEmpty()) {
            addEmpty(upcoming ? "No tienes citas próximas."
                    : "No hay citas en tu historial.");
            return;
        }
        for (AppointmentDto appointment : appointments) {
            View row = getLayoutInflater().inflate(R.layout.item_appointment,
                    appointmentContainer, false);
            styleAsCard(row);

            TextView title = row.findViewById(R.id.appt_title);
            TextView subtitle = row.findViewById(R.id.appt_subtitle);
            TextView meta = row.findViewById(R.id.appt_meta);
            String person = role == Role.PACIENTE ? appointment.staffName : appointment.patientName;
            title.setText((value(person).isEmpty() ? "Cita" : value(person))
                    + " · " + Formats.shortDate(appointment.scheduledAt));

            StringBuilder detail = new StringBuilder(value(appointment.reason));
            if (!isEmpty(appointment.place)) {
                if (detail.length() > 0) {
                    detail.append(" · ");
                }
                detail.append(appointment.place);
            }
            subtitle.setText(detail.length() > 0 ? detail.toString() : "Sin motivo registrado");
            meta.setText(Formats.time(appointment.scheduledAt) + " · "
                    + Statuses.label(appointment.status));
            row.findViewById(R.id.appt_chevron).setVisibility(View.GONE);

            LinearLayout details = (LinearLayout) title.getParent();
            View actions = getLayoutInflater().inflate(R.layout.view_appointment_actions,
                    details, false);
            Statuses.apply((TextView) actions.findViewById(R.id.appt_status), appointment.status);
            View cancel = actions.findViewById(R.id.btn_cancel_appointment);
            if (!upcoming || "CANCELADA".equalsIgnoreCase(value(appointment.status))) {
                cancel.setVisibility(View.GONE);
            } else {
                cancel.setOnClickListener(v -> cancel(appointment.id));
            }
            details.addView(actions);

            appointmentContainer.addView(row);
        }
    }

    private void cancel(final long appointmentId) {
        app.getRepository().cancelAppointment(appointmentId,
                new AppRepository.RepoCallback<AppointmentDto>() {
                    @Override
                    public void onSuccess(AppointmentDto data) {
                        UiUtils.toast(AgendaActivity.this, "Cita cancelada");
                        loadAppointments();
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                });
    }

    private void addEmpty(String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(getColor(R.color.on_surface_variant));
        empty.setTextSize(13f);
        empty.setPadding(0, UiUtils.dp(this, 12), 0, UiUtils.dp(this, 12));
        appointmentContainer.addView(empty);
    }

    private String value(String text) {
        return text == null ? "" : text;
    }

    private boolean isEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }
}
