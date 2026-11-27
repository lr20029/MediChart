package edu.sv.ues.dam235.apirestdemo.controllers;

import edu.sv.ues.dam235.apirestdemo.dtos.AuthorizeLabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabStatsDTO;
import edu.sv.ues.dam235.apirestdemo.services.LabServices;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/lab-orders")
public class LabOrderController {

    private final LabServices labServices;

    public LabOrderController(LabServices labServices) {
        this.labServices = labServices;
    }

    @GetMapping("/stats")
    public ResponseEntity<LabStatsDTO> stats(
            @RequestParam(required = false) Integer doctorId,
            @RequestParam(required = false) Long since) {
        try {
            long sinceMs = since != null ? since : System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000;
            return ResponseEntity.ok(labServices.stats(doctorId, sinceMs));
        } catch (Exception e) {
            log.error("Lab stats error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/recent")
    public ResponseEntity<List<LabOrderDTO>> recent(
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) Integer patientId,
            @RequestParam(required = false) Integer doctorId) {
        try {
            return ResponseEntity.ok(labServices.recent(limit, patientId, doctorId));
        } catch (Exception e) {
            log.error("Recent lab orders error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @PutMapping("/{id}/authorize")
    public ResponseEntity<LabOrderDTO> authorize(@PathVariable Integer id,
                                                 @RequestBody AuthorizeLabOrderDTO request) {
        return ResponseEntity.ok(labServices.authorize(id, request));
    }

    @PutMapping("/{id}/result")
    public ResponseEntity<LabOrderDTO> saveResult(@PathVariable Integer id,
                                                  @Valid @RequestBody LabResultDTO request) {
        try {
            return ResponseEntity.ok(labServices.saveResult(id, request));
        } catch (ResponseStatusException e) {
            throw e; // 403/404 must keep the JSON message from ApiExceptionHandler.
        } catch (Exception e) {
            log.error("Save lab result error", e);
            return ResponseEntity.status(500).build();
        }
    }
}
