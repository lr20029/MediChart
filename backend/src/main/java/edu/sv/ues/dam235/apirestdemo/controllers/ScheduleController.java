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
import org.springframework.web.bind.annotation.RequestHeader;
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
    public ResponseEntity<ScheduleDTO> create(@RequestBody ScheduleCreateDTO request,
                                              @RequestHeader(value = "X-Idempotency-Key", required = false)
                                              String clientOpId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(scheduleServices.create(request, clientOpId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id,
                                       @RequestHeader(value = "If-Match", required = false) String ifMatch) {
        scheduleServices.delete(id, parseExpectedUpdatedAt(ifMatch));
        return ResponseEntity.noContent().build();
    }

    /** If-Match llega como número o como cadena entre comillas ("123"). */
    private static Long parseExpectedUpdatedAt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            text = text.substring(1, text.length() - 1).trim();
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            return null; // Compatibilidad con clientes que envían otro formato.
        }
    }
}
