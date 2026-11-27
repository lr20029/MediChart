package sv.edu.ues.medichart.data.remote.dto;

/** Respuesta del backend al iniciar sesión o registrar un usuario. */
public class AuthResponse {
    public String token;
    public String expireIn;
    public String msj;
    public UserDto user;
}
