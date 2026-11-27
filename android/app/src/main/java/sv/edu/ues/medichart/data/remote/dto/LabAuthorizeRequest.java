package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por PUT lab-orders/{id}/authorize. */
public class LabAuthorizeRequest {
    public String labName;
    public boolean authorized;

    public LabAuthorizeRequest() {
    }

    public LabAuthorizeRequest(String labName, boolean authorized) {
        this.labName = labName;
        this.authorized = authorized;
    }
}
