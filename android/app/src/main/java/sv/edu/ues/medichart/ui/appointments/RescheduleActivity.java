package sv.edu.ues.medichart.ui.appointments;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;

import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.AppointmentCache;
import sv.edu.ues.medichart.data.local.entity.ScheduleCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AppointmentCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.AppointmentRescheduleRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.DateTimePickers;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

/** Reagenda una cita y libera el bloque horario que deja libre. */
public class RescheduleActivity extends BaseAuthenticatedActivity {

    private long appointmentId;
    private long patientId;
    private long staffId;
    private long oldAt;
    private String patientName = "";
    private String staffName = "";
    private String reason = "";
    private EditText dateInput;
    private EditText timeInput;
    private EditText reasonInput;
    private View timeLayout;
    private LinearLayout scheduleContainer;
    private Role role;
    private ScheduleDto selectedSlot;
    private int slotsRequestVersion;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_reschedule);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Reagendar cita");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        appointmentId = getIntent().getLongExtra(Router.EXTRA_APPOINTMENT_ID, 0L);
        patientId = getIntent().getLongExtra(Router.EXTRA_APPOINTMENT_PATIENT_ID, 0L);
        staffId = getIntent().getLongExtra(Router.EXTRA_APPOINTMENT_STAFF_ID, 0L);
        oldAt = getIntent().getLongExtra(Router.EXTRA_APPOINTMENT_AT, 0L);
        patientName = value(getIntent().getStringExtra(Router.EXTRA_APPOINTMENT_PATIENT_NAME));
        staffName = value(getIntent().getStringExtra(Router.EXTRA_APPOINTMENT_STAFF_NAME));
        reason = value(getIntent().getStringExtra(Router.EXTRA_APPOINTMENT_REASON));

        dateInput = findViewById(R.id.input_date);
        timeInput = findViewById(R.id.input_time);
        reasonInput = findViewById(R.id.input_reason);
        reasonInput.setText(reason);
        timeLayout = findViewById(R.id.time_layout);
        scheduleContainer = findViewById(R.id.schedule_container);
        DateTimePickers.attachDate(this, dateInput);
        DateTimePickers.attachTime(this, timeInput);
        dateInput.setText(Formats.inputDate(oldAt > 0L ? oldAt : Formats.atDay(1, 9, 0)));
        timeInput.setText("");

        ((TextView) findViewById(R.id.reschedule_current)).setText(
                "Paciente: " + (patientName.isEmpty() ? "—" : patientName)
                        + "\nDoctor: " + (staffName.isEmpty() ? "—" : staffName)
                        + "\nFecha actual: " + Formats.shortDate(oldAt) + " " + Formats.time(oldAt));

        findViewById(R.id.btn_view_slots).setOnClickListener(v -> {
            if (role == null) {
                UiUtils.toast(this, "Espera mientras se carga tu perfil");
                return;
            }
            if (isEmpty(text(dateInput))) {
                UiUtils.toast(this, "Selecciona primero la fecha");
                return;
            }
            selectedSlot = null;
            timeInput.setText("");
            boolean manualTime = role != Role.PACIENTE;
            timeLayout.setVisibility(manualTime ? View.VISIBLE : View.GONE);
            findViewById(R.id.btn_custom_time).setVisibility(
                    manualTime ? View.VISIBLE : View.GONE);
            loadSlots();
        });
        findViewById(R.id.btn_custom_time).setOnClickListener(v ->
                DateTimePickers.showTime(this, timeInput));
        ((MaterialButton) findViewById(R.id.btn_submit)).setOnClickListener(v -> submit());
        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        role = Role.from(current.role);
        if (role == Role.PACIENTE) {
            selectedSlot = null;
            timeInput.setText("");
            timeLayout.setVisibility(View.GONE);
            findViewById(R.id.btn_custom_time).setVisibility(View.GONE);
        }
    }

    private void loadSlots() {
        if (staffId <= 0L) {
            UiUtils.toast(this, "No se identificó el doctor de la cita");
            return;
        }
        final long requestedStaffId = staffId;
        final String date = text(dateInput);
        final int requestVersion = ++slotsRequestVersion;
        app.runAsync(() -> {
            List<ScheduleCache> cached = app.getSyncRepository().readSchedules(requestedStaffId);
            app.runOnMain(() -> renderSlotsIfCurrent(requestVersion, date, cached));
        });
        if (!NetworkUtils.isOnline(this)) {
            refreshSyncBanner();
            return;
        }
        app.getRepository().schedules(requestedStaffId,
                new AppRepository.RepoCallback<List<ScheduleDto>>() {
                    @Override
                    public void onSuccess(List<ScheduleDto> data) {
                        List<ScheduleDto> fresh = data != null ? data : Collections.emptyList();
                        app.runAsync(() -> {
                            app.getSyncRepository().replaceScheduleCache(requestedStaffId, fresh);
                            List<ScheduleCache> cached = app.getSyncRepository()
                                    .readSchedules(requestedStaffId);
                            app.runOnMain(() -> renderSlotsIfCurrent(requestVersion, date, cached));
                        });
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                });
    }

    private void renderSlotsIfCurrent(int requestVersion, String date, List<ScheduleCache> cached) {
        if (requestVersion != slotsRequestVersion || !date.equals(text(dateInput))) {
            return;
        }
        renderSlots(forDate(toDtos(cached), date, staffId));
    }

    private List<ScheduleDto> toDtos(List<ScheduleCache> rows) {
        List<ScheduleDto> result = new java.util.ArrayList<>();
        if (rows == null) {
            return result;
        }
        for (ScheduleCache row : rows) {
            ScheduleDto dto = new ScheduleDto();
            dto.id = row.id;
            dto.doctorId = row.doctorId;
            dto.doctorName = row.doctorName;
            dto.startAt = row.startAt;
            dto.endAt = row.endAt;
            dto.status = row.status;
            dto.updatedAt = row.updatedAt;
            result.add(dto);
        }
        return result;
    }

    private List<ScheduleDto> forDate(List<ScheduleDto> slots, String date, long requestedStaffId) {
        List<ScheduleDto> result = new java.util.ArrayList<>();
        for (ScheduleDto slot : slots) {
            if (slot != null && slot.doctorId == requestedStaffId
                    && date.equals(Formats.inputDate(slot.startAt))
                    && (role != Role.PACIENTE || isAvailable(slot))) {
                result.add(slot);
            }
        }
        return result;
    }

    private void renderSlots(List<ScheduleDto> slots) {
        if (selectedSlot != null) {
            selectedSlot = matchingAvailableSlot(slots, selectedSlot);
        }
        scheduleContainer.removeAllViews();
        if (slots.isEmpty()) {
            addEmpty(scheduleContainer, role == Role.PACIENTE
                    ? "No hay horarios disponibles para esa fecha."
                    : "No hay horarios publicados para esa fecha. Puedes ingresar otra hora.");
            return;
        }
        for (ScheduleDto slot : slots) {
            View row = getLayoutInflater().inflate(R.layout.item_schedule_slot,
                    scheduleContainer, false);
            styleAsCard(row);
            ((TextView) row.findViewById(R.id.slot_date)).setText(Formats.shortDate(slot.startAt));
            ((TextView) row.findViewById(R.id.slot_time)).setText(
                    Formats.time(slot.startAt) + " - " + Formats.time(slot.endAt));
            TextView badge = row.findViewById(R.id.slot_status);
            boolean available = isAvailable(slot);
            if (available) {
                badge.setText("Disponible");
                badge.setBackgroundResource(R.drawable.bg_badge_success);
                badge.setTextColor(getColor(R.color.on_success_container));
            } else {
                Statuses.applySchedule(badge, slot.status);
            }
            row.findViewById(R.id.slot_delete).setVisibility(View.GONE);
            if (available) {
                row.setOnClickListener(v -> {
                    dateInput.setText(Formats.inputDate(slot.startAt));
                    if (role != Role.PACIENTE) {
                        timeInput.setText(Formats.inputTime(slot.startAt));
                    }
                    selectedSlot = slot;
                    UiUtils.toast(RescheduleActivity.this, "Horario seleccionado");
                });
            } else {
                row.setClickable(false);
                row.setFocusable(false);
            }
            scheduleContainer.addView(row);
        }
    }

    private ScheduleDto matchingAvailableSlot(List<ScheduleDto> slots, ScheduleDto selected) {
        for (ScheduleDto slot : slots) {
            if (slot.id == selected.id && slot.startAt == selected.startAt && isAvailable(slot)) {
                return slot;
            }
        }
        return null;
    }

    private boolean isAvailable(ScheduleDto slot) {
        return slot != null && slot.status != null
                && "DISPONIBLE".equalsIgnoreCase(slot.status.trim());
    }

    private void submit() {
        if (role == null) {
            UiUtils.toast(this, "Espera mientras se carga tu perfil");
            return;
        }
        if (appointmentId <= 0L || staffId <= 0L) {
            UiUtils.toast(this, "No se identificó la cita");
            return;
        }
        final long newAt;
        if (role == Role.PACIENTE) {
            if (!hasValidSelectedSlot()) {
                UiUtils.toast(this, "Selecciona un horario disponible");
                return;
            }
            newAt = selectedSlot.startAt;
        } else {
            if (isEmpty(text(timeInput))) {
                UiUtils.toast(this, "Selecciona un horario o ingresa una hora");
                return;
            }
            newAt = Formats.parseDateTime(text(dateInput), text(timeInput));
        }
        if (newAt <= 0L || newAt <= System.currentTimeMillis()) {
            UiUtils.toast(this, "La nueva fecha y hora deben ser futuras");
            return;
        }
        final String newReason = isEmpty(text(reasonInput)) ? reason : text(reasonInput);

        app.runAsync(() -> {
            // Un horario ocupado por otra cita vigente no puede elegirse:
            // sólo bloquea la misma profesional o el mismo paciente a la misma hora.
            for (AppointmentCache other : app.getDatabase().appointmentDao()
                    .list(null, null, newAt, newAt)) {
                boolean active = !"CANCELADA".equalsIgnoreCase(value(other.status));
                boolean sameProfessional = other.staffId == staffId;
                boolean samePatient = other.patientId == patientId;
                if (other.id != appointmentId && active && (sameProfessional || samePatient)) {
                    app.runOnMain(() -> UiUtils.toast(
                            RescheduleActivity.this, "Ese horario ya está ocupado"));
                    return;
                }
            }

            if (appointmentId < 0L) {
                // La cita aún no se ha enviado: se recrea la operación con la nueva hora.
                app.getDatabase().syncOperationDao().deleteAppointmentCreate(userId, appointmentId);
                app.getDatabase().appointmentDao().deleteById(appointmentId);
                AppointmentCache pending = new AppointmentCache();
                pending.id = app.getSyncRepository().nextLocalAppointmentId();
                pending.patientId = patientId;
                pending.staffId = staffId;
                pending.scheduledAt = newAt;
                pending.patientName = patientName.isEmpty() ? "Paciente" : patientName;
                pending.staffName = staffName.isEmpty() ? "Doctor" : staffName;
                pending.reason = newReason;
                pending.status = "PENDIENTE";
                pending.cachedAt = System.currentTimeMillis();
                app.getDatabase().appointmentDao().insert(pending);
                app.getSyncRepository().enqueueAppointment(userId,
                        new AppointmentCreateRequest(patientId, staffId, newAt,
                                newReason, null, "PENDIENTE"), pending.id);
            } else {
                AppointmentCache row = app.getDatabase().appointmentDao().findById(appointmentId);
                if (row == null) {
                    row = new AppointmentCache();
                    row.id = appointmentId;
                    row.patientId = patientId;
                    row.staffId = staffId;
                    row.patientName = patientName;
                    row.staffName = staffName;
                }
                row.scheduledAt = newAt;
                row.reason = newReason;
                row.cachedAt = System.currentTimeMillis();
                app.getDatabase().appointmentDao().insert(row);
                app.getSyncRepository().enqueueAppointmentReschedule(userId, appointmentId,
                        new AppointmentRescheduleRequest(newAt, newReason));
            }

            app.getSyncRepository().markSlotOccupied(staffId, newAt);
            if (oldAt != newAt) {
                app.getSyncRepository().releaseSlotIfFree(staffId, oldAt);
            }
            app.scheduleSync();
            app.runOnMain(() -> {
                UiUtils.toast(this, "Cita reagendada. Se sincronizará automáticamente.");
                refreshSyncBanner();
                finish();
            });
        });
    }

    private boolean hasValidSelectedSlot() {
        return selectedSlot != null && selectedSlot.startAt > 0L && isAvailable(selectedSlot)
                && selectedSlot.doctorId == staffId
                && text(dateInput).equals(Formats.inputDate(selectedSlot.startAt));
    }

    private void addEmpty(LinearLayout container, String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(getColor(R.color.on_surface_variant));
        empty.setTextSize(13f);
        empty.setPadding(0, UiUtils.dp(this, 12), 0, UiUtils.dp(this, 12));
        container.addView(empty);
    }

    private String text(EditText input) {
        return input.getText().toString().trim();
    }

    private String value(String text) {
        return text == null ? "" : text;
    }

    private boolean isEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }
}
