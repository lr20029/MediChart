package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Body of POST /schedules. The status is always DISPONIBLE on creation. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleCreateDTO {
    private Integer doctorId;
    private long startAt;
    private long endAt;
}
