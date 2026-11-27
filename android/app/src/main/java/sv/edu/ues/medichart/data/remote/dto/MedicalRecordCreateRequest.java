package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por POST medical-records. */
public class MedicalRecordCreateRequest {
    public long patientId;
    public String type;
    public String title;
    public String description;
    public String bloodPressure;
    public String temperature;
    public String heartRate;
    public String symptoms;
    public String notes;
    public String diagnosis;
    public String prescription;
}
