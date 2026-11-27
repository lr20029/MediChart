package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por PUT lab-orders/{id}/result. */
public class LabResultRequest {
    public String status;
    public String note;

    public LabResultRequest() {
    }

    public LabResultRequest(String status, String note) {
        this.status = status;
        this.note = note;
    }
}
