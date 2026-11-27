package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** SCHEDULE_DTO shape returned by the schedules module. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleDTO {
    private Integer id;
    private Integer doctorId;
    private String doctorName;
    private long startAt;
    private long endAt;
    private String status;
    private long updatedAt;
}
