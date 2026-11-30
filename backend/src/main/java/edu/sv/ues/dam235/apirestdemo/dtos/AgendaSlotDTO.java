package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AgendaSlotDTO {
    private Integer id;
    private Integer patientId;
    private long scheduledAt;
    private String patientName;
    private String reason;
    private String status;
}
