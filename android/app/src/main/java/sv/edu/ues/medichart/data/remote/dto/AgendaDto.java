package sv.edu.ues.medichart.data.remote.dto;

/** Una cita o tarea devuelta por GET appointments/agenda. */
public class AgendaDto {
    public long id;
    public long patientId;
    public long scheduledAt;
    public String patientName;
    public String reason;
    public String status;
}
