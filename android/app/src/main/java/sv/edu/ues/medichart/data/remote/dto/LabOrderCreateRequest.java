package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por POST lab-orders. */
public class LabOrderCreateRequest {
    public long patientId;
    public String examName;
    public String note;
}
