package edu.sv.ues.dam235.apirestdemo.controllers;

import edu.sv.ues.dam235.apirestdemo.dtos.ScheduleCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.ScheduleDTO;
import edu.sv.ues.dam235.apirestdemo.services.ScheduleServices;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/schedules")
public class ScheduleController {

    private final ScheduleServices scheduleServices;

    public ScheduleController(ScheduleServices scheduleServices) {
        this.scheduleServices = scheduleServices;
    }

    @GetMapping
    public ResponseEntity<List<ScheduleDTO>> list(@RequestParam(required = false) Integer doctorId) {
        return ResponseEntity.ok(scheduleServices.list(doctorId));
    }

    @PostMapping
    public ResponseEntity<ScheduleDTO> create(@RequestBody ScheduleCreateDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(scheduleServices.create(request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        scheduleServices.delete(id);
        return ResponseEntity.noContent().build();
    }
}
