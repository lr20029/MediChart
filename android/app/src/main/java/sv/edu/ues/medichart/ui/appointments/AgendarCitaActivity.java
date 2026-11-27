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
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.AppointmentCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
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
    private EditText placeInput;
    private LinearLayout scheduleContainer;
    private TextView selectionLabel;
    private TextView doctorSelectionLabel;
    private MaterialButton submitButton;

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
        reasonInput = findViewById(R.id.input_reason);
        placeInput = findViewById(R.id.input_place);
        scheduleContainer = findViewById(R.id.schedule_container);
        selectionLabel = findViewById(R.id.selection_label);
        doctorSelectionLabel = findViewById(R.id.doctor_selection_label);
        submitButton = findViewById(R.id.btn_submit);

        long suggested = Formats.atDay(1, 9, 0);
        dateInput.setText(Formats.inputDate(suggested));
        timeInput.setText(Formats.inputTime(suggested));

        findViewById(R.id.btn_view_slots).setOnClickListener(v -> loadSlots());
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
            patientId = current.id;
            patientName = value(current.fullName);
            doctorId = current.id;
            doctorName = patientName;
            findViewById(R.id.search_card).setVisibility(View.GONE);
            selectionLabel.setText("Paciente: tú mismo · Doctor: tú");
            selectionLabel.setVisibility(View.VISIBLE);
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
        AppRepository.RepoCallback<List<UserSummaryDto>> callback =
                new AppRepository.RepoCallback<List<UserSummaryDto>>() {
                    @Override
                    public void onSuccess(List<UserSummaryDto> data) {
                        renderUsers(container, data != null ? data : Collections.emptyList(), onSelect);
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
        selectionLabel.setText("Paciente seleccionado: " + patientName);
        selectionLabel.setVisibility(View.VISIBLE);
        ((LinearLayout) findViewById(R.id.search_results)).removeAllViews();
        findViewById(R.id.doctor_search_card).setVisibility(View.VISIBLE);
    }

    private void selectDoctor(UserSummaryDto doctor) {
        doctorId = doctor.id;
        doctorName = value(doctor.fullName);
        if (role == Role.PACIENTE) {
            staffId = doctor.id;
            ((LinearLayout) findViewById(R.id.search_results)).removeAllViews();
            doctorSelectionLabel.setText("Doctor seleccionado: " + doctorName);
            doctorSelectionLabel.setVisibility(View.VISIBLE);
        } else {
            ((LinearLayout) findViewById(R.id.doctor_results)).removeAllViews();
            doctorSelectionLabel.setText("Doctor seleccionado: " + doctorName);
            doctorSelectionLabel.setVisibility(View.VISIBLE);
        }
        scheduleContainer.removeAllViews();
    }

    private void loadSlots() {
        if (doctorId <= 0L) {
            UiUtils.toast(this, "Selecciona un doctor primero");
            return;
        }
        app.getRepository().schedules(doctorId,
                new AppRepository.RepoCallback<List<ScheduleDto>>() {
                    @Override
                    public void onSuccess(List<ScheduleDto> data) {
                        renderSlots(data != null ? data : Collections.emptyList());
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                });
    }

    private void renderSlots(List<ScheduleDto> slots) {
        scheduleContainer.removeAllViews();
        if (slots.isEmpty()) {
            addEmpty(scheduleContainer, "El doctor aún no publicó horarios.");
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
            if (isEmpty(slot.status)) {
                badge.setText("Disponible");
                badge.setBackgroundResource(R.drawable.bg_badge_success);
                badge.setTextColor(getColor(R.color.on_success_container));
            } else {
                Statuses.applySchedule(badge, slot.status);
            }
            row.findViewById(R.id.slot_delete).setVisibility(View.GONE);
            row.setOnClickListener(v -> {
                dateInput.setText(Formats.inputDate(slot.startAt));
                timeInput.setText(Formats.inputTime(slot.startAt));
                UiUtils.toast(AgendarCitaActivity.this, "Horario seleccionado");
            });
            scheduleContainer.addView(row);
        }
    }

    private void submit() {
        if (patientId <= 0L) {
            UiUtils.toast(this, "Selecciona un paciente");
            return;
        }
        if (doctorId <= 0L || staffId <= 0L) {
            UiUtils.toast(this, "Selecciona un doctor");
            return;
        }
        String reason = text(reasonInput);
        String place = text(placeInput);
        if (reason.isEmpty() || place.isEmpty()) {
            UiUtils.toast(this, "Escribe el motivo y el lugar de la cita");
            return;
        }
        long scheduledAt = Formats.parseDateTime(text(dateInput), text(timeInput));
        if (scheduledAt <= 0L) {
            UiUtils.toast(this, "La fecha o la hora no son válidas");
            return;
        }
        if (scheduledAt <= System.currentTimeMillis()) {
            UiUtils.toast(this, "La fecha y la hora deben ser futuras");
            return;
        }

        AppointmentCreateRequest request = new AppointmentCreateRequest(
                patientId, staffId, scheduledAt, reason, place, "PENDIENTE");
        submitButton.setEnabled(false);
        app.runAsync(() -> {
            AppointmentCache pending = new AppointmentCache();
            pending.id = app.getSyncRepository().nextLocalAppointmentId();
            pending.patientId = patientId;
            pending.staffId = staffId;
            pending.scheduledAt = scheduledAt;
            pending.patientName = patientName.isEmpty() ? "Paciente" : patientName;
            pending.staffName = doctorName.isEmpty() ? "Doctor" : doctorName;
            pending.reason = reason;
            pending.place = place;
            pending.status = "PENDIENTE";
            pending.cachedAt = System.currentTimeMillis();

            app.getDatabase().appointmentDao().insert(pending);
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
