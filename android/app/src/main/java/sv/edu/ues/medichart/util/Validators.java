package sv.edu.ues.medichart.util;

import android.util.Patterns;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** Validaciones de formato compartidas por login, registro, perfil y datos profesionales. */
public final class Validators {

    private static final Pattern PHONE_CHARS = Pattern.compile("^[+]?[0-9 ()\\-]+$");
    private static final Pattern PROFESSIONAL_ID = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9 .\\-]{3,}$");

    private Validators() {
    }

    public static boolean isValidEmail(String value) {
        return value != null && Patterns.EMAIL_ADDRESS.matcher(value).matches();
    }

    /** Entre 7 y 15 dígitos; permite +, espacios, paréntesis y guiones. */
    public static boolean isValidPhone(String value) {
        if (value == null) {
            return false;
        }
        String phone = value.trim();
        if (!PHONE_CHARS.matcher(phone).matches()) {
            return false;
        }
        int digits = 0;
        for (int i = 0; i < phone.length(); i++) {
            if (Character.isDigit(phone.charAt(i))) {
                digits++;
            }
        }
        return digits >= 7 && digits <= 15;
    }

    /** Acepta JVPM/JVPE y equivalentes alfanuméricos con al menos 4 caracteres. */
    public static boolean isValidProfessionalId(String value) {
        return value != null && PROFESSIONAL_ID.matcher(value.trim()).matches();
    }

    /** Los signos vitales son opcionales: vacío es válido. */
    public static boolean isValidBloodPressure(String value) {
        if (isBlank(value)) {
            return true;
        }
        String[] parts = value.trim().split("/", -1);
        if (parts.length != 2) {
            return false;
        }
        Integer systolic = toInt(parts[0]);
        Integer diastolic = toInt(parts[1]);
        return systolic != null && diastolic != null
                && systolic >= 70 && systolic <= 250
                && diastolic >= 40 && diastolic <= 150;
    }

    public static boolean isValidTemperature(String value) {
        if (isBlank(value)) {
            return true;
        }
        try {
            double number = Double.parseDouble(value.trim().replace(',', '.'));
            return number >= 30 && number <= 45;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isValidHeartRate(String value) {
        if (isBlank(value)) {
            return true;
        }
        Integer number = toInt(value);
        return number != null && number >= 30 && number <= 220;
    }

    /** Fecha yyyy-MM-dd, no futura y no anterior a 1900. Vacío es válido. */
    public static boolean isValidBirthDate(String value) {
        if (isBlank(value)) {
            return true;
        }
        try {
            LocalDate date = LocalDate.parse(value.trim());
            return !date.isAfter(LocalDate.now()) && date.getYear() >= 1900;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static Integer toInt(String value) {
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
