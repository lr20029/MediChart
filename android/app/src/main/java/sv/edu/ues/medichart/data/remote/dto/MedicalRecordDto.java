package sv.edu.ues.medichart.data.remote.dto;

/** Registro médico devuelto por GET medical-records. */
public class MedicalRecordDto {
    public long id;
    public long patientId;
    public String patientName;
    public long createdById;
    public String createdByName;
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
    public long appointmentId;
    public long createdAt;
}
