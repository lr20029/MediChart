package sv.edu.ues.medichart.ui.lab;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.remote.dto.LabAuthorizeRequest;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;

/** Autoriza (o retira) el laboratorio que elaborará una orden. */
public class SelectLabActivity extends BaseAuthenticatedActivity {

    private long orderId;
    private String currentLab = "";
    private LinearLayout labContainer;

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
        currentLab = getIntent().getStringExtra(Router.EXTRA_LAB_NAME);
        labContainer = findViewById(R.id.lab_container);

        ((TextView) findViewById(R.id.current_lab)).setText(
                currentLab == null || currentLab.trim().isEmpty()
                        ? "No hay un laboratorio autorizado actualmente."
                        : "Laboratorio actual: " + currentLab);
        View remove = findViewById(R.id.btn_remove_auth);
        if (currentLab == null || currentLab.trim().isEmpty()) {
            remove.setVisibility(View.GONE);
        } else {
            remove.setVisibility(View.VISIBLE);
            remove.setOnClickListener(v -> authorize(currentLab, false));
        }

        loadLabs();
    }

    private void loadLabs() {
        app.getRepository().labs(new AppRepository.RepoCallback<List<UserSummaryDto>>() {
            @Override
            public void onSuccess(List<UserSummaryDto> data) {
                render(data != null ? data : Collections.emptyList());
            }

            @Override
            public void onError(String message, int code) {
                handleApiError(message, code);
            }
        });
    }

    private void render(List<UserSummaryDto> labs) {
        labContainer.removeAllViews();
        if (labs.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No hay laboratorios registrados.");
            empty.setTextColor(getColor(R.color.on_surface_variant));
            empty.setTextSize(13f);
            labContainer.addView(empty);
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
            row.setOnClickListener(v -> authorize(labName, true));
            labContainer.addView(row);
        }
    }

    private void authorize(String labName, boolean authorized) {
        if (orderId <= 0L || labName == null || labName.trim().isEmpty()) {
            UiUtils.toast(this, "No se pudo identificar la orden o el laboratorio");
            return;
        }
        app.getRepository().authorizeLab(orderId, new LabAuthorizeRequest(labName, authorized),
                new AppRepository.RepoCallback<LabOrderDto>() {
                    @Override
                    public void onSuccess(LabOrderDto data) {
                        UiUtils.toast(SelectLabActivity.this, authorized
                                ? "Laboratorio autorizado" : "Autorización retirada");
                        finish();
                    }

                    @Override
                    public void onError(String message, int code) {
                        handleApiError(message, code);
                    }
                });
    }
}
