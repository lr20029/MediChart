package sv.edu.ues.medichart.data.remote.dto;

/** Usuario devuelto por la API. Nunca incluye contraseña. */
public class UserDto {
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
}
