package sv.edu.ues.medichart.util;

import sv.edu.ues.medichart.R;

/** Roles de la aplicación y su menú inferior. */
public enum Role {

    PACIENTE("Paciente", R.menu.bottom_patient),
    DOCTOR("Doctor", R.menu.bottom_doctor),
    ENFERMERO("Enfermero", R.menu.bottom_nurse),
    LABORATORIO("Laboratorio", R.menu.bottom_lab);

    public final String label;
    public final int menuRes;

    Role(String label, int menuRes) {
        this.label = label;
        this.menuRes = menuRes;
    }

    public static Role from(String value) {
        if (value != null) {
            for (Role role : values()) {
                if (role.name().equalsIgnoreCase(value)) {
                    return role;
                }
            }
        }
        return PACIENTE;
    }
}
