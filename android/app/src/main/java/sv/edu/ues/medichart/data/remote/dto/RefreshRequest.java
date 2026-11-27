package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por POST auth/refresh. */
public class RefreshRequest {

    public String refreshToken;

    public RefreshRequest() {
    }

    public RefreshRequest(String refreshToken) {
        this.refreshToken = refreshToken;
    }
}
