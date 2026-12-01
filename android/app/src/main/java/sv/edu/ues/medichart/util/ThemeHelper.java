package sv.edu.ues.medichart.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/** Preferencia de tema de MediChart: sistema, claro u oscuro. */
public final class ThemeHelper {

    public static final int FOLLOW_SYSTEM = 0;
    public static final int LIGHT = 1;
    public static final int DARK = 2;

    private static final String PREFS = "medichart_theme";
    private static final String KEY_MODE = "mode";

    private ThemeHelper() {
    }

    public static void apply(Context context) {
        AppCompatDelegate.setDefaultNightMode(toDelegate(getMode(context)));
    }

    public static int getMode(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_MODE, FOLLOW_SYSTEM);
    }

    /** Cambia al siguiente modo y devuelve el modo recién aplicado. */
    public static int toggle(Context context) {
        int next;
        switch (getMode(context)) {
            case LIGHT:
                next = DARK;
                break;
            case DARK:
                next = FOLLOW_SYSTEM;
                break;
            default:
                next = LIGHT;
                break;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY_MODE, next).apply();
        apply(context);
        return next;
    }

    public static String label(int mode) {
        switch (mode) {
            case LIGHT:
                return "Claro";
            case DARK:
                return "Oscuro";
            default:
                return "Sistema";
        }
    }

    private static int toDelegate(int mode) {
        switch (mode) {
            case LIGHT:
                return AppCompatDelegate.MODE_NIGHT_NO;
            case DARK:
                return AppCompatDelegate.MODE_NIGHT_YES;
            default:
                return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        }
    }
}
