package sv.edu.ues.medichart.ui.doctor;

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
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.ScheduleCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Statuses;
import sv.edu.ues.medichart.util.UiUtils;

/** Gestión de bloques horarios publicados por el doctor. */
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
        app.getRepository().schedules(user.id,
                new AppRepository.RepoCallback<List<ScheduleDto>>() {
                    @Override
                    public void onSuccess(List<ScheduleDto> data) {
                        render(data != null ? data : Collections.emptyList());
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                });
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
            if (slot.status == null || slot.status.trim().isEmpty()) {
                badge.setText("Disponible");
                badge.setBackgroundResource(R.drawable.bg_badge_success);
                badge.setTextColor(getColor(R.color.on_success_container));
            } else {
                Statuses.applySchedule(badge, slot.status);
            }
            row.findViewById(R.id.slot_delete).setVisibility(View.VISIBLE);
            row.findViewById(R.id.slot_delete).setOnClickListener(v -> deleteSlot(slot.id));
            scheduleContainer.addView(row);
        }
    }

    private void deleteSlot(final long slotId) {
        app.getRepository().deleteSchedule(slotId, new AppRepository.RepoCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                UiUtils.toast(ScheduleActivity.this, "Horario eliminado");
                loadSlots();
            }

            @Override
            public void onError(String message, int code) {
                handleApiError(message, code);
            }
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
        app.getRepository().createSchedule(new ScheduleCreateRequest(user.id, start, end),
                new AppRepository.RepoCallback<ScheduleDto>() {
                    @Override
                    public void onSuccess(ScheduleDto data) {
                        createButton.setEnabled(true);
                        UiUtils.toast(ScheduleActivity.this, "Horario publicado");
                        dateInput.setText("");
                        startInput.setText("");
                        endInput.setText("");
                        loadSlots();
                    }

                    @Override
                    public void onError(String message, int code) {
                        createButton.setEnabled(true);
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
        scheduleContainer.addView(empty);
    }

    private String text(EditText input) {
        return input.getText().toString().trim();
    }
}
