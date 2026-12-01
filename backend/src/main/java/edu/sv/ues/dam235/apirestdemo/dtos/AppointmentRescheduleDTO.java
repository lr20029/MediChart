package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Nueva fecha/hora (y motivo opcional) al reagendar una cita. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentRescheduleDTO {
    private long scheduledAt;
    private String reason;
}
