package sv.edu.ues.medichart.ui.lab;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.LabOrderCache;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.LabAuthorizeRequest;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;

/** Autoriza (o retira) el laboratorio que elaborará una orden. */
public class SelectLabActivity extends BaseAuthenticatedActivity {

    private static final String PREFS_LABS = "medichart_labs_cache";
    private static final String KEY_LABS = "labs_json";
    private static final Type LAB_LIST_TYPE = new TypeToken<List<UserSummaryDto>>() { }.getType();

    private long orderId;
    private long expectedVersion;
    private String currentLab = "";
    private LinearLayout labContainer;
    private SharedPreferences labsPreferences;
    private final Gson gson = new Gson();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_select_lab);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Elegir laboratorio");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        orderId = getIntent().getLongExtra(Router.EXTRA_ORDER_ID, 0L);
        expectedVersion = getIntent().getLongExtra(Router.EXTRA_ORDER_UPDATED_AT, 0L);
        currentLab = getIntent().getStringExtra(Router.EXTRA_LAB_NAME);
        labContainer = findViewById(R.id.lab_container);
        labsPreferences = getSharedPreferences(PREFS_LABS, Context.MODE_PRIVATE);

        app.runAsync(() -> {
            LabOrderCache cached = app.getDatabase().labOrderDao().findById(orderId);
            final boolean assigned = cached != null && cached.authorized
                    && cached.labName != null && !cached.labName.trim().isEmpty();
            app.runOnMain(() -> {
                if (isFinishing()) {
                    return;
                }
                ((TextView) findViewById(R.id.current_lab)).setText(assigned
                        ? "Laboratorio autorizado: " + cached.labName
                        + ". No se puede revocar ni cambiar."
                        : currentLab == null || currentLab.trim().isEmpty()
                                ? "No hay un laboratorio autorizado actualmente."
                                : "Laboratorio actual: " + currentLab);
                View remove = findViewById(R.id.btn_remove_auth);
                remove.setVisibility(assigned ? View.GONE : View.VISIBLE);
                if (!assigned && currentLab != null && !currentLab.trim().isEmpty()) {
                    remove.setOnClickListener(v -> authorize(currentLab, false));
                }
                loadLabs(assigned);
            });
        });
    }

    private void loadLabs(final boolean assigned) {
        // La lista vista antes permite autorizar laboratorio incluso sin red.
        List<UserSummaryDto> cached = readCachedLabs();
        if (!cached.isEmpty()) {
            render(cached, assigned);
        }
        if (!NetworkUtils.isOnline(this)) {
            if (cached.isEmpty()) {
                addEmpty("Sin conexión y aún no hay laboratorios guardados en este dispositivo.");
            }
            refreshSyncBanner();
            return;
        }
        app.getRepository().labs(new AppRepository.RepoCallback<List<UserSummaryDto>>() {
            @Override
            public void onSuccess(List<UserSummaryDto> data) {
                List<UserSummaryDto> fresh = data != null ? data : Collections.emptyList();
                saveCachedLabs(fresh);
                render(fresh, assigned);
            }

            @Override
            public void onError(String message, int code) {
                if (cached.isEmpty()) {
                    handleApiError(message, code);
                }
            }
        });
    }

    private List<UserSummaryDto> readCachedLabs() {
        String json = labsPreferences.getString(KEY_LABS, null);
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<>();
        }
        try {
            List<UserSummaryDto> labs = gson.fromJson(json, LAB_LIST_TYPE);
            return labs == null ? new ArrayList<>() : labs;
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    private void saveCachedLabs(List<UserSummaryDto> labs) {
        labsPreferences.edit().putString(KEY_LABS, gson.toJson(labs)).apply();
    }

    private void render(List<UserSummaryDto> labs, final boolean assigned) {
        labContainer.removeAllViews();
        if (labs.isEmpty()) {
            addEmpty("No hay laboratorios registrados.");
            return;
        }
        for (UserSummaryDto lab : labs) {
            View row = getLayoutInflater().inflate(R.layout.item_user_summary, labContainer, false);
            styleAsCard(row);
            ((TextView) row.findViewById(R.id.user_name)).setText(
                    lab.fullName == null ? "Laboratorio" : lab.fullName);
            StringBuilder detail = new StringBuilder();
            if (lab.address != null && !lab.address.trim().isEmpty()) {
                detail.append(lab.address);
            }
            if (lab.email != null && !lab.email.trim().isEmpty()) {
                if (detail.length() > 0) {
                    detail.append(" · ");
                }
                detail.append(lab.email);
            }
            ((TextView) row.findViewById(R.id.user_detail)).setText(
                    detail.length() > 0 ? detail.toString() : "Laboratorio registrado");
            final String labName = lab.fullName;
            row.setOnClickListener(v -> {
                if (assigned) {
                    UiUtils.toast(this, "El laboratorio ya está asignado y no se puede cambiar");
                    return;
                }
                authorize(labName, true);
            });
            labContainer.addView(row);
        }
    }

    private void authorize(String labName, boolean authorized) {
        if (orderId <= 0L || labName == null || labName.trim().isEmpty()) {
            UiUtils.toast(this, "No se pudo identificar la orden o el laboratorio");
            return;
        }
        LabAuthorizeRequest request = new LabAuthorizeRequest(labName, authorized);
        app.runAsync(() -> {
            LabOrderCache cached = app.getDatabase().labOrderDao().findById(orderId);
            if (cached != null) {
                cached.labName = authorized ? labName : "";
                cached.authorized = authorized;
                cached.cachedAt = System.currentTimeMillis();
                app.getDatabase().labOrderDao().insert(cached);
            }
            app.getSyncRepository().enqueueLabAuthorize(
                    userId, orderId, request, expectedVersion);
            app.scheduleSync();
            app.runOnMain(() -> {
                UiUtils.toast(this, authorized
                        ? "Laboratorio autorizado. Se sincronizará automáticamente."
                        : "Autorización retirada. Se sincronizará automáticamente.");
                refreshSyncBanner();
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
        labContainer.addView(empty);
    }
}
