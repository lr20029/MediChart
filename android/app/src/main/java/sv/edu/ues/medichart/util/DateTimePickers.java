package sv.edu.ues.medichart.util;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.widget.EditText;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Selectores reutilizables para todos los campos de fecha y hora de la app. */
public final class DateTimePickers {

    private DateTimePickers() {
    }

    /** Configura un EditText como selector de fecha en formato yyyy-MM-dd. */
    public static void attachDate(Activity activity, EditText input) {
        input.setFocusable(false);
        input.setClickable(true);
        input.setOnClickListener(v -> showDate(activity, input));
    }

    /** Configura un EditText como selector de hora en formato HH:mm (24 horas). */
    public static void attachTime(Activity activity, EditText input) {
        input.setFocusable(false);
        input.setClickable(true);
        input.setOnClickListener(v -> showTime(activity, input));
    }

    private static void showDate(Activity activity, EditText input) {
        LocalDate date = parseDate(text(input));
        if (date == null) {
            date = LocalDate.now();
        }
        DatePickerDialog dialog = new DatePickerDialog(activity,
                (view, year, month, day) -> input.setText(String.format(
                        java.util.Locale.US, "%04d-%02d-%02d", year, month + 1, day)),
                date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
        dialog.show();
    }

    private static void showTime(Activity activity, EditText input) {
        LocalTime time = parseTime(text(input));
        if (time == null) {
            time = LocalTime.of(9, 0);
        }
        TimePickerDialog dialog = new TimePickerDialog(activity,
                (view, hour, minute) -> input.setText(String.format(
                        java.util.Locale.US, "%02d:%02d", hour, minute)),
                time.getHour(), time.getMinute(), true);
        dialog.show();
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static LocalTime parseTime(String value) {
        try {
            return LocalTime.parse(value);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    /** Devuelve la fecha y hora actuales redondeadas a la hora siguiente. */
    public static LocalDateTime suggestedSlot() {
        return LocalDateTime.now().plusDays(1).withMinute(0).withSecond(0).withNano(0);
    }
}
