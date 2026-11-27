package sv.edu.ues.medichart.util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatos de fecha y hora en español para toda la app. */
public final class Formats {

    private static final Locale SPANISH = new Locale("es", "SV");
    private static final Locale ENGLISH = Locale.US;
    private static final ZoneId ZONE = ZoneId.systemDefault();

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("hh:mm a", ENGLISH);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d MMM, yyyy", SPANISH);
    private static final DateTimeFormatter SHORT_DATE_NO_YEAR = DateTimeFormatter.ofPattern("d MMM", SPANISH);
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", SPANISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM", SPANISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d", SPANISH);

    private static final SimpleDateFormat INPUT_DATE_TIME = inputFormat("yyyy-MM-dd HH:mm");
    private static final SimpleDateFormat INPUT_DATE = inputFormat("yyyy-MM-dd");
    private static final SimpleDateFormat INPUT_TIME = inputFormat("HH:mm");

    private Formats() {
    }

    private static SimpleDateFormat inputFormat(String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
        format.setLenient(false);
        return format;
    }

    /**
     * Convierte la fecha (yyyy-MM-dd) y la hora (HH:mm) de los formularios a epoch millis.
     * Devuelve 0 cuando alguno de los valores no tiene el formato esperado.
     */
    public static synchronized long parseDateTime(String date, String time) {
        if (date == null || time == null || date.trim().isEmpty() || time.trim().isEmpty()) {
            return 0L;
        }
        try {
            return INPUT_DATE_TIME.parse(date.trim() + " " + time.trim()).getTime();
        } catch (ParseException ignored) {
            return 0L;
        }
    }

    /** Fecha para los campos de texto: yyyy-MM-dd. */
    public static synchronized String inputDate(long millis) {
        return INPUT_DATE.format(new java.util.Date(millis));
    }

    /** Hora para los campos de texto: HH:mm. */
    public static synchronized String inputTime(long millis) {
        return INPUT_TIME.format(new java.util.Date(millis));
    }

    public static LocalDateTime toLocalDateTime(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZONE).toLocalDateTime();
    }

    public static LocalDate toLocalDate(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZONE).toLocalDate();
    }

    public static String time(long millis) {
        return TIME.format(toLocalDateTime(millis));
    }

    public static String shortDate(long millis) {
        return SHORT_DATE.format(toLocalDate(millis));
    }

    public static String shortDateWithoutYear(long millis) {
        return SHORT_DATE_NO_YEAR.format(toLocalDate(millis));
    }

    public static String longDate(long millis) {
        return LONG_DATE.format(toLocalDate(millis));
    }

    public static String day(long millis) {
        return DAY.format(toLocalDate(millis));
    }

    public static String month(long millis) {
        return MONTH.format(toLocalDate(millis));
    }

    public static long startOfToday() {
        return LocalDate.now(ZONE).atStartOfDay(ZONE).toInstant().toEpochMilli();
    }

    public static long endOfToday() {
        return LocalDate.now(ZONE).plusDays(1).atStartOfDay(ZONE).toInstant().toEpochMilli();
    }

    public static long atDay(int daysFromToday, int hour, int minute) {
        return LocalDate.now(ZONE).plusDays(daysFromToday)
                .atTime(hour, minute)
                .atZone(ZONE)
                .toInstant()
                .toEpochMilli();
    }

    public static long daysAgo(int days) {
        return LocalDateTime.now(ZONE).minusDays(days).atZone(ZONE).toInstant().toEpochMilli();
    }

    public static long hoursAgo(int hours) {
        return LocalDateTime.now(ZONE).minusHours(hours).atZone(ZONE).toInstant().toEpochMilli();
    }

    /** Texto relativo simple: Hoy, Mañana u "d MMM, yyyy". */
    public static String relativeDate(long millis) {
        LocalDate target = toLocalDate(millis);
        LocalDate today = LocalDate.now(ZONE);
        if (target.equals(today)) {
            return "Hoy";
        }
        if (target.equals(today.plusDays(1))) {
            return "Mañana";
        }
        return shortDate(millis);
    }
}
