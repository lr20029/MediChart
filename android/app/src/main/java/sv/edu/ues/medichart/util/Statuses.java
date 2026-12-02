package sv.edu.ues.medichart.util;

import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.Locale;

import sv.edu.ues.medichart.R;

/** Traduce los estados internos a etiquetas y colores de la interfaz. */
public final class Statuses {

    private Statuses() {
    }

    public static String label(String status) {
        if (status == null) {
            return "";
        }
        switch (status.toUpperCase(Locale.ROOT)) {
            case "CONFIRMADA":
                return "Confirmada";
            case "PENDIENTE":
                return "Pendiente";
            case "FINALIZADA":
                return "Finalizada";
            case "COMPLETADA":
                return "Completada";
            case "CANCELADA":
                return "Cancelada";
            case "NO_ASISTIO":
                return "No asistió";
            case "EN_PROCESO":
                return "En proceso";
            case "MUESTRA_RECIBIDA":
                return "Muestra recibida";
            case "LISTO":
                return "Listo para subir";
            case "DISPONIBLE":
                return "Resultado disponible";
            default:
                return status;
        }
    }

    /** Etiqueta para horarios: "DISPONIBLE" significa hueco libre, no resultado de laboratorio. */
    public static String scheduleLabel(String status) {
        if (status != null && "DISPONIBLE".equalsIgnoreCase(status.trim())) {
            return "Disponible";
        }
        return label(status);
    }

    public static int background(String status) {
        switch (tone(status)) {
            case "success":
                return R.drawable.bg_badge_success;
            case "warning":
                return R.drawable.bg_badge_warning;
            case "info":
                return R.drawable.bg_badge_info;
            case "danger":
                return R.drawable.bg_badge_danger;
            default:
                return R.drawable.bg_badge_neutral;
        }
    }

    public static int textColor(String status) {
        switch (tone(status)) {
            case "success":
                return R.color.on_success_container;
            case "warning":
                return R.color.on_warning_container;
            case "info":
                return R.color.on_secondary_container;
            case "danger":
                return R.color.on_error_container;
            default:
                return R.color.on_surface_variant;
        }
    }

    public static String tone(String status) {
        if (status == null) {
            return "neutral";
        }
        switch (status.toUpperCase(Locale.ROOT)) {
            case "CONFIRMADA":
            case "LISTO":
            case "DISPONIBLE":
                return "success";
            case "PENDIENTE":
                return "warning";
            case "FINALIZADA":
            case "EN_PROCESO":
            case "MUESTRA_RECIBIDA":
                return "info";
            case "CANCELADA":
            case "NO_ASISTIO":
                return "danger";
            default:
                return "neutral";
        }
    }

    public static void apply(TextView view, String status) {
        view.setText(label(status));
        view.setBackgroundResource(background(status));
        view.setTextColor(ContextCompat.getColor(view.getContext(), textColor(status)));
    }

    public static void applySchedule(TextView view, String status) {
        view.setText(scheduleLabel(status));
        view.setBackgroundResource(background(status));
        view.setTextColor(ContextCompat.getColor(view.getContext(), textColor(status)));
    }

    public static int dotDrawable(String status) {
        String tone = tone(status);
        if ("warning".equals(tone)) {
            return R.drawable.bg_dot_warning;
        }
        if ("danger".equals(tone)) {
            return R.drawable.bg_dot_primary;
        }
        return R.drawable.bg_dot_primary;
    }
}
