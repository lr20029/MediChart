package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo esperado por POST schedules. */
public class ScheduleCreateRequest {
    public long doctorId;
    public long startAt;
    public long endAt;

    public ScheduleCreateRequest() {
    }

    public ScheduleCreateRequest(long doctorId, long startAt, long endAt) {
        this.doctorId = doctorId;
        this.startAt = startAt;
        this.endAt = endAt;
    }
}
