package edu.sv.ues.dam235.apirestdemo.controllers;

import edu.sv.ues.dam235.apirestdemo.dtos.AgendaSlotDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentRescheduleDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentStatsDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentStatusDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.NextAppointmentDTO;
import edu.sv.ues.dam235.apirestdemo.services.AppointmentServices;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/appointments")
public class AppointmentController {

    private final AppointmentServices appointmentServices;

    public AppointmentController(AppointmentServices appointmentServices) {
        this.appointmentServices = appointmentServices;
    }

    @GetMapping
    public ResponseEntity<List<AppointmentDTO>> list(
            @RequestParam(required = false) Integer patientId,
            @RequestParam(required = false) Integer staffId,
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return ResponseEntity.ok(appointmentServices.list(patientId, staffId, from, to));
    }

    @GetMapping("/agenda")
    public ResponseEntity<List<AgendaSlotDTO>> agenda(
            @RequestParam(required = false) Integer staffId,
            @RequestParam(required = false, defaultValue = "0") long from,
            @RequestParam(required = false, defaultValue = "0") long to) {
        try {
            return ResponseEntity.ok(appointmentServices.agenda(staffId, from, to));
        } catch (Exception e) {
            log.error("Agenda error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/next")
    public ResponseEntity<NextAppointmentDTO> next(
            @RequestParam(required = false) Integer patientId,
            @RequestParam(required = false, defaultValue = "0") long from) {
        try {
            NextAppointmentDTO next = appointmentServices.next(patientId, from);
            if (next == null) {
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.ok(next);
        } catch (Exception e) {
            log.error("Next appointment error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/counts")
    public ResponseEntity<AppointmentStatsDTO> counts(
            @RequestParam(required = false) Integer staffId,
            @RequestParam(required = false, defaultValue = "0") long from,
            @RequestParam(required = false, defaultValue = "0") long to,
            @RequestParam(required = false) Integer patientId) {
        try {
            return ResponseEntity.ok(appointmentServices.counts(staffId, from, to, patientId));
        } catch (Exception e) {
            log.error("Appointment counts error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @PostMapping
    public ResponseEntity<AppointmentDTO> create(
            @RequestBody AppointmentCreateDTO request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String clientOpId) {
        try {
            return ResponseEntity.status(201).body(appointmentServices.create(request, clientOpId));
        } catch (ResponseStatusException e) {
            throw e; // 403/409/400 must keep the JSON message from ApiExceptionHandler.
        } catch (Exception e) {
            log.error("Create appointment error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<AppointmentDTO> updateStatus(@PathVariable Integer id,
                                                       @RequestBody AppointmentStatusDTO request) {
        try {
            return ResponseEntity.ok(appointmentServices.updateStatus(id, request));
        } catch (ResponseStatusException e) {
            throw e; // 400/403/404/409 must keep the JSON message from ApiExceptionHandler.
        } catch (Exception e) {
            log.error("Update appointment status error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @PutMapping("/{id}/reschedule")
    public ResponseEntity<AppointmentDTO> reschedule(@PathVariable Integer id,
                                                     @RequestBody AppointmentRescheduleDTO request) {
        try {
            AppointmentDTO changed = appointmentServices.reschedule(id, request);
            if (changed == null) {
                return ResponseEntity.status(404).build();
            }
            return ResponseEntity.ok(changed);
        } catch (ResponseStatusException e) {
            throw e; // 400/403/409 must keep the JSON message from ApiExceptionHandler.
        } catch (Exception e) {
            log.error("Reschedule appointment error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<AppointmentDTO> cancel(@PathVariable Integer id) {
        try {
            AppointmentDTO cancelled = appointmentServices.cancel(id);
            if (cancelled == null) {
                return ResponseEntity.status(404).build();
            }
            return ResponseEntity.ok(cancelled);
        } catch (ResponseStatusException e) {
            throw e; // 403/409 must keep the JSON message from ApiExceptionHandler.
        } catch (Exception e) {
            log.error("Cancel appointment error", e);
            return ResponseEntity.status(500).build();
        }
    }
}
