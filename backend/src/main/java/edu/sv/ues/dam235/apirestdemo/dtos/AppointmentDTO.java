package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Full appointment representation used by create/cancel responses. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentDTO {
    private Integer id;
    private Integer patientId;
    private Integer staffId;
    private long scheduledAt;
    private String patientName;
    private String staffName;
    private String specialty;
    private String reason;
    private String place;
    private String status;
}
