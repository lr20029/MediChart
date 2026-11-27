package sv.edu.ues.medichart.data.remote.dto;

/** Próxima cita devuelta por GET appointments/next. */
public class NextAppointmentDto {
    public long id;
    public long scheduledAt;
    public String doctorName;
    public String specialty;
    public String place;
    public String status;
}
