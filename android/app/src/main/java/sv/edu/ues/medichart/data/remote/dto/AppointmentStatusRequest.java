package sv.edu.ues.medichart.data.remote.dto;

/** Cuerpo enviado al confirmar o finalizar una cita. */
public class AppointmentStatusRequest {
    public String status;

    public AppointmentStatusRequest() {
    }

    public AppointmentStatusRequest(String status) {
        this.status = status;
    }
}
