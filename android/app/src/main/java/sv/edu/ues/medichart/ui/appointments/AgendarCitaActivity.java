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
import java.util.function.Consumer;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.AppointmentCache;
import sv.edu.ues.medichart.data.local.entity.ScheduleCache;
import sv.edu.ues.medichart.data.local.entity.UserCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AppointmentCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.DateTimePickers;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

/** Alta de citas con búsqueda de personas y selección de un horario publicado. */
public class AgendarCitaActivity extends BaseAuthenticatedActivity {

    private Role role;
    private long patientId;
    private long staffId;
    private long doctorId;
    private String patientName = "";
    private String doctorName = "";
    private EditText dateInput;
    private EditText timeInput;
    private EditText reasonInput;
    private View timeLayout;
    private View timeSpacer;
    private LinearLayout scheduleContainer;
    private TextView selectionLabel;
    private TextView doctorSelectionLabel;
    private MaterialButton submitButton;
    private ScheduleDto selectedSlot;
    private int slotsRequestVersion;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_agendar_cita);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Agendar cita");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        dateInput = findViewById(R.id.input_date);
        timeInput = findViewById(R.id.input_time);
        DateTimePickers.attachDate(this, dateInput);
        DateTimePickers.attachTime(this, timeInput);
        reasonInput = findViewById(R.id.input_reason);
        timeLayout = findViewById(R.id.time_layout);
        timeSpacer = findViewById(R.id.time_spacer);
        scheduleContainer = findViewById(R.id.schedule_container);
        selectionLabel = findViewById(R.id.selection_label);
        doctorSelectionLabel = findViewById(R.id.doctor_selection_label);
        submitButton = findViewById(R.id.btn_submit);

        long suggested = Formats.atDay(1, 9, 0);
        dateInput.setText(Formats.inputDate(suggested));
        timeInput.setText("");
        timeLayout.setVisibility(View.GONE);
        findViewById(R.id.btn_custom_time).setVisibility(View.GONE);

        findViewById(R.id.btn_view_slots).setOnClickListener(v -> {
            if (role == null) {
                UiUtils.toast(this, "Espera mientras se carga tu perfil");
                return;
            }
            if (isEmpty(text(dateInput))) {
                UiUtils.toast(this, "Selecciona primero la fecha de la cita");
                return;
            }
            selectedSlot = null;
            timeInput.setText("");
            boolean manualTime = role != Role.PACIENTE;
            timeLayout.setVisibility(manualTime ? View.VISIBLE : View.GONE);
            timeSpacer.setVisibility(manualTime ? View.GONE : View.VISIBLE);
            findViewById(R.id.btn_custom_time).setVisibility(
                    manualTime ? View.VISIBLE : View.GONE);
            loadSlots();
        });
        findViewById(R.id.btn_custom_time).setOnClickListener(v ->
                DateTimePickers.showTime(this, timeInput));
        submitButton.setOnClickListener(v -> submit());

        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        role = Role.from(current.role);
        if (role == Role.LABORATORIO) {
            UiUtils.toast(this, "El rol de laboratorio no puede agendar citas");
            finish();
            return;
        }
        if (role == Role.PACIENTE) {
            patientId = current.id;
            patientName = value(current.fullName);
            selectedSlot = null;
            timeInput.setText("");
            timeLayout.setVisibility(View.GONE);
            timeSpacer.setVisibility(View.VISIBLE);
            findViewById(R.id.btn_custom_time).setVisibility(View.GONE);
            ((TextView) findViewById(R.id.search_hint)).setText("Paso 1: elige al doctor");
            selectionLabel.setText("Paciente: tú mismo");
            selectionLabel.setVisibility(View.VISIBLE);
            findViewById(R.id.btn_search).setOnClickListener(v -> {
                String query = text((EditText) findViewById(R.id.input_search));
                search(query, true, this::selectDoctor);
            });
            return;
        }

        staffId = current.id;
        if (role == Role.DOCTOR) {
            // El doctor agenda a un paciente; él queda fijo como personal que atiende.
            patientId = 0L;
            doctorId = current.id;
            doctorName = value(current.fullName);
            ((TextView) findViewById(R.id.search_hint)).setText("Paso 1: elige al paciente");
            findViewById(R.id.btn_search).setOnClickListener(v -> {
                String query = text((EditText) findViewById(R.id.input_search));
                search(query, false, this::selectPatient);
            });
            findViewById(R.id.doctor_search_card).setVisibility(View.GONE);
            selectionLabel.setText("Doctor: tú · Paciente: sin seleccionar");
            selectionLabel.setVisibility(View.VISIBLE);
            doctorSelectionLabel.setText("Doctor: tú");
            doctorSelectionLabel.setVisibility(View.VISIBLE);
            return;
        }

        // Enfermería: primero el paciente y después el doctor que atenderá la cita.
        ((TextView) findViewById(R.id.search_hint)).setText("Paso 1: elige al paciente");
        findViewById(R.id.btn_search).setOnClickListener(v -> {
            String query = text((EditText) findViewById(R.id.input_search));
            search(query, false, this::selectPatient);
        });
        findViewById(R.id.btn_doctor_search).setOnClickListener(v -> {
            String query = text((EditText) findViewById(R.id.input_doctor_search));
            search(query, true, this::selectDoctor);
        });
    }

    private void search(String query, boolean doctors, Consumer<UserSummaryDto> onSelect) {
        LinearLayout container = (doctors && role == Role.ENFERMERO)
                ? findViewById(R.id.doctor_results)
                : findViewById(R.id.search_results);
        String category = doctors ? "DOCTOR" : "PATIENT";

        // 1) Resultado local inmediato; funciona también sin conexión.
        app.runAsync(() -> {
            List<UserCache> cached = app.getSyncRepository().searchUsers(query, category);
            app.runOnMain(() -> renderCachedUsers(container, cached, onSelect));
        });

        if (!NetworkUtils.isOnline(this)) {
            refreshSyncBanner();
            return;
        }
        AppRepository.RepoCallback<List<UserSummaryDto>> callback =
                new AppRepository.RepoCallback<List<UserSummaryDto>>() {
                    @Override
                    public void onSuccess(List<UserSummaryDto> data) {
                        List<UserSummaryDto> found = data != null ? data : Collections.emptyList();
                        app.runAsync(() -> {
                            app.getSyncRepository().replaceUserCatalog(category, found);
                            app.runOnMain(() -> renderUsers(container, found, onSelect));
                        });
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                };
        if (doctors) {
            app.getRepository().doctors(query, callback);
        } else {
            app.getRepository().patients(query, callback);
        }
    }

    private void renderCachedUsers(LinearLayout container, List<UserCache> users,
                                   Consumer<UserSummaryDto> onSelect) {
        List<UserSummaryDto> converted = new java.util.ArrayList<>();
        for (UserCache row : users != null ? users : Collections.<UserCache>emptyList()) {
            UserSummaryDto dto = new UserSummaryDto();
            dto.id = row.id;
            dto.fullName = row.fullName;
            dto.email = row.email;
            dto.phone = row.phone;
            dto.code = row.code;
            dto.role = row.role;
            dto.specialty = row.specialty;
            dto.institution = row.institution;
            dto.address = row.address;
            dto.services = row.services;
            converted.add(dto);
        }
        renderUsers(container, converted, onSelect);
    }

    private void renderUsers(LinearLayout container, List<UserSummaryDto> users,
                             Consumer<UserSummaryDto> onSelect) {
        container.removeAllViews();
        if (users.isEmpty()) {
            addEmpty(container, "No se encontraron resultados.");
            return;
        }
        for (UserSummaryDto person : users) {
            View row = getLayoutInflater().inflate(R.layout.item_user_summary, container, false);
            styleAsCard(row);
            ((TextView) row.findViewById(R.id.user_name)).setText(value(person.fullName));
            ((TextView) row.findViewById(R.id.user_detail)).setText(personDetail(person));
            row.setOnClickListener(v -> onSelect.accept(person));
            container.addView(row);
        }
    }

    private String personDetail(UserSummaryDto person) {
        StringBuilder detail = new StringBuilder();
        if (!isEmpty(person.specialty)) {
            detail.append(person.specialty);
        }
        if (!isEmpty(person.institution)) {
            if (detail.length() > 0) {
                detail.append(" · ");
            }
            detail.append(person.institution);
        }
        if (detail.length() == 0 && !isEmpty(person.email)) {
            detail.append(person.email);
        }
        return detail.length() > 0 ? detail.toString() : value(person.role);
    }

    private void selectPatient(UserSummaryDto patient) {
        patientId = patient.id;
        patientName = value(patient.fullName);
        selectionLabel.setText(role == Role.DOCTOR
                ? "Paciente seleccionado: " + patientName + " · Doctor: tú"
                : "Paciente seleccionado: " + patientName);
        selectionLabel.setVisibility(View.VISIBLE);
        ((LinearLayout) findViewById(R.id.search_results)).removeAllViews();
        if (role == Role.ENFERMERO) {
            findViewById(R.id.doctor_search_card).setVisibility(View.VISIBLE);
        }
    }

    private void selectDoctor(UserSummaryDto doctor) {
        doctorId = doctor.id;
        doctorName = value(doctor.fullName);
        staffId = doctor.id;
        selectionLabel.setText("Doctor seleccionado: " + doctorName);
        selectionLabel.setVisibility(View.VISIBLE);
        if (role == Role.PACIENTE) {
            ((LinearLayout) findViewById(R.id.search_results)).removeAllViews();
        } else {
            ((LinearLayout) findViewById(R.id.doctor_results)).removeAllViews();
        }
        doctorSelectionLabel.setText("Doctor seleccionado: " + doctorName);
        doctorSelectionLabel.setVisibility(View.VISIBLE);
        selectedSlot = null;
        timeInput.setText("");
        slotsRequestVersion++;
        scheduleContainer.removeAllViews();
    }

    private void loadSlots() {
        if (doctorId <= 0L) {
            UiUtils.toast(this, "Selecciona un doctor primero");
            return;
        }
        final long requestedDoctorId = doctorId;
        final String date = text(dateInput);
        final int requestVersion = ++slotsRequestVersion;
        app.runAsync(() -> {
            List<ScheduleCache> cached = app.getSyncRepository().readSchedules(requestedDoctorId);
            app.runOnMain(() -> renderSlotsIfCurrent(
                    requestVersion, requestedDoctorId, date, cached));
        });
        if (!NetworkUtils.isOnline(this)) {
            refreshSyncBanner();
            return;
        }
        app.getRepository().schedules(requestedDoctorId,
                new AppRepository.RepoCallback<List<ScheduleDto>>() {
                    @Override
                    public void onSuccess(List<ScheduleDto> data) {
                        List<ScheduleDto> fresh = data != null ? data : Collections.emptyList();
                        app.runAsync(() -> {
                            app.getSyncRepository().replaceScheduleCache(requestedDoctorId, fresh);
                            List<ScheduleCache> cached = app.getSyncRepository()
                                    .readSchedules(requestedDoctorId);
                            app.runOnMain(() -> renderSlotsIfCurrent(
                                    requestVersion, requestedDoctorId, date, cached));
                        });
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                });
    }

    private void renderSlotsIfCurrent(int requestVersion, long requestedDoctorId, String date,
                                      List<ScheduleCache> cached) {
        if (requestVersion != slotsRequestVersion || requestedDoctorId != doctorId
                || !date.equals(text(dateInput))) {
            return;
        }
        renderSlots(forDate(toDtos(cached), date, requestedDoctorId));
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

    /** Sólo se muestran los bloques del doctor y la fecha elegidos. */
    private List<ScheduleDto> forDate(List<ScheduleDto> slots, String date, long requestedDoctorId) {
        List<ScheduleDto> result = new java.util.ArrayList<>();
        for (ScheduleDto slot : slots) {
            if (slot != null && slot.doctorId == requestedDoctorId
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
                    UiUtils.toast(AgendarCitaActivity.this, "Horario seleccionado");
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
        if (patientId <= 0L) {
            UiUtils.toast(this, "Selecciona un paciente");
            return;
        }
        if (doctorId <= 0L || staffId <= 0L) {
            UiUtils.toast(this, "Selecciona un doctor");
            return;
        }
        String reason = text(reasonInput);
        if (reason.isEmpty()) {
            UiUtils.toast(this, "Escribe el motivo de la cita");
            return;
        }
        final long scheduledAt;
        if (role == Role.PACIENTE) {
            if (!hasValidSelectedSlot()) {
                UiUtils.toast(this, "Selecciona un horario disponible");
                return;
            }
            scheduledAt = selectedSlot.startAt;
        } else {
            if (isEmpty(text(timeInput))) {
                UiUtils.toast(this, "Selecciona un horario o ingresa una hora");
                return;
            }
            scheduledAt = Formats.parseDateTime(text(dateInput), text(timeInput));
        }
        if (scheduledAt <= 0L) {
            UiUtils.toast(this, "La fecha o la hora no son válidas");
            return;
        }
        if (scheduledAt <= System.currentTimeMillis()) {
            UiUtils.toast(this, "La fecha y la hora deben ser futuras");
            return;
        }

        AppointmentCreateRequest request = new AppointmentCreateRequest(
                patientId, staffId, scheduledAt, reason, null, "PENDIENTE");
        submitButton.setEnabled(false);
        app.runAsync(() -> {
            if (app.getDatabase().appointmentDao().countActiveAt(staffId, scheduledAt) > 0
                    || app.getDatabase().appointmentDao()
                    .countActiveForPatientAt(patientId, scheduledAt) > 0) {
                app.runOnMain(() -> {
                    submitButton.setEnabled(true);
                    UiUtils.toast(AgendarCitaActivity.this, "Ese horario ya está ocupado");
                });
                return;
            }

            AppointmentCache pending = new AppointmentCache();
            pending.id = app.getSyncRepository().nextLocalAppointmentId();
            pending.patientId = patientId;
            pending.staffId = staffId;
            pending.scheduledAt = scheduledAt;
            pending.patientName = patientName.isEmpty() ? "Paciente" : patientName;
            pending.staffName = doctorName.isEmpty() ? "Doctor" : doctorName;
            pending.reason = reason;
            pending.status = "PENDIENTE";
            pending.cachedAt = System.currentTimeMillis();

            app.getDatabase().appointmentDao().insert(pending);
            app.getSyncRepository().markSlotOccupied(staffId, scheduledAt);
            app.getSyncRepository().enqueueAppointment(userId, request, pending.id);
            app.scheduleSync();

            app.runOnMain(() -> {
                UiUtils.toast(AgendarCitaActivity.this,
                        "Cita guardada. Se sincronizará automáticamente.");
                refreshSyncBanner();
                finish();
            });
        });
    }

    private boolean hasValidSelectedSlot() {
        return selectedSlot != null && selectedSlot.startAt > 0L && isAvailable(selectedSlot)
                && selectedSlot.doctorId == doctorId && selectedSlot.doctorId == staffId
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
