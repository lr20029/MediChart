package edu.sv.ues.dam235.apirestdemo.services;

import edu.sv.ues.dam235.apirestdemo.dtos.ScheduleCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.ScheduleDTO;

import java.util.List;

public interface ScheduleServices {

    List<ScheduleDTO> list(Integer doctorId);

    ScheduleDTO create(ScheduleCreateDTO request, String clientOpId);

    void delete(Integer id, Long expectedUpdatedAt);
}
