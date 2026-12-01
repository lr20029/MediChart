package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo enviado al reagendar una cita. */
public class AppointmentRescheduleRequest {
    public long scheduledAt;
    public String reason;

    public AppointmentRescheduleRequest() {
    }

    public AppointmentRescheduleRequest(long scheduledAt, String reason) {
        this.scheduledAt = scheduledAt;
        this.reason = reason;
    }
}
