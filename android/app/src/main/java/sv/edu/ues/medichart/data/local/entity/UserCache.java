package sv.edu.ues.medichart.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Copia local de un usuario. Se guarda al iniciar sesión y al descargar catálogos. */
@Entity(tableName = "user_cache")
public class UserCache {

    @PrimaryKey
    public long id;
    public String fullName;
    public String email;
    public String phone;
    public String sex;
    public String birthDate;
    public String code;
    public String bloodType;
    public String specialty;
    public String institution;
    public String role;
    public boolean active;
    public String address;
    public String services;
    /** Categoría del catálogo: SELF, DOCTOR, PATIENT, LAB o ALL. */
    public String category;
    /** Huella local de la contraseña; permite validar el inicio de sesión sin red. */
    public String passwordHash;
    public long cachedAt;

    public UserCache() {
    }
}
