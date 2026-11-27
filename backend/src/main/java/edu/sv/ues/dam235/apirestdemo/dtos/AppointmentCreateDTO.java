package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentCreateDTO {
    private Integer patientId;
    private Integer staffId;
    private long scheduledAt;
    private String reason;
    private String place;
    private String status;
}
