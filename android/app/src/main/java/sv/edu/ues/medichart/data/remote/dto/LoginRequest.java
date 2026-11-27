package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por POST auth/login. */
public class LoginRequest {
    public String user;
    public String pass;

    public LoginRequest() {
    }

    public LoginRequest(String user, String pass) {
        this.user = user;
        this.pass = pass;
    }
}
