package sv.edu.ues.medichart.ui.sync;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;

import java.util.List;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.local.entity.SyncOperation;
import sv.edu.ues.medichart.data.sync.SyncRepository;
import sv.edu.ues.medichart.ui.common.BaseAuthenticatedActivity;
import sv.edu.ues.medichart.util.Formats;
import sv.edu.ues.medichart.util.Router;
import sv.edu.ues.medichart.util.UiUtils;

/** Lista de cambios que necesitan atención y permite reintentarlos o descartarlos. */
public class SyncStatusActivity extends BaseAuthenticatedActivity {

    private LinearLayout operationsContainer;
    private TextView lastSyncView;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!hasSession()) {
            return;
        }
        setContentView(R.layout.activity_sync_status);
        ((TextView) findViewById(R.id.toolbar_title)).setText("Sincronización");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        operationsContainer = findViewById(R.id.sync_operations_container);
        lastSyncView = findViewById(R.id.sync_last_sync);
        ((MaterialButton) findViewById(R.id.btn_sync_now)).setOnClickListener(v -> {
            app.scheduleSync();
            UiUtils.toast(this, "Sincronización en segundo plano iniciada");
        });
        loadOperations();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasSession()) {
            loadOperations();
        }
    }

    private void loadOperations() {
        app.runAsync(() -> {
            long lastSyncAt = app.getSyncRepository().getLastSyncAt();
            List<SyncOperation> operations = app.getSyncRepository().attentionOperations(userId);
            app.runOnMain(() -> {
                lastSyncView.setText(lastSyncAt > 0L
                        ? "Última sincronización: " + Formats.shortDate(lastSyncAt)
                                + " " + Formats.time(lastSyncAt)
                        : "Aún no se ha completado una sincronización.");
                render(operations);
            });
        });
    }

    private void render(List<SyncOperation> operations) {
        operationsContainer.removeAllViews();
        if (operations == null || operations.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No hay cambios pendientes de revisión.");
            empty.setTextColor(getColor(R.color.on_surface_variant));
            empty.setTextSize(13f);
            empty.setPadding(0, UiUtils.dp(this, 12), 0, UiUtils.dp(this, 12));
            operationsContainer.addView(empty);
            return;
        }
        for (SyncOperation op : operations) {
            View row = getLayoutInflater().inflate(R.layout.item_sync_operation,
                    operationsContainer, false);
            styleAsCard(row);
            ((TextView) row.findViewById(R.id.sync_op_title)).setText(
                    SyncRepository.operationLabel(op));
            ((TextView) row.findViewById(R.id.sync_op_error)).setText(
                    op.lastError == null || op.lastError.trim().isEmpty()
                            ? SyncOperation.STATUS_PENDING.equals(op.status)
                                    ? "Guardado en este dispositivo. Se enviará automáticamente."
                                    : "Sin detalles adicionales."
                            : op.lastError);

            TextView badge = row.findViewById(R.id.sync_op_status);
            badge.setText(statusLabel(op.status));
            badge.setBackgroundResource(backgroundFor(op.status));
            badge.setTextColor(getColor(colorFor(op.status)));

            MaterialButton retry = row.findViewById(R.id.btn_sync_retry);
            boolean conflict = SyncOperation.STATUS_CONFLICT.equals(op.status);
            retry.setText(conflict ? "Usar versión actual"
                    : SyncOperation.STATUS_NEEDS_AUTH.equals(op.status)
                            ? "Iniciar sesión" : "Reintentar");
            retry.setOnClickListener(v -> {
                if (SyncOperation.STATUS_NEEDS_AUTH.equals(op.status)) {
                    Router.openLogin(this, true);
                    return;
                }
                if (conflict) {
                    app.runAsync(() -> {
                        boolean resolved = app.getSyncRepository()
                                .refreshVersionAndRetry(op.id, userId);
                        app.runOnMain(() -> {
                            if (resolved) {
                                app.scheduleSync();
                                UiUtils.toast(this,
                                        "Versión actual cargada. Se reenviará tu cambio.");
                            } else {
                                UiUtils.toast(this,
                                        "No se pudo cargar la versión actual del servidor");
                            }
                            loadOperations();
                        });
                    });
                    return;
                }
                app.runAsync(() -> {
                    app.getSyncRepository().retryOperation(op.id, userId);
                    app.runOnMain(() -> {
                        app.scheduleSync();
                        UiUtils.toast(this, "Operación programada para reintentar");
                        loadOperations();
                    });
                });
            });
            row.findViewById(R.id.btn_sync_discard).setOnClickListener(v -> {
                app.runAsync(() -> {
                    app.getSyncRepository().discardOperation(op.id, userId);
                    app.runOnMain(() -> {
                        UiUtils.toast(this, "Operación descartada");
                        loadOperations();
                    });
                });
            });
            operationsContainer.addView(row);
        }
    }

    private static String statusLabel(String status) {
        if (SyncOperation.STATUS_CONFLICT.equals(status)) {
            return "Conflicto";
        }
        if (SyncOperation.STATUS_NEEDS_AUTH.equals(status)) {
            return "Sesión";
        }
        if (SyncOperation.STATUS_REJECTED.equals(status)) {
            return "Rechazado";
        }
        if (SyncOperation.STATUS_PENDING.equals(status)) {
            return "Pendiente";
        }
        return "Sin conexión";
    }

    private static int backgroundFor(String status) {
        if (SyncOperation.STATUS_CONFLICT.equals(status)
                || SyncOperation.STATUS_REJECTED.equals(status)) {
            return R.drawable.bg_badge_danger;
        }
        return R.drawable.bg_badge_warning;
    }

    private static int colorFor(String status) {
        if (SyncOperation.STATUS_CONFLICT.equals(status)
                || SyncOperation.STATUS_REJECTED.equals(status)) {
            return R.color.on_error_container;
        }
        return R.color.on_warning_container;
    }
}
