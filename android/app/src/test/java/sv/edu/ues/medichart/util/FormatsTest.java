package sv.edu.ues.medichart.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;

public class FormatsTest {

    @Test
    public void time_usesTwelveHourClock() {
        assertEquals("02:05 PM", Formats.time(Formats.atDay(0, 14, 5)));
        assertEquals("09:00 AM", Formats.time(Formats.atDay(0, 9, 0)));
        assertEquals("12:00 AM", Formats.time(Formats.atDay(0, 0, 0)));
    }

    @Test
    public void relativeDate_detectsTodayAndTomorrow() {
        assertEquals("Hoy", Formats.relativeDate(Formats.atDay(0, 10, 30)));
        assertEquals("Mañana", Formats.relativeDate(Formats.atDay(1, 10, 30)));
    }

    @Test
    public void relativeDate_usesShortDateForOtherDays() {
        String label = Formats.relativeDate(Formats.atDay(5, 10, 30));
        String year = String.valueOf(LocalDate.now().plusDays(5).getYear());
        assertTrue(label.contains(year));
    }

    @Test
    public void startOfToday_isBeforeEndOfToday() {
        assertTrue(Formats.startOfToday() < Formats.endOfToday());
    }

    @Test
    public void daysAndHoursAgo_areInThePast() {
        long now = System.currentTimeMillis();
        assertTrue(Formats.daysAgo(3) < now);
        assertTrue(Formats.hoursAgo(2) < now);
        assertTrue(Formats.hoursAgo(2) > Formats.daysAgo(1));
    }

    @Test
    public void longDate_isInSpanish() {
        String label = Formats.longDate(Formats.atDay(0, 10, 0));
        assertTrue(label.contains(" de "));
    }

    @Test
    public void parseDateTime_roundTripsWithFormInputs() {
        long millis = Formats.atDay(2, 14, 35);
        String date = Formats.inputDate(millis);
        String time = Formats.inputTime(millis);

        assertEquals("14:35", time);
        assertEquals(millis, Formats.parseDateTime(date, time));
    }

    @Test
    public void parseDateTime_rejectsInvalidValues() {
        assertEquals(0L, Formats.parseDateTime("2026-13-01", "10:00"));
        assertEquals(0L, Formats.parseDateTime("2026-05-01", "25:00"));
        assertEquals(0L, Formats.parseDateTime(null, "10:00"));
    }
}
