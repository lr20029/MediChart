package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** MEDICAL_RECORD_CREATE body. createdAt is always assigned by the server. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MedicalRecordCreateDTO {
    private Integer patientId;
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
}
