package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NextAppointmentDTO {
    private Integer id;
    private long scheduledAt;
    private String doctorName;
    private String specialty;
    private String place;
    private String status;
}
