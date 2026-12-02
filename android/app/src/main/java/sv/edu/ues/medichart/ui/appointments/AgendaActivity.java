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
import sv.edu.ues.medichart.data.local.entity.AppointmentCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.AppointmentStatusRequest;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

/** Agenda de citas: próximas e historial, con cancelación y acceso a horarios. */
public class AgendaActivity extends BaseAuthenticatedActivity {

    private static final long YEAR_MS = 365L * 24L * 60L * 60L * 1000L;

    private Role role;
    private boolean upcoming = true;
    private boolean firstResume = true;
    private volatile int loadGeneration;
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

    @Override
    protected void onResume() {
        super.onResume();
        if (firstResume) {
            firstResume = false;
            return;
        }
        if (hasSession() && role == Role.PACIENTE && user != null) {
            loadAppointments();
        }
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
        loadAppointments(true);
    }

    private void loadAppointments(boolean refreshOnline) {
        final int generation = ++loadGeneration;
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

        // 1) Lectura local inmediata (funciona sin conexión).
        app.runAsync(() -> {
            List<AppointmentCache> cached =
                    app.getSyncRepository().readAppointments(patientId, staffId, from, to);
            app.runOnMain(() -> {
                if (generation == loadGeneration && !isFinishing()) {
                    render(toDtos(cached));
                }
            });
        });

        // 2) Refresco online cuando hay red.
        if (!refreshOnline || !NetworkUtils.isOnline(this)) {
            refreshSyncBanner();
            return;
        }
        app.getRepository().appointments(patientId, staffId, from, to,
                new AppRepository.RepoCallback<List<AppointmentDto>>() {
                    @Override
                    public void onSuccess(List<AppointmentDto> data) {
                        if (generation != loadGeneration) {
                            return;
                        }
                        List<AppointmentDto> fresh = data != null ? data : Collections.emptyList();
                        app.runAsync(() -> {
                            if (generation != loadGeneration) {
                                return;
                            }
                            app.getSyncRepository().replaceAppointmentCache(
                                    fresh, patientId, staffId, from, to);
                            List<AppointmentCache> cached = app.getSyncRepository()
                                    .readAppointments(patientId, staffId, from, to);
                            app.runOnMain(() -> {
                                if (generation == loadGeneration && !isFinishing()) {
                                    render(toDtos(cached));
                                }
                            });
                        });
                    }

                    @Override
                    public void onError(String message, int code) {
                        if (generation == loadGeneration) {
                            handleApiError(message, code);
                        }
                    }
                });
    }

    private List<AppointmentDto> toDtos(List<AppointmentCache> rows) {
        List<AppointmentDto> result = new java.util.ArrayList<>();
        if (rows == null) {
            return result;
        }
        for (AppointmentCache row : rows) {
            AppointmentDto dto = new AppointmentDto();
            dto.id = row.id;
            dto.patientId = row.patientId;
            dto.staffId = row.staffId;
            dto.scheduledAt = row.scheduledAt;
            dto.patientName = row.patientName;
            dto.staffName = row.staffName;
            dto.specialty = row.specialty;
            dto.reason = row.reason;
            dto.place = row.place;
            dto.status = row.status;
            result.add(dto);
        }
        return result;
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
            if (role == Role.DOCTOR && appointment.patientId > 0L) {
                title.setOnClickListener(v -> Router.openPatientDetail(
                        AgendaActivity.this, appointment.patientId,
                        value(appointment.patientName), appointment.id));
            }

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
            boolean active = upcoming && (isStatus(appointment.status, "PENDIENTE")
                    || isStatus(appointment.status, "CONFIRMADA"));
            View confirm = actions.findViewById(R.id.btn_confirm_appointment);
            View finish = actions.findViewById(R.id.btn_finish_appointment);
            boolean assignedProfessional = (role == Role.DOCTOR || role == Role.ENFERMERO)
                    && appointment.staffId == userId;
            if (assignedProfessional && appointment.id > 0L) {
                if (isStatus(appointment.status, "PENDIENTE")) {
                    confirm.setVisibility(View.VISIBLE);
                    confirm.setOnClickListener(v -> {
                        v.setEnabled(false);
                        changeStatus(appointment, "CONFIRMADA");
                    });
                } else if (isStatus(appointment.status, "CONFIRMADA")) {
                    finish.setVisibility(View.VISIBLE);
                    finish.setOnClickListener(v -> {
                        v.setEnabled(false);
                        changeStatus(appointment, "FINALIZADA");
                    });
                }
            }

            View cancel = actions.findViewById(R.id.btn_cancel_appointment);
            View change = actions.findViewById(R.id.btn_reschedule_appointment);
            if (!active) {
                cancel.setVisibility(View.GONE);
                change.setVisibility(View.GONE);
            } else {
                cancel.setOnClickListener(v -> cancel(appointment));
                change.setVisibility(View.VISIBLE);
                change.setOnClickListener(v -> Router.openReschedule(this, appointment));
            }
            details.addView(actions);

            appointmentContainer.addView(row);
        }
    }

    /** Guarda el nuevo estado localmente y deja el PUT en la cola de sincronización. */
    private void changeStatus(final AppointmentDto appointment, final String newStatus) {
        boolean assignedProfessional = role == Role.DOCTOR || role == Role.ENFERMERO;
        if (!assignedProfessional || appointment.id <= 0L || appointment.staffId != userId
                || !canChangeStatus(appointment.status, newStatus)) {
            return;
        }
        // Invalida cualquier GET anterior que todavía pueda devolver el estado viejo.
        loadGeneration++;
        app.runAsync(() -> {
            AppointmentCache row = app.getDatabase().appointmentDao().findById(appointment.id);
            String currentStatus = row != null ? row.status : appointment.status;
            if (!canChangeStatus(currentStatus, newStatus)) {
                app.runOnMain(() -> loadAppointments(false));
                return;
            }
            if (row == null) {
                row = cacheOf(appointment);
            }
            row.status = newStatus;
            row.cachedAt = System.currentTimeMillis();
            app.getDatabase().appointmentDao().insert(row);
            app.getSyncRepository().enqueueAppointmentStatus(userId, appointment.id,
                    new AppointmentStatusRequest(newStatus));
            app.scheduleSync();
            app.runOnMain(() -> {
                String label = "CONFIRMADA".equals(newStatus) ? "confirmada" : "finalizada";
                UiUtils.toast(this, "Cita " + label + ". Se sincronizará automáticamente.");
                refreshSyncBanner();
                // No se solicita un GET inmediato que pueda sobrescribir el cambio optimista.
                loadAppointments(false);
            });
        });
    }

    private boolean canChangeStatus(String currentStatus, String newStatus) {
        return (isStatus(currentStatus, "PENDIENTE") && "CONFIRMADA".equals(newStatus))
                || (isStatus(currentStatus, "CONFIRMADA") && "FINALIZADA".equals(newStatus));
    }

    private AppointmentCache cacheOf(AppointmentDto appointment) {
        AppointmentCache row = new AppointmentCache();
        row.id = appointment.id;
        row.patientId = appointment.patientId;
        row.staffId = appointment.staffId;
        row.scheduledAt = appointment.scheduledAt;
        row.patientName = appointment.patientName;
        row.staffName = appointment.staffName;
        row.specialty = appointment.specialty;
        row.reason = appointment.reason;
        row.place = appointment.place;
        row.status = appointment.status;
        return row;
    }

    /** Cancela también sin conexión: la operación queda en la cola de sincronización. */
    private void cancel(final AppointmentDto appointment) {
        final long appointmentId = appointment.id;
        app.runAsync(() -> {
            if (appointmentId < 0L) {
                // Era una cita local: se descarta y su horario vuelve a estar libre.
                AppointmentCache local = app.getDatabase().appointmentDao().findById(appointmentId);
                if (local != null && !"CANCELADA".equalsIgnoreCase(value(local.status))) {
                    local.status = "CANCELADA";
                    app.getDatabase().appointmentDao().insert(local);
                }
                app.getDatabase().syncOperationDao().deleteAppointmentCreate(userId, appointmentId);
                app.getDatabase().appointmentDao().deleteById(appointmentId);
                app.getSyncRepository().releaseSlotIfFree(appointment.staffId, appointment.scheduledAt);
            } else {
                AppointmentCache row = app.getDatabase().appointmentDao().findById(appointmentId);
                if (row == null) {
                    row = new AppointmentCache();
                    row.id = appointmentId;
                    row.patientId = appointment.patientId;
                    row.staffId = appointment.staffId;
                }
                row.status = "CANCELADA";
                row.cachedAt = System.currentTimeMillis();
                app.getDatabase().appointmentDao().insert(row);
                app.getSyncRepository().releaseSlotIfFree(row.staffId, row.scheduledAt);
                app.getSyncRepository().enqueueAppointmentCancel(userId, appointmentId);
            }
            app.scheduleSync();
            app.runOnMain(() -> {
                UiUtils.toast(this,
                        "Cita cancelada. Se sincronizará automáticamente.");
                refreshSyncBanner();
                loadAppointments(false);
            });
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

    private boolean isStatus(String actual, String expected) {
        return expected.equalsIgnoreCase(value(actual).trim());
    }

    private String value(String text) {
        return text == null ? "" : text;
    }

    private boolean isEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }
}
