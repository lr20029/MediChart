package sv.edu.ues.medichart.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Huella local de la contraseña: permite validar credenciales sin conexión. */
public final class LocalAuth {

    /** Contraseña de las cuentas de demostración incluidas en el proyecto. */
    public static final String DEMO_PASSWORD = "123456";

    private static final Set<String> DEMO_EMAILS = new HashSet<>(Arrays.asList(
            "paciente@medichart.com",
            "doctor@medichart.com",
            "enfermera@medichart.com",
            "laboratorio@medichart.com"));

    private LocalAuth() {
    }

    public static String hash(String email, String password) {
        if (email == null || password == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String source = email.trim().toLowerCase(Locale.ROOT) + "\n" + password;
            byte[] bytes = digest.digest(source.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(bytes.length * 2);
            for (byte value : bytes) {
                result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            }
            return result.toString();
        } catch (Exception ignored) {
            return null;
        }
    }

    public static boolean matches(String storedHash, String email, String password) {
        String candidate = hash(email, password);
        return candidate != null && candidate.equals(storedHash);
    }

    /** Solo las cuentas demo documentadas pueden entrar sin una huella previa. */
    public static boolean isDemoCredentials(String email, String password) {
        return email != null && DEMO_PASSWORD.equals(password)
                && DEMO_EMAILS.contains(email.trim().toLowerCase(Locale.ROOT));
    }
}
