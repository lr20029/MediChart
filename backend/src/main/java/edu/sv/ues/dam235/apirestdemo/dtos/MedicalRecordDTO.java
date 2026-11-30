package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** MEDICAL_RECORD_DTO shape returned by the medical-records module. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MedicalRecordDTO {
    private Integer id;
    private Integer patientId;
    private String patientName;
    private Integer createdById;
    private String createdByName;
    private Integer appointmentId;
    private String type;
    private String title;
    private String description;
    private String bloodPressure;
    private String temperature;
    private String heartRate;
    private String symptoms;
    private String notes;
    private String diagnosis;
    private String prescription;
    private long createdAt;
}
