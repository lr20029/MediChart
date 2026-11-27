package sv.edu.ues.medichart.data.remote.dto;

/** Cita devuelta por GET appointments y por las operaciones de citas. */
public class AppointmentDto {
    public long id;
    public long patientId;
    public long staffId;
    public long scheduledAt;
    public String patientName;
    public String staffName;
    public String specialty;
    public String reason;
    public String place;
    public String status;
}
