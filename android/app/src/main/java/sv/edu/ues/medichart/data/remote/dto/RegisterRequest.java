package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por POST users/register. */
public class RegisterRequest {
    public String fullName;
    public String email;
    public String password;
    public String phone;
    public String role;
    public String sex;
    public String birthDate;
    public String code;
    public String specialty;
    public String institution;
    public String address;
    public String services;
}
