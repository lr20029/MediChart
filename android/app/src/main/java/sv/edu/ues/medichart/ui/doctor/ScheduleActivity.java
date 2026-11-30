package sv.edu.ues.medichart.ui.doctor;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.ScheduleCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.ScheduleCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.DateTimePickers;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

/** Gestión de bloques horarios publicados por el doctor, disponible sin conexión. */
public class ScheduleActivity extends BaseAuthenticatedActivity {

    private LinearLayout scheduleContainer;
    private EditText dateInput;
    private EditText startInput;
    private EditText endInput;
    private MaterialButton createButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_schedule);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Mis horarios");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        scheduleContainer = findViewById(R.id.schedule_container);
        dateInput = findViewById(R.id.input_date);
        startInput = findViewById(R.id.input_start);
        endInput = findViewById(R.id.input_end);
        DateTimePickers.attachDate(this, dateInput);
        DateTimePickers.attachTime(this, startInput);
        DateTimePickers.attachTime(this, endInput);
        createButton = findViewById(R.id.btn_create);
        createButton.setOnClickListener(v -> createSlot());

        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        if (Role.from(current.role) != Role.DOCTOR) {
            UiUtils.toast(this, "Sólo los doctores pueden publicar horarios");
            finish();
            return;
        }
        loadSlots();
    }

    private void loadSlots() {
        if (user == null) {
            return;
        }
        // 1) Lectura local inmediata.
        app.runAsync(() -> {
            List<ScheduleCache> cached = app.getSyncRepository().readSchedules(user.id);
            app.runOnMain(() -> render(toDtos(cached)));
        });

        // 2) Refresco online cuando hay red.
        if (!NetworkUtils.isOnline(this)) {
            refreshSyncBanner();
            return;
        }
        app.getRepository().schedules(user.id,
                new AppRepository.RepoCallback<List<ScheduleDto>>() {
                    @Override
                    public void onSuccess(List<ScheduleDto> data) {
                        List<ScheduleDto> fresh = data != null ? data : Collections.emptyList();
                        app.runAsync(() -> {
                            app.getSyncRepository().replaceScheduleCache(user.id, fresh);
                            List<ScheduleCache> cached = app.getSyncRepository().readSchedules(user.id);
                            app.runOnMain(() -> render(toDtos(cached)));
                        });
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                });
    }

    private List<ScheduleDto> toDtos(List<ScheduleCache> rows) {
        List<ScheduleDto> result = new ArrayList<>();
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

    private void render(List<ScheduleDto> slots) {
        scheduleContainer.removeAllViews();
        if (slots.isEmpty()) {
            addEmpty("Aún no publicaste horarios disponibles.");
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
            boolean pending = slot.id < 0L;
            if (pending) {
                badge.setText("Pendiente");
                badge.setBackgroundResource(R.drawable.bg_badge_warning);
                badge.setTextColor(getColor(R.color.on_warning_container));
            } else if (slot.status == null || slot.status.trim().isEmpty()) {
                badge.setText("Disponible");
                badge.setBackgroundResource(R.drawable.bg_badge_success);
                badge.setTextColor(getColor(R.color.on_success_container));
            } else {
                Statuses.applySchedule(badge, slot.status);
            }
            View delete = row.findViewById(R.id.slot_delete);
            delete.setVisibility(pending ? View.GONE : View.VISIBLE);
            if (!pending) {
                delete.setOnClickListener(v -> deleteSlot(slot));
            }
            scheduleContainer.addView(row);
        }
    }

    private void deleteSlot(final ScheduleDto slot) {
        app.runAsync(() -> {
            app.getDatabase().scheduleDao().deleteById(slot.id);
            app.getSyncRepository().enqueueScheduleDelete(userId, slot.id, slot.updatedAt);
            app.scheduleSync();
            app.runOnMain(() -> {
                UiUtils.toast(this, "Horario eliminado. Se sincronizará automáticamente.");
                loadSlots();
                refreshSyncBanner();
            });
        });
    }

    private void createSlot() {
        long start = Formats.parseDateTime(text(dateInput), text(startInput));
        long end = Formats.parseDateTime(text(dateInput), text(endInput));
        if (start <= 0L || end <= 0L || end <= start) {
            UiUtils.toast(this, "Revisa la fecha y el rango de horas");
            return;
        }
        if (start <= System.currentTimeMillis()) {
            UiUtils.toast(this, "La fecha y la hora deben ser futuras");
            return;
        }

        createButton.setEnabled(false);
        app.runAsync(() -> {
            ScheduleCreateRequest request = new ScheduleCreateRequest(user.id, start, end);
            ScheduleCache pending = new ScheduleCache();
            pending.id = app.getSyncRepository().nextLocalScheduleId();
            pending.doctorId = user.id;
            pending.doctorName = user.fullName;
            pending.startAt = start;
            pending.endAt = end;
            pending.status = "DISPONIBLE";
            pending.updatedAt = 0L;
            pending.cachedAt = System.currentTimeMillis();

            app.getDatabase().scheduleDao().insert(pending);
            app.getSyncRepository().enqueueSchedule(userId, request, pending.id);
            app.scheduleSync();

            app.runOnMain(() -> {
                createButton.setEnabled(true);
                dateInput.setText("");
                startInput.setText("");
                endInput.setText("");
                UiUtils.toast(this, "Horario guardado. Se sincronizará automáticamente.");
                loadSlots();
                refreshSyncBanner();
            });
        });
    }

    private void addEmpty(String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(getColor(R.color.on_surface_variant));
        empty.setTextSize(13f);
        empty.setPadding(0, UiUtils.dp(this, 12), 0, UiUtils.dp(this, 12));
        scheduleContainer.addView(empty);
    }

    private String text(EditText input) {
        return input.getText().toString().trim();
    }
}
