package edu.sv.ues.dam235.apirestdemo.controllers;

import edu.sv.ues.dam235.apirestdemo.dtos.AuthorizeLabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultsDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabStatsDTO;
import edu.sv.ues.dam235.apirestdemo.services.LabServices;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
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

    @PostMapping
    public ResponseEntity<LabOrderDTO> create(
            @Valid @RequestBody LabOrderCreateDTO request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String clientOpId) {
        try {
            return ResponseEntity.status(201).body(labServices.create(request, clientOpId));
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("Create lab order error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @PutMapping("/{id}/authorize")
    public ResponseEntity<LabOrderDTO> authorize(@PathVariable Integer id,
                                                 @RequestBody AuthorizeLabOrderDTO request,
                                                 @RequestHeader(value = "If-Match", required = false)
                                                 String ifMatch) {
        return ResponseEntity.ok(labServices.authorize(id, request, parseExpectedUpdatedAt(ifMatch)));
    }

    @PutMapping("/{id}/result")
    public ResponseEntity<LabOrderDTO> saveResult(@PathVariable Integer id,
                                                  @Valid @RequestBody LabResultDTO request,
                                                  @RequestHeader(value = "If-Match", required = false)
                                                  String ifMatch) {
        try {
            return ResponseEntity.ok(labServices.saveResult(id, request, parseExpectedUpdatedAt(ifMatch)));
        } catch (ResponseStatusException e) {
            throw e; // 403/404/409 must keep the JSON message from ApiExceptionHandler.
        } catch (Exception e) {
            log.error("Save lab result error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @PutMapping("/{id}/results")
    public ResponseEntity<LabOrderDTO> saveResults(@PathVariable Integer id,
                                                   @Valid @RequestBody LabResultsDTO request,
                                                   @RequestHeader(value = "If-Match", required = false)
                                                   String ifMatch) {
        try {
            return ResponseEntity.ok(labServices.saveResults(
                    id, request == null ? null : request.getResults(), parseExpectedUpdatedAt(ifMatch)));
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("Save lab results error", e);
            return ResponseEntity.status(500).build();
        }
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
