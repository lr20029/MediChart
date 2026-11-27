package sv.edu.ues.medichart.util;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import java.util.Locale;

/** Pequeñas ayudas de interfaz compartidas por las actividades. */
public final class UiUtils {

    private UiUtils() {
    }

    public static void toast(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static String firstName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "";
        }
        String cleaned = stripTitle(fullName.trim());
        String[] parts = cleaned.split("\\s+");
        return parts.length > 0 ? parts[0] : cleaned;
    }

    /** Iniciales para los avatares: "Laboratorio San José" -> "LSJ". */
    public static String initials(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "?";
        }
        String cleaned = stripTitle(fullName.trim());
        String[] parts = cleaned.split("\\s+");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty()) {
                builder.append(part.substring(0, 1).toUpperCase(Locale.getDefault()));
            }
            if (builder.length() == 3) {
                break;
            }
        }
        return builder.length() > 0 ? builder.toString() : "?";
    }

    private static String stripTitle(String name) {
        String result = name;
        String[] prefixes = {"Dra.", "Dr.", "Enf.", "Lic.", "Sra.", "Sr."};
        for (String prefix : prefixes) {
            if (result.startsWith(prefix)) {
                result = result.substring(prefix.length()).trim();
                break;
            }
        }
        return result;
    }

    public static void openModule(Activity activity, String title) {
        Router.openPlaceholder(activity, title, Router.NAV_NONE);
    }
}
