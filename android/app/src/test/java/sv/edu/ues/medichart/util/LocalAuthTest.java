package sv.edu.ues.medichart.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LocalAuthTest {

    @Test
    public void demoCredentials_areLimitedToDocumentedEmails() {
        assertTrue(LocalAuth.isDemoCredentials("paciente@medichart.com", "123456"));
        assertTrue(LocalAuth.isDemoCredentials(" DOCTOR@MEDICHART.COM ", "123456"));
        assertTrue(LocalAuth.isDemoCredentials("enfermera@medichart.com", "123456"));
        assertTrue(LocalAuth.isDemoCredentials("laboratorio@medichart.com", "123456"));

        assertFalse(LocalAuth.isDemoCredentials("otro@medichart.com", "123456"));
        assertFalse(LocalAuth.isDemoCredentials("paciente@medichart.com", "incorrecta"));
        assertFalse(LocalAuth.isDemoCredentials(null, "123456"));
    }

    @Test
    public void passwordHash_isScopedByEmailAndPassword() {
        String hash = LocalAuth.hash("persona@example.com", "secreto");

        assertTrue(LocalAuth.matches(hash, " PERSONA@example.com ", "secreto"));
        assertFalse(LocalAuth.matches(hash, "persona@example.com", "123456"));
        assertFalse(LocalAuth.matches(hash, "otra@example.com", "secreto"));
        assertNotEquals(hash, LocalAuth.hash("persona@example.com", "otra"));
    }
}
