package edu.sv.ues.dam235.apirestdemo.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Data;

/** One row per medical entry: visit, diagnosis, prescription, vaccine or antecedent. */
@Data
@Entity
@Table(name = "medichart_medical_records", indexes = {
        @Index(name = "idx_medrec_patient_time", columnList = "patient_id, created_at"),
        @Index(name = "idx_medrec_type", columnList = "type")
})
public class MedicalRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "patient_id", nullable = false)
    private Integer patientId;

    @Column(name = "created_by_id", nullable = false)
    private Integer createdById;

    /** VISITA, DIAGNOSTICO, RECETA, VACUNA or ANTECEDENTE. */
    @Column(name = "type", length = 30, nullable = false)
    private String type;

    @Column(name = "title", length = 200)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Column(name = "blood_pressure", length = 30)
    private String bloodPressure;

    @Column(name = "temperature", length = 30)
    private String temperature;

    @Column(name = "heart_rate", length = 30)
    private String heartRate;

    @Column(name = "symptoms", length = 1000)
    private String symptoms;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "diagnosis", length = 1000)
    private String diagnosis;

    @Column(name = "prescription", length = 1000)
    private String prescription;

    /** Epoch millis, assigned by the server. */
    @Column(name = "created_at", nullable = false)
    private long createdAt;
}
