package edu.sv.ues.dam235.apirestdemo.controllers;

import edu.sv.ues.dam235.apirestdemo.dtos.MedicalRecordCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.MedicalRecordDTO;
import edu.sv.ues.dam235.apirestdemo.services.MedicalRecordServices;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/medical-records")
public class MedicalRecordController {

    private final MedicalRecordServices medicalRecordServices;

    public MedicalRecordController(MedicalRecordServices medicalRecordServices) {
        this.medicalRecordServices = medicalRecordServices;
    }

    @GetMapping
    public ResponseEntity<List<MedicalRecordDTO>> list(
            @RequestParam(required = false) Integer patientId,
            @RequestParam(required = false) String type) {
        return ResponseEntity.ok(medicalRecordServices.list(patientId, type));
    }

    @PostMapping
    public ResponseEntity<MedicalRecordDTO> create(
            @RequestBody MedicalRecordCreateDTO request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String clientOpId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(medicalRecordServices.create(request, clientOpId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        medicalRecordServices.delete(id);
        return ResponseEntity.noContent().build();
    }
}
