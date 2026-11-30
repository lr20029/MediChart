package sv.edu.ues.medichart.ui.lab;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.LabOrderCache;
import sv.edu.ues.medichart.data.local.entity.UserCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.LabOrderCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;

/** Solicitud de examen: el doctor elige paciente y la orden queda en la cola offline. */
public class CrearOrdenLabActivity extends BaseAuthenticatedActivity {

    private long patientId;
    private String patientName = "";
    private String doctorName = "";
    private EditText searchInput;
    private EditText examInput;
    private EditText noteInput;
    private TextView selectionLabel;
    private LinearLayout resultsContainer;
    private MaterialButton submitButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_crear_orden_lab);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Solicitar examen");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        searchInput = findViewById(R.id.input_search);
        examInput = findViewById(R.id.input_exam);
        noteInput = findViewById(R.id.input_note);
        selectionLabel = findViewById(R.id.selection_label);
        resultsContainer = findViewById(R.id.search_results);
        submitButton = findViewById(R.id.btn_submit);

        findViewById(R.id.btn_search).setOnClickListener(v -> search(text(searchInput)));
        submitButton.setOnClickListener(v -> submit());
        loadUser(this::bindUser);
    }

    private void bindUser(UserDto current) {
        if (Role.from(current.role) != Role.DOCTOR) {
            UiUtils.toast(this, "Solo los doctores pueden solicitar exámenes");
            finish();
            return;
        }
        doctorName = value(current.fullName);
        search("");
    }

    private void search(String query) {
        app.runAsync(() -> {
            List<UserCache> cached = app.getSyncRepository().searchUsers(query, "PATIENT");
            app.runOnMain(() -> renderCached(cached));
        });
        if (!NetworkUtils.isOnline(this)) {
            refreshSyncBanner();
            return;
        }
        app.getRepository().patients(query, new AppRepository.RepoCallback<List<UserSummaryDto>>() {
            @Override
            public void onSuccess(List<UserSummaryDto> data) {
                List<UserSummaryDto> found = data != null ? data : Collections.emptyList();
                app.runAsync(() -> {
                    app.getSyncRepository().replaceUserCatalog("PATIENT", found);
                    app.runOnMain(() -> renderUsers(found));
                });
            }

            @Override
            public void onError(String message, int code) {
                handleApiError(message, code);
            }
        });
    }

    private void renderCached(List<UserCache> users) {
        resultsContainer.removeAllViews();
        if (users == null || users.isEmpty()) {
            addEmpty("No se encontraron pacientes guardados.");
            return;
        }
        for (UserCache row : users) {
            View item = getLayoutInflater().inflate(R.layout.item_user_summary, resultsContainer, false);
            styleAsCard(item);
            ((TextView) item.findViewById(R.id.user_name)).setText(value(row.fullName));
            ((TextView) item.findViewById(R.id.user_detail)).setText(
                    isEmpty(row.email) ? value(row.code) : row.email);
            item.setOnClickListener(v -> {
                patientId = row.id;
                patientName = value(row.fullName);
                selectionLabel.setText("Paciente seleccionado: " + patientName);
                resultsContainer.removeAllViews();
            });
            resultsContainer.addView(item);
        }
    }

    private void renderUsers(List<UserSummaryDto> users) {
        resultsContainer.removeAllViews();
        if (users == null || users.isEmpty()) {
            addEmpty("No se encontraron pacientes.");
            return;
        }
        for (UserSummaryDto person : users) {
            View item = getLayoutInflater().inflate(R.layout.item_user_summary, resultsContainer, false);
            styleAsCard(item);
            ((TextView) item.findViewById(R.id.user_name)).setText(value(person.fullName));
            ((TextView) item.findViewById(R.id.user_detail)).setText(
                    isEmpty(person.email) ? value(person.code) : person.email);
            item.setOnClickListener(v -> {
                patientId = person.id;
                patientName = value(person.fullName);
                selectionLabel.setText("Paciente seleccionado: " + patientName);
                resultsContainer.removeAllViews();
            });
            resultsContainer.addView(item);
        }
    }

    private void submit() {
        if (patientId <= 0L) {
            UiUtils.toast(this, "Selecciona un paciente");
            return;
        }
        String exam = text(examInput);
        if (exam.isEmpty()) {
            UiUtils.toast(this, "Escribe el nombre del examen");
            return;
        }
        String note = text(noteInput);

        LabOrderCreateRequest request = new LabOrderCreateRequest();
        request.patientId = patientId;
        request.examName = exam;
        request.note = note.isEmpty() ? null : note;

        submitButton.setEnabled(false);
        app.runAsync(() -> {
            LabOrderCache pending = new LabOrderCache();
            pending.id = app.getSyncRepository().nextLocalLabOrderId();
            pending.patientId = patientId;
            pending.orderedById = userId;
            pending.patientName = patientName.isEmpty() ? "Paciente" : patientName;
            pending.examName = exam;
            pending.status = "PENDIENTE";
            pending.note = note;
            pending.orderedByName = doctorName.isEmpty() ? "Doctor" : doctorName;
            pending.authorized = false;
            pending.createdAt = System.currentTimeMillis();
            pending.updatedAt = pending.createdAt;
            pending.cachedAt = System.currentTimeMillis();

            app.getDatabase().labOrderDao().insert(pending);
            app.getSyncRepository().enqueueLabOrderCreate(userId, request, pending.id);
            app.scheduleSync();

            app.runOnMain(() -> {
                UiUtils.toast(this, "Examen solicitado. Se sincronizará automáticamente.");
                finish();
            });
        });
    }

    private void addEmpty(String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(getColor(R.color.on_surface_variant));
        empty.setTextSize(13f);
        empty.setPadding(0, UiUtils.dp(this, 12), 0, UiUtils.dp(this, 12));
        resultsContainer.addView(empty);
    }

    private String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private String value(String text) {
        return text == null ? "" : text;
    }

    private boolean isEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }
}
