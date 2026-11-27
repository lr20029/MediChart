package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por POST appointments. */
public class AppointmentCreateRequest {
    public long patientId;
    public long staffId;
    public long scheduledAt;
    public String reason;
    public String place;
    public String status;

    public AppointmentCreateRequest() {
    }

    public AppointmentCreateRequest(long patientId, long staffId, long scheduledAt,
                                    String reason, String place, String status) {
        this.patientId = patientId;
        this.staffId = staffId;
        this.scheduledAt = scheduledAt;
        this.reason = reason;
        this.place = place;
        this.status = status;
    }
}
