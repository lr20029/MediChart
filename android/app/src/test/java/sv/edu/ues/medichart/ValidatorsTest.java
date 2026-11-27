package sv.edu.ues.medichart;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import sv.edu.ues.medichart.util.Validators;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ValidatorsTest {

    @Test
    public void emailRequiresValidFormat() {
        assertTrue(Validators.isValidEmail("paciente@medichart.com"));
        assertFalse(Validators.isValidEmail("correo.sin.arroba"));
        assertFalse(Validators.isValidEmail("a@"));
        assertFalse(Validators.isValidEmail(null));
    }

    @Test
    public void phoneRequiresSevenToFifteenDigits() {
        assertTrue(Validators.isValidPhone("77779999"));
        assertTrue(Validators.isValidPhone("+503 7777-9999"));
        assertTrue(Validators.isValidPhone("(777) 79999"));
        assertFalse(Validators.isValidPhone("abcdefg"));
        assertFalse(Validators.isValidPhone("hola123"));
        assertFalse(Validators.isValidPhone("123456"));
        assertFalse(Validators.isValidPhone("1234567890123456"));
        assertFalse(Validators.isValidPhone(null));
    }

    @Test
    public void professionalIdAcceptsJvpmJvpeAndEquivalents() {
        assertTrue(Validators.isValidProfessionalId("JVPM 1234"));
        assertTrue(Validators.isValidProfessionalId("JVPE-9876"));
        assertTrue(Validators.isValidProfessionalId("DOC001"));
        assertFalse(Validators.isValidProfessionalId("abc"));
        assertFalse(Validators.isValidProfessionalId("!!!"));
        assertFalse(Validators.isValidProfessionalId(null));
    }

    @Test
    public void vitalSignsAreOptionalButBoundedWhenPresent() {
        assertTrue(Validators.isValidBloodPressure(""));
        assertTrue(Validators.isValidBloodPressure("120/80"));
        assertFalse(Validators.isValidBloodPressure("abc"));
        assertFalse(Validators.isValidBloodPressure("300/80"));
        assertTrue(Validators.isValidTemperature("36.5"));
        assertTrue(Validators.isValidTemperature("36,5"));
        assertFalse(Validators.isValidTemperature("50"));
        assertTrue(Validators.isValidHeartRate("72"));
        assertFalse(Validators.isValidHeartRate("abc"));
        assertFalse(Validators.isValidHeartRate("300"));
    }

    @Test
    public void birthDateMustBeRealAndNotFuture() {
        assertTrue(Validators.isValidBirthDate(""));
        assertTrue(Validators.isValidBirthDate("2001-05-14"));
        assertFalse(Validators.isValidBirthDate("2050-01-01"));
        assertFalse(Validators.isValidBirthDate("1899-12-31"));
        assertFalse(Validators.isValidBirthDate("hoy"));
        assertFalse(Validators.isValidBirthDate("2026-02-31"));
    }
}
