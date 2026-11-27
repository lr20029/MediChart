package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por PUT users/me. */
public class ProfileUpdateRequest {
    public String fullName;
    public String email;
    public String phone;
    public String birthDate;
    public String address;
    public String services;
}
