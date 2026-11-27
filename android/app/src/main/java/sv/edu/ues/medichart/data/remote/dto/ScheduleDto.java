package sv.edu.ues.medichart.data.remote.dto;

/** Bloque horario devuelto por GET schedules. */
public class ScheduleDto {
    public long id;
    public long doctorId;
    public String doctorName;
    public long startAt;
    public long endAt;
    public String status;
    public long updatedAt;
}
